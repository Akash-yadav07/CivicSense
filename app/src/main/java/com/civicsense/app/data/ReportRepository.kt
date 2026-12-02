package com.civicsense.app.data

import android.util.Log
import com.civicsense.app.data.local.PendingReport
import com.civicsense.app.data.local.PendingReportDao
import com.civicsense.app.domain.GeoUtils
import com.civicsense.app.domain.PriorityCalculator
import com.civicsense.app.util.ImageData
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

class ReportRepository(
    private val db: FirebaseFirestore,
    @Suppress("unused") private val storage: FirebaseStorage,
    private val pendingDao: PendingReportDao
) {
    private val reports = db.collection("reports")

    // ---------- Observers ----------

    fun observePending(uid: String): Flow<List<PendingReport>> = pendingDao.observe(uid)

    /** Primary (non-duplicate) reports the user filed or supports. */
    fun observeMyReports(uid: String): Flow<List<Report>> = callbackFlow {
        val reg = reports.whereArrayContains("supporterIds", uid).addSnapshotListener { snap, e ->
            if (e != null) { Log.w(TAG, "observeMyReports", e); return@addSnapshotListener }
            trySend(snap.toReports().filter { it.duplicateOf.isEmpty() }.sortedByDescending { it.createdAt })
        }
        awaitClose { reg.remove() }
    }

    /** All primary reports (authority dashboard). */
    fun observeAllReports(): Flow<List<Report>> = callbackFlow {
        val reg = reports.addSnapshotListener { snap, e ->
            if (e != null) { Log.w(TAG, "observeAllReports", e); return@addSnapshotListener }
            trySend(snap.toReports().filter { it.duplicateOf.isEmpty() })
        }
        awaitClose { reg.remove() }
    }

    fun observeReport(id: String): Flow<Report?> = callbackFlow {
        val reg = reports.document(id).addSnapshotListener { snap, e ->
            if (e != null) { Log.w(TAG, "observeReport", e); return@addSnapshotListener }
            trySend(snap?.let { d -> d.toObject(Report::class.java)?.copy(id = d.id) })
        }
        awaitClose { reg.remove() }
    }

    // ---------- Submission pipeline ----------

    /** Uploads every queued report for [uid]. Returns an error message, or null if all succeeded. */
    suspend fun syncAll(uid: String): String? {
        var lastError: String? = null
        for (p in pendingDao.getAll()) {
            if (p.reporterId != uid) continue
            try {
                withTimeout(60_000) { syncPending(p) }
            } catch (e: TimeoutCancellationException) {
                lastError = "Timed out talking to Firebase. Check internet and Firestore rules."
                pendingDao.setError(p.id, lastError)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e.localizedMessage ?: "Upload failed"
                pendingDao.setError(p.id, lastError)
            }
        }
        return lastError
    }

    /**
     * Encode image -> duplicate check -> priority -> write to Firestore. Idempotent per pending id.
     * @return true if the report was merged into an existing nearby report.
     */
    suspend fun syncPending(p: PendingReport): Boolean {
        val docRef = reports.document(p.id)
        if (docRef.get().await().exists()) { cleanup(p); return false }

        val file = File(p.imagePath)
        val imageData = withContext(Dispatchers.IO) { ImageData.fileToBase64(file) }
        val now = System.currentTimeMillis()

        val base = Report(
            id = p.id, reporterId = p.reporterId, reporterName = p.reporterName,
            description = p.description, category = p.category, aiCategory = p.aiCategory,
            aiConfidence = p.aiConfidence, aiVerdict = p.aiVerdict, aiSummary = p.aiSummary,
            severity = p.severity, locationImportance = p.locationImportance, imageUrl = imageData,
            latitude = p.latitude, longitude = p.longitude, address = p.address,
            status = ReportStatus.SUBMITTED.name, supportCount = 1,
            supporterIds = listOf(p.reporterId), createdAt = p.createdAt, updatedAt = now,
            history = listOf(HistoryEntry(ReportStatus.SUBMITTED.name, "Report submitted", p.reporterName, now))
        )

        val primary = findDuplicate(p.category, p.latitude, p.longitude)
        var merged = false
        if (primary == null) {
            docRef.set(base.copy(priorityScore = PriorityCalculator.score(base))).await()
        } else {
            merged = true
            val batch = db.batch()
            batch.set(docRef, base.copy(duplicateOf = primary.id, status = primary.status))
            if (p.reporterId !in primary.supporterIds) {
                val updated = primary.copy(supportCount = primary.supportCount + 1)
                batch.update(reports.document(primary.id), mapOf(
                    "supportCount" to FieldValue.increment(1),
                    "supporterIds" to FieldValue.arrayUnion(p.reporterId),
                    "priorityScore" to PriorityCalculator.score(updated),
                    "updatedAt" to now
                ))
            }
            batch.commit().await()
        }
        cleanup(p)
        return merged
    }

    private suspend fun cleanup(p: PendingReport) {
        pendingDao.delete(p.id)
        runCatching { File(p.imagePath).delete() }
    }

    /** Same category, still open, recently active and within [DUPLICATE_RADIUS_M] metres. */
    private suspend fun findDuplicate(category: String, lat: Double, lng: Double): Report? {
        val cutoff = System.currentTimeMillis() - DUPLICATE_WINDOW_MS
        return reports.whereEqualTo("category", category).get().await().toReports()
            .filter {
                it.duplicateOf.isEmpty() &&
                        it.status != ReportStatus.RESOLVED.name &&
                        maxOf(it.updatedAt, it.createdAt) >= cutoff
            }
            .map { it to GeoUtils.distanceMeters(lat, lng, it.latitude, it.longitude) }
            .filter { it.second <= DUPLICATE_RADIUS_M }
            .minByOrNull { it.second }?.first
    }

    // ---------- Authority actions ----------

    suspend fun assign(report: Report, team: String, by: String) {
        val now = System.currentTimeMillis()
        reports.document(report.id).update(mapOf(
            "assignedTeam" to team,
            "status" to ReportStatus.ASSIGNED.name,
            "updatedAt" to now,
            "history" to FieldValue.arrayUnion(HistoryEntry(ReportStatus.ASSIGNED.name, "Assigned to $team", by, now))
        )).await()
    }

    suspend fun updateStatus(report: Report, status: ReportStatus, note: String, by: String) {
        val now = System.currentTimeMillis()
        reports.document(report.id).update(mapOf(
            "status" to status.name,
            "updatedAt" to now,
            "history" to FieldValue.arrayUnion(HistoryEntry(status.name, note, by, now))
        )).await()
    }

    suspend fun submitResolution(report: Report, photo: File, note: String, by: String) {
        val now = System.currentTimeMillis()
        val data = withContext(Dispatchers.IO) { ImageData.fileToBase64(photo) }
        reports.document(report.id).update(mapOf(
            "resolutionImageUrl" to data,
            "resolutionNote" to note,
            "status" to ReportStatus.PENDING_VERIFICATION.name,
            "updatedAt" to now,
            "history" to FieldValue.arrayUnion(
                HistoryEntry(ReportStatus.PENDING_VERIFICATION.name, "Resolution proof uploaded. $note".trim(), by, now)
            )
        )).await()
    }

    // ---------- Citizen verification ----------

    suspend fun verifyResolution(report: Report, fixed: Boolean, by: String) {
        val now = System.currentTimeMillis()
        if (fixed) {
            reports.document(report.id).update(mapOf(
                "status" to ReportStatus.RESOLVED.name,
                "updatedAt" to now,
                "history" to FieldValue.arrayUnion(HistoryEntry(ReportStatus.RESOLVED.name, "Citizen confirmed the issue is fixed", by, now))
            )).await()
        } else {
            val reopened = report.copy(reopenCount = report.reopenCount + 1)
            reports.document(report.id).update(mapOf(
                "status" to ReportStatus.REOPENED.name,
                "reopenCount" to reopened.reopenCount,
                "resolutionImageUrl" to "",
                "priorityScore" to PriorityCalculator.score(reopened),
                "updatedAt" to now,
                "history" to FieldValue.arrayUnion(HistoryEntry(ReportStatus.REOPENED.name, "Citizen reported the issue is NOT fixed", by, now))
            )).await()
        }
    }

    // ---------- Helpers ----------

    private fun QuerySnapshot?.toReports(): List<Report> =
        this?.documents?.mapNotNull { d -> d.toObject(Report::class.java)?.copy(id = d.id) }.orEmpty()

    companion object {
        private const val TAG = "ReportRepository"
        const val DUPLICATE_RADIUS_M = 50.0
        const val DUPLICATE_WINDOW_MS = 60L * 24 * 60 * 60 * 1000
    }
}