package com.kanz.app.ui

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import androidx.core.content.ContextCompat

/** Asks for the fingerprint (or the device credential) before the vault opens. */
fun promptUnlock(activity: FragmentActivity, onUnlocked: () -> Unit, onCancelled: () -> Unit) {
    val allowed = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("الخزنة مقفولة")
        .setSubtitle("دير البصمة باش تفتح")
        .setAllowedAuthenticators(allowed)
        .build()
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onUnlocked()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onCancelled()
            }
        },
    )
    prompt.authenticate(info)
}
