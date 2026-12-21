// SPDX-License-Identifier: Apache-2.0
package com.android.settings.security;

import static android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG;
import static android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL;

import android.Manifest;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;
import android.os.UserManager;
import android.service.notification.NotificationListenerService;
import android.widget.Toast;

import com.android.settings.R;

import java.util.function.Consumer;

/** One pending notification listener grant per screen. Never cache authentication. */
public final class VscNotificationAuth {
    private CancellationSignal mPending;

    public boolean isPending() {
        return mPending != null;
    }

    public void cancel() {
        CancellationSignal current = mPending;
        mPending = null;
        if (current != null) current.cancel();
    }

    private static ServiceInfo listener(Activity host, ComponentName cn, int userId) {
        if (cn == null || userId != host.getUserId() || host.isFinishing() || host.isDestroyed()
                || host.getSystemService(UserManager.class).isManagedProfile()
                || cn.flattenToString().length()
                        > android.app.NotificationManager.MAX_SERVICE_COMPONENT_NAME_LENGTH) {
            return null;
        }
        Intent intent = new Intent(NotificationListenerService.SERVICE_INTERFACE)
                .setPackage(cn.getPackageName());
        for (var match : host.getPackageManager().queryIntentServices(intent, 0)) {
            ServiceInfo info = match.serviceInfo;
            if (info != null && cn.equals(info.getComponentName())
                    && Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE.equals(info.permission)
                    && info.enabled && info.applicationInfo.enabled) {
                return info;
            }
        }
        return null;
    }

    private static void reject(Activity host, int message, Consumer<Boolean> result) {
        Toast.makeText(host, message, Toast.LENGTH_LONG).show();
        result.accept(false);
    }

    public void request(Activity host, ComponentName cn, int userId, Consumer<Boolean> result) {
        if (isPending()) return;
        KeyguardManager lock = host.getSystemService(KeyguardManager.class);
        if (lock == null || !lock.isDeviceSecure()) {
            reject(host, R.string.vsc_notifications_lock, result);
            return;
        }
        ServiceInfo before = listener(host, cn, userId);
        if (before == null || lock.isDeviceLocked()) {
            reject(host, R.string.vsc_notifications_failed, result);
            return;
        }
        final int uid = before.applicationInfo.uid;
        final long version = before.applicationInfo.longVersionCode;
        CancellationSignal signal = new CancellationSignal();
        mPending = signal;
        BiometricPrompt.AuthenticationCallback callback = new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationError(int code, CharSequence message) {
                if (mPending != signal) return;
                mPending = null;
                if (!host.isDestroyed() && !host.isFinishing()) result.accept(false);
            }

            @Override
            public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult auth) {
                if (mPending != signal) return;
                mPending = null;
                if (host.isDestroyed() || host.isFinishing()) return;
                ServiceInfo now = listener(host, cn, userId);
                if (now == null || uid != now.applicationInfo.uid
                        || version != now.applicationInfo.longVersionCode
                        || !lock.isDeviceSecure() || lock.isDeviceLocked()) {
                    reject(host, R.string.vsc_notifications_failed, result);
                    return;
                }
                result.accept(true);
            }
        };
        try {
            new BiometricPrompt.Builder(host)
                    .setTitle(host.getString(R.string.vsc_notifications_title))
                    .setSubtitle(host.getString(R.string.vsc_notifications_confirm,
                            cn.getPackageName()))
                    .setAllowedAuthenticators(BIOMETRIC_STRONG | DEVICE_CREDENTIAL)
                    .build()
                    .authenticate(signal, host.getMainExecutor(), callback);
        } catch (RuntimeException e) {
            cancel();
            reject(host, R.string.vsc_notifications_failed, result);
        }
    }
}
