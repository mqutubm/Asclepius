package com.health.companion.core.domain.auth

interface AuthClient {
    val isDemoSignIn: Boolean get() = false
    val isSignedIn: Boolean
    /** Display name of the signed-in user (e.g. FirebaseUser.displayName), or null. */
    val displayName: String?
    suspend fun signIn(): Result<Unit>
    /**
     * Exchanges a Google ID token (from the Google Sign-In intent) for a session.
     * Default delegates to [signIn] so the mock client works without a real token.
     */
    suspend fun signInWithGoogle(idToken: String): Result<Unit> = signIn()
    fun signOut()
}
