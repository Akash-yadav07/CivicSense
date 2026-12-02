package com.civicsense.app.ui.report

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.civicsense.app.AppContainer
import com.civicsense.app.data.IssueCategory
import com.civicsense.app.data.UserProfile
import com.civicsense.app.data.local.PendingReport
import com.civicsense.app.domain.AiAnalysis
import com.civicsense.app.domain.Verdict
import com.civicsense.app.util.ImageUtils
import com.civicsense.app.work.SyncWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class ReportUiState(
    val imageFile: File? = null,
    val description: String = "",
    val analyzing: Boolean = false,
    val analysis: AiAnalysis? = null,
    val verdict: Verdict? = null,
    val category: IssueCategory? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val address: String = "",
    val locating: Boolean = false,
    val submitting: Boolean = false,
    val done: Boolean = false,
    val error: String? = null
)

class ReportViewModel(private val container: AppContainer, private val profile: UserProfile) : ViewModel() {
    private val _state = MutableStateFlow(ReportUiState())
    val state: StateFlow<ReportUiState> = _state.asStateFlow()

    private val context = container.context

    fun onDescriptionChange(text: String) = _state.update { it.copy(description = text) }
    fun onCategorySelected(c: IssueCategory) = _state.update { it.copy(category = c) }

    fun onImagePicked(uri: Uri) {
        viewModelScope.launch {
            _state.value.imageFile?.delete()
            _state.update {
                it.copy(imageFile = null, analysis = null, verdict = null, category = null,
                    analyzing = true, error = null, done = false)
            }
            val dest = File(context.filesDir, "pending/${UUID.randomUUID()}.jpg")
            val ok = withContext(Dispatchers.IO) { ImageUtils.compressTo(context, uri, dest) }
            if (!ok) {
                _state.update { it.copy(analyzing = false, error = "Could not read that image. Please try another photo.") }
                return@launch
            }
            _state.update { it.copy(imageFile = dest) }

            val analysis = try {
                container.gemini.analyze(withContext(Dispatchers.IO) { dest.readBytes() })
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                AiAnalysis.unavailable("AI check failed (${e.localizedMessage ?: "network error"}). Please choose the category manually.")
            }
            val verdict = analysis.verdict()
            _state.update {
                it.copy(analyzing = false, analysis = analysis, verdict = verdict,
                    category = if (verdict == Verdict.REJECTED) null else analysis.category)
            }
        }
    }

    fun fetchLocation() {
        viewModelScope.launch {
            _state.update { it.copy(locating = true) }
            val loc = container.location.current()
            if (loc == null) {
                _state.update { it.copy(locating = false, error = "Could not get your location. Turn on GPS and retry.") }
            } else {
                _state.update { it.copy(latitude = loc.latitude, longitude = loc.longitude, locating = false, error = null) }
                val addr = container.location.address(loc.latitude, loc.longitude)
                _state.update { it.copy(address = addr) }
            }
        }
    }

    fun canSubmit(s: ReportUiState): Boolean =
        s.imageFile != null && !s.analyzing && !s.submitting && s.verdict != null &&
            s.verdict != Verdict.REJECTED && s.category != null && s.latitude != null && s.longitude != null

    fun submit() {
        val s = _state.value
        val file = s.imageFile ?: return
        val category = s.category ?: return
        val lat = s.latitude ?: return
        val lng = s.longitude ?: return
        viewModelScope.launch {
            _state.update { it.copy(submitting = true, error = null) }
            try {
                val a = s.analysis
                val aiAgrees = s.verdict == Verdict.ACCEPTED && a?.category == category
                container.database.pendingDao().insert(
                    PendingReport(
                        id = UUID.randomUUID().toString(),
                        reporterId = profile.uid, reporterName = profile.name,
                        imagePath = file.absolutePath, description = s.description.trim(),
                        category = category.name, aiCategory = a?.category?.name.orEmpty(),
                        aiConfidence = if (aiAgrees) a?.confidence ?: 0.0 else (a?.confidence ?: 0.0) * 0.5,
                        aiVerdict = if (aiAgrees) "ACCEPTED" else "USER_CONFIRMED",
                        aiSummary = a?.summary.orEmpty(),
                        severity = a?.severity ?: 3, locationImportance = a?.locationImportance ?: 1,
                        latitude = lat, longitude = lng, address = s.address,
                        createdAt = System.currentTimeMillis()
                    )
                )
                SyncWorker.enqueue(context)
                container.appScope.launch { container.reportRepo.syncAll(profile.uid) }
                _state.update { ReportUiState(latitude = lat, longitude = lng, address = s.address, done = true) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _state.update { it.copy(submitting = false, error = "Could not save the report: ${e.localizedMessage}") }
            }
        }
    }
    fun reset() = _state.update { it.copy(done = false) }
}
