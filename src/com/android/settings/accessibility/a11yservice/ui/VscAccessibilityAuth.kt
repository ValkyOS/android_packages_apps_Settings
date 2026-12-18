package com.android.settings.accessibility.a11yservice.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.widget.Toast
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.android.settings.R
import com.android.settingslib.metadata.PreferenceLifecycleContext

/** Authenticate a single grant in the service details screen. Never cache approval. */
object VscAccessibilityAuth {
    @JvmStatic
    fun requiresAuth(info: AccessibilityServiceInfo): Boolean {
        val app = info.resolveInfo?.serviceInfo?.applicationInfo ?: return true
        return app.flags and ApplicationInfo.FLAG_SYSTEM == 0
    }

    private fun matches(context: Context, info: AccessibilityServiceInfo): Boolean {
        val original = info.resolveInfo?.serviceInfo?.applicationInfo ?: return false
        return try {
            val current = context.packageManager.getServiceInfo(info.componentName, 0)
            current.enabled && current.applicationInfo.enabled &&
                current.applicationInfo.uid == original.uid &&
                current.applicationInfo.longVersionCode == original.longVersionCode
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun request(
        context: PreferenceLifecycleContext,
        info: AccessibilityServiceInfo,
        shortcut: Boolean,
        grant: () -> Unit,
    ) {
        if (!requiresAuth(info)) {
            grant()
            return
        }
        val lifecycle = context.lifecycleOwner.lifecycle
        fun reject(message: Int) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        val lock = context.getSystemService(KeyguardManager::class.java)
        if (lock == null || !lock.isDeviceSecure) {
            reject(R.string.vsc_access_lock)
            return
        }
        if (!matches(context, info)) {
            reject(R.string.vsc_access_failed)
            return
        }
        val signal = CancellationSignal()
        val observer = object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                signal.cancel()
            }
        }
        lifecycle.addObserver(observer)
        val message = if (shortcut) R.string.vsc_access_shortcut else R.string.vsc_access_service
        try {
            BiometricPrompt.Builder(context)
                .setTitle(context.getString(R.string.vsc_access_title))
                .setSubtitle(context.getString(message, info.componentName.packageName))
                .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
                .build()
                .authenticate(signal, context.mainExecutor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationError(code: Int, text: CharSequence) {
                            lifecycle.removeObserver(observer)
                            if (!signal.isCanceled &&
                                lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                                Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                            }
                        }

                        override fun onAuthenticationSucceeded(
                            result: BiometricPrompt.AuthenticationResult
                        ) {
                            lifecycle.removeObserver(observer)
                            if (signal.isCanceled ||
                                !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
                            if (lock.isDeviceLocked || !matches(context, info)) {
                                reject(R.string.vsc_access_failed)
                                return
                            }
                            grant()
                        }
                    })
        } catch (_: RuntimeException) {
            lifecycle.removeObserver(observer)
            signal.cancel()
            reject(R.string.vsc_access_failed)
        }
    }
}
