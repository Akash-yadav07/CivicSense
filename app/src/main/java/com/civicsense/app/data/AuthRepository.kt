package com.civicsense.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class AuthRepository(private val auth: FirebaseAuth, private val db: FirebaseFirestore) {

    val currentUser: FirebaseUser? get() = auth.currentUser

    suspend fun register(name: String, email: String, password: String, role: String): UserProfile {
        val result = auth.createUserWithEmailAndPassword(email, password).await()
        val uid = result.user!!.uid
        val profile = UserProfile(uid = uid, name = name, email = email, role = role)
        // Firestore queues the write and sends it when online, so don't block the UI forever on it.
        val write = db.collection("users").document(uid).set(profile)
        withTimeoutOrNull(8_000) { write.await() }
        return profile
    }

    suspend fun login(email: String, password: String): UserProfile {
        val result = auth.signInWithEmailAndPassword(email, password).await()
        val uid = result.user!!.uid
        val loaded = runCatching { withTimeoutOrNull(8_000) { loadProfile(uid) } }.getOrNull()
        return loaded ?: UserProfile(uid = uid, email = email, name = email.substringBefore('@'))
    }

    suspend fun loadProfile(uid: String): UserProfile? =
        db.collection("users").document(uid).get().await().toObject(UserProfile::class.java)

    suspend fun saveFcmToken(uid: String, token: String) {
        db.collection("users").document(uid).set(mapOf("fcmToken" to token), SetOptions.merge()).await()
    }

    fun logout() = auth.signOut()
}