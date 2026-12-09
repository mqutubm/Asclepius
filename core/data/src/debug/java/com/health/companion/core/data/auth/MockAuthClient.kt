package com.health.companion.core.data.auth

import com.health.companion.core.domain.auth.AuthClient
import javax.inject.Inject
import javax.inject.Singleton

/** Local presentation account. A fresh process starts at the demo sign-in screen. */
@Singleton
class MockAuthClient @Inject constructor() : AuthClient {
    override val isDemoSignIn: Boolean = true

    override var isSignedIn: Boolean = false
        private set

    override val displayName: String?
        get() = if (isSignedIn) "Alex Carter" else null

    override suspend fun signIn(): Result<Unit> {
        isSignedIn = true
        return Result.success(Unit)
    }

    override fun signOut() {
        isSignedIn = false
    }
}
