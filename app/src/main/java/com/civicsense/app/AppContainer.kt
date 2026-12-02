package com.civicsense.app

import android.content.Context
import androidx.room.Room
import com.civicsense.app.data.AuthRepository
import com.civicsense.app.data.ReportRepository
import com.civicsense.app.data.local.AppDatabase
import com.civicsense.app.data.remote.GeminiService
import com.civicsense.app.util.LocationHelper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Simple manual dependency container (no DI framework). */
class AppContainer(val context: Context) {
    val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance().apply {
        maxUploadRetryTimeMillis = 20_000
        maxOperationRetryTimeMillis = 20_000
    }

    val database: AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, "civicsense.db").build()

    val authRepo = AuthRepository(auth, firestore)
    val reportRepo = ReportRepository(firestore, storage, database.pendingDao())
    val gemini = GeminiService(BuildConfig.GEMINI_API_KEY, BuildConfig.GEMINI_MODEL)
    val location = LocationHelper(context)
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
