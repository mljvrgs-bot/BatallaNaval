package com.caos.batallanaval.data.remote

import com.caos.batallanaval.domain.model.UserProfile
import com.caos.batallanaval.domain.repository.AuthRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirebaseAuthService(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
) : AuthRepository {

    override val currentUserId: String?
        get() = auth.currentUser?.uid

    override val isUserLoggedIn: Boolean
        get() = auth.currentUser != null

    override fun observeAuthState(): Flow<Boolean> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser != null)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun login(email: String, password: String): Result<UserProfile> {
        return try {
            val authResult = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val uid = authResult.user?.uid ?: return Result.failure(Exception("No se pudo obtener el ID de usuario"))

            val snapshot = database.reference.child("users").child(uid).get().await()
            val profile = snapshot.getValue(UserProfile::class.java) ?: UserProfile(
                uid = uid,
                captainName = authResult.user?.displayName ?: "Capitán",
                email = email.trim()
            )
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseAuthError(e)))
        }
    }

    override suspend fun register(
        captainName: String,
        email: String,
        password: String
    ): Result<UserProfile> {
        return try {
            val authResult = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = authResult.user ?: return Result.failure(Exception("Error al crear el usuario"))

            val profileUpdates = UserProfileChangeRequest.Builder()
                .setDisplayName(captainName.trim())
                .build()
            user.updateProfile(profileUpdates).await()

            val newProfile = UserProfile(
                uid = user.uid,
                captainName = captainName.trim(),
                email = email.trim()
            )

            database.reference.child("users").child(user.uid).setValue(newProfile).await()
            Result.success(newProfile)
        } catch (e: Exception) {
            Result.failure(Exception(mapFirebaseAuthError(e)))
        }
    }

    override fun logout() {
        auth.signOut()
    }

    private fun mapFirebaseAuthError(e: Exception): String {
        val msg = e.message.orEmpty()
        return when {
            msg.contains("badly formatted", ignoreCase = true) -> "El formato del correo no es válido."
            msg.contains("password is invalid", ignoreCase = true) ||
                    msg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) -> "Correo o contraseña incorrectos."
            msg.contains("no user record", ignoreCase = true) -> "No existe una cuenta con este correo."
            msg.contains("already in use", ignoreCase = true) -> "Este correo ya está registrado."
            msg.contains("at least 6 characters", ignoreCase = true) -> "La contraseña debe tener al menos 6 caracteres."
            msg.contains("network error", ignoreCase = true) -> "Sin conexión a internet."
            else -> "Error de autenticación: ${e.localizedMessage ?: "Intenta nuevamente"}"
        }
    }
}