package com.caos.batallanaval.domain.repository

import com.caos.batallanaval.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val currentUserId: String?
    val isUserLoggedIn: Boolean
    fun observeAuthState(): Flow<Boolean>
    suspend fun login(email: String, password: String): Result<UserProfile>
    suspend fun register(captainName: String, email: String, password: String): Result<UserProfile>
    fun logout()
}