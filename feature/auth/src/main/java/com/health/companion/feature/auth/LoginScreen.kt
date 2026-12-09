package com.health.companion.feature.auth

import android.app.Activity
import android.content.ActivityNotFoundException
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Login
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes

// Branded login palette (intentionally fixed, independent of the app's light/dark theme).
private val LoginBackground = Color(0xFF0D1117)
private val LoginAccent = Color(0xFF0EA5E9)

@Composable
fun LoginScreen(
    onSignedIn: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) onSignedIn()
    }

    if (viewModel.isDemoSignIn) {
        LoginContent(
            isLoading = uiState.isLoading,
            errorMessage = uiState.errorMessage,
            actionLabel = "Continue as Alex Carter",
            footer = "Demo account for this device. No Google account required.",
            onSignIn = viewModel::signInDemo,
        )
    } else {
        GoogleLoginContent(uiState, viewModel)
    }
}

@Composable
private fun GoogleLoginContent(uiState: LoginUiState, viewModel: LoginViewModel) {
    val context = LocalContext.current

    val googleClient = remember(context) {
        val resId = context.resources.getIdentifier(
            "default_web_client_id", "string", context.packageName,
        )
        val webClientId = if (resId != 0) context.getString(resId).trim() else ""
        if (webClientId.isBlank()) return@remember null

        GoogleSignIn.getClient(
            context,
            GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build(),
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.data == null && result.resultCode == Activity.RESULT_CANCELED) {
            Log.i(GOOGLE_SIGN_IN_TAG, "Google account selection closed without a result")
            viewModel.onSignInError("Google sign-in closed before returning an account. Try again.")
            return@rememberLauncherForActivityResult
        }

        try {
            val idToken = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                .getResult(ApiException::class.java)
                .idToken
            if (idToken.isNullOrBlank()) {
                Log.w(GOOGLE_SIGN_IN_TAG, "Google returned an account without an ID token")
                viewModel.onSignInError("Google returned no sign-in token. Try again.")
            } else {
                viewModel.signInWithGoogle(idToken)
            }
        } catch (error: ApiException) {
            Log.w(GOOGLE_SIGN_IN_TAG, "Google Play services sign-in status ${error.statusCode}")
            viewModel.onSignInError(googleSignInError(error.statusCode))
        }
    }

    LoginContent(
        isLoading = uiState.isLoading,
        errorMessage = uiState.errorMessage,
        onSignIn = launchSignIn@{
            if (googleClient == null) {
                viewModel.onSignInError("This build is missing its Firebase web OAuth client ID.")
                return@launchSignIn
            }

            val playServices = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
            if (playServices != ConnectionResult.SUCCESS) {
                Log.w(GOOGLE_SIGN_IN_TAG, "Google Play services availability status $playServices")
                viewModel.onSignInError("Google Play services is unavailable or needs an update ($playServices).")
                return@launchSignIn
            }

            try {
                launcher.launch(googleClient.signInIntent)
            } catch (_: ActivityNotFoundException) {
                Log.w(GOOGLE_SIGN_IN_TAG, "Google sign-in activity unavailable")
                viewModel.onSignInError("Could not open Google sign-in. Check Google Play services and try again.")
            }
        },
    )
}

private const val GOOGLE_SIGN_IN_TAG = "GoogleSignInFlow"

private fun googleSignInError(statusCode: Int): String = when (statusCode) {
    CommonStatusCodes.NETWORK_ERROR, CommonStatusCodes.TIMEOUT ->
        "Could not reach Google. Check this device's internet connection and try again ($statusCode)."
    CommonStatusCodes.DEVELOPER_ERROR ->
        "Google rejected this build's OAuth configuration. Check its package name, signing certificate, and web client ID ($statusCode)."
    CommonStatusCodes.CANCELED, GoogleSignInStatusCodes.SIGN_IN_CANCELLED ->
        "Google sign-in was cancelled. Try again when you're ready."
    else -> "Google sign-in failed ($statusCode). Try again."
}

@Composable
private fun LoginContent(
    isLoading: Boolean,
    errorMessage: String?,
    actionLabel: String = "Continue with Google",
    footer: String = "Your health data stays private and secure",
    onSignIn: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LoginBackground)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = com.health.companion.core.designsystem.R.drawable.login_logo),
                contentDescription = "Asclepius logo",
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Asclepius",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 40.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Your personal AI health companion",
                color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(64.dp))

            Button(
                onClick = onSignIn,
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF1F2933),
                    disabledContainerColor = Color.White.copy(alpha = 0.7f),
                ),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = LoginAccent,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Login,
                        contentDescription = null,
                        tint = LoginAccent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        actionLabel,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
            }

            errorMessage?.let {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = it,
                    color = Color(0xFFFF7685),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = footer,
                color = Color.White.copy(alpha = 0.45f),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginContentPreview() {
    LoginContent(isLoading = false, errorMessage = null, onSignIn = {})
}

@Preview(showBackground = true)
@Composable
private fun LoginContentLoadingPreview() {
    LoginContent(isLoading = true, errorMessage = null, onSignIn = {})
}
