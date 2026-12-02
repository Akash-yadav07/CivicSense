package com.civicsense.app.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.civicsense.app.CivicSenseApp
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** Uploads reports queued in Room once the network is available. */
class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val c = (applicationContext as CivicSenseApp).container
        val uid = c.auth.currentUser?.uid ?: return Result.success()
        val dao = c.database.pendingDao()
        var retry = false
        for (p in dao.getAll()) {
            if (p.reporterId != uid) continue
            try {
                c.reportRepo.syncPending(p)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                retry = true
                dao.setError(p.id, e.localizedMessage ?: "Upload failed")
            }
        }
        return if (retry) Result.retry() else Result.success()
    }

    companion object {
        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("sync_reports", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
