package com.health.companion.core.data.auth

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.health.companion.core.domain.auth.AuthClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/** Exchanges a Google ID token for a Firebase session. */
@Singleton
class FirebaseAuthClient @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
) : AuthClient {

    override val isSignedIn: Boolean
        get() = firebaseAuth.currentUser != null

    override val displayName: String?
        get() = firebaseAuth.currentUser?.displayName

    override suspend fun signIn(): Result<Unit> =
        Result.failure(IllegalStateException("Use signInWithGoogle(idToken) for Google Sign-In."))

    override suspend fun signInWithGoogle(idToken: String): Result<Unit> =
        try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            firebaseAuth.signInWithCredential(credential).await()
            Result.success(Unit)
        } catch (error: CancellationException) {
            throw error
        } catch (_: FirebaseNetworkException) {
            Log.w("GoogleSignInFlow", "Firebase session exchange failed with a network error")
            Result.failure(IllegalStateException("Could not reach Firebase. Check this device's internet connection and try again."))
        } catch (error: FirebaseAuthException) {
            Log.w("GoogleSignInFlow", "Firebase session exchange failed with ${error.errorCode}")
            Result.failure(IllegalStateException("Firebase sign-in failed (${error.errorCode})."))
        } catch (error: Exception) {
            Log.w("GoogleSignInFlow", "Firebase session exchange failed with ${error.javaClass.simpleName}")
            Result.failure(IllegalStateException("Could not complete Firebase sign-in. Try again."))
        }

    override fun signOut() {
        firebaseAuth.signOut()
    }
}
