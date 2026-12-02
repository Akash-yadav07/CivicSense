package com.civicsense.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** A report saved locally, waiting to be uploaded by [com.civicsense.app.work.SyncWorker]. */
@Entity(tableName = "pending_reports")
data class PendingReport(
    @PrimaryKey val id: String,
    val reporterId: String,
    val reporterName: String,
    val imagePath: String,
    val description: String,
    val category: String,
    val aiCategory: String,
    val aiConfidence: Double,
    val aiVerdict: String,
    val aiSummary: String,
    val severity: Int,
    val locationImportance: Int,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val createdAt: Long,
    val lastError: String = ""
)

@Dao
interface PendingReportDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(report: PendingReport)

    @Query("SELECT * FROM pending_reports ORDER BY createdAt ASC")
    suspend fun getAll(): List<PendingReport>

    @Query("SELECT * FROM pending_reports WHERE reporterId = :uid ORDER BY createdAt DESC")
    fun observe(uid: String): Flow<List<PendingReport>>

    @Query("UPDATE pending_reports SET lastError = :error WHERE id = :id")
    suspend fun setError(id: String, error: String)

    @Query("DELETE FROM pending_reports WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(entities = [PendingReport::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun pendingDao(): PendingReportDao
}
