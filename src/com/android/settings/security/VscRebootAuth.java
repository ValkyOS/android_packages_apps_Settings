/* SPDX-License-Identifier: Apache-2.0 */
package com.android.settings.security;

import static android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG;
import static android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL;

import android.app.KeyguardManager;
import android.content.Context;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;
import android.widget.Toast;

import androidx.fragment.app.Fragment;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import com.android.settings.R;

import java.util.Arrays;
import java.util.function.BooleanSupplier;

/** Each prompt authorizes only the requested operation on the current screen. */
final class VscRebootAuth {
    private VscRebootAuth() {}

    static void request(Fragment host, String action, byte[] expected, BooleanSupplier write) {
        if (host == null || !host.isResumed() || host.getView() == null) return;
        Context context = host.requireContext();
        KeyguardManager lock = context.getSystemService(KeyguardManager.class);
        if (lock == null || !lock.isDeviceSecure()) {
            Toast.makeText(context, R.string.vsc_reboot_lock, Toast.LENGTH_LONG).show();
            return;
        }
        Lifecycle lifecycle = host.getViewLifecycleOwner().getLifecycle();
        CancellationSignal signal = new CancellationSignal();
        DefaultLifecycleObserver observer = new DefaultLifecycleObserver() {
            @Override
            public void onDestroy(LifecycleOwner owner) {
                signal.cancel();
            }
        };
        lifecycle.addObserver(observer);
        BiometricPrompt.AuthenticationCallback callback =
                new BiometricPrompt.AuthenticationCallback() {
            private boolean finished;

            private boolean finish() {
                if (finished) return false;
                finished = true;
                lifecycle.removeObserver(observer);
                return !signal.isCanceled() && lifecycle.getCurrentState().isAtLeast(
                        Lifecycle.State.STARTED);
            }

            @Override
            public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                if (!finish()) return;
                if (lock.isDeviceLocked() || !lock.isDeviceSecure()
                        || !Arrays.equals(expected, VscRebootReference.current(context))
                        || !write.getAsBoolean()) {
                    Toast.makeText(context, R.string.vsc_reboot_retry, Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onAuthenticationError(int code, CharSequence message) {
                if (finish()) Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
            }
        };
        try {
            new BiometricPrompt.Builder(context)
                    .setTitle(context.getString(R.string.vsc_title))
                    .setSubtitle(action)
                    .setAllowedAuthenticators(BIOMETRIC_STRONG | DEVICE_CREDENTIAL)
                    .build()
                    .authenticate(signal, context.getMainExecutor(), callback);
        } catch (RuntimeException e) {
            lifecycle.removeObserver(observer);
            signal.cancel();
            Toast.makeText(context, R.string.vsc_reboot_retry, Toast.LENGTH_LONG).show();
        }
    }
}
