package com.bazeengatech.newbornmonitor

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserSession(val id: String, val email: String)

interface AuthRepository {
    val currentSession: Flow<UserSession?>
    suspend fun signInWithEmail(email: String): Result<Unit>
    suspend fun signOut(): Result<Unit>
}

class DefaultAuthRepository : AuthRepository {
    private val _session = MutableStateFlow<UserSession?>(null)
    override val currentSession: Flow<UserSession?> = _session.asStateFlow()

    override suspend fun signInWithEmail(email: String): Result<Unit> {
        _session.value = UserSession(id = "user-123", email = email)
        return Result.success(Unit)
    }

    override suspend fun signOut(): Result<Unit> {
        _session.value = null
        return Result.success(Unit)
    }
}
