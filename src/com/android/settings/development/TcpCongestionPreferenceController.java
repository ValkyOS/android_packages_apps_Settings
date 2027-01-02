/*
 * Copyright (C) 2027 The ValkyOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settings.development;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemProperties;
import android.os.UserManager;
import android.provider.Settings;
import android.widget.Toast;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.PreferenceControllerMixin;
import com.android.settingslib.development.DeveloperOptionsPreferenceController;
import com.android.settingslib.development.DevelopmentSettingsEnabler;

/** Only system_server can request a kernel change and publish the verified result. */
public final class TcpCongestionPreferenceController extends DeveloperOptionsPreferenceController
        implements Preference.OnPreferenceChangeListener, PreferenceControllerMixin {
    private static final String KEY = "valky_tcp_congestion";
    private static final String ACTIVE = "sys.valky.tcp.active";
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mCheck = this::checkResult;
    private String mPending;
    private int mAttempts;

    public TcpCongestionPreferenceController(Context context) {
        super(context);
    }

    @Override public String getPreferenceKey() {
        return KEY;
    }

    private static boolean valid(Object value) {
        return "cubic".equals(value) || "bbr".equals(value);
    }

    @Override public boolean isAvailable() {
        final UserManager users = mContext.getSystemService(UserManager.class);
        return users != null && users.isSystemUser() && users.isAdminUser()
                && !users.hasUserRestriction(UserManager.DISALLOW_DEBUGGING_FEATURES)
                && valid(SystemProperties.get(ACTIVE));
    }

    @Override public void updateState(Preference preference) {
        final ListPreference list = (ListPreference) preference;
        final String active = SystemProperties.get(ACTIVE);
        list.setVisible(valid(active));
        if (!valid(active)) return;
        list.setValue(active);
        list.setSummary(mPending == null
                ? mContext.getString(R.string.valky_tcp_summary, "bbr".equals(active) ? "BBR" : "CUBIC")
                : mContext.getString(R.string.valky_tcp_applying));
    }

    @Override public boolean onPreferenceChange(Preference preference, Object value) {
        if (!valid(value) || !isAvailable() || mPending != null
                || !DevelopmentSettingsEnabler.isDevelopmentSettingsEnabled(mContext)) {
            return false;
        }
        if (!Settings.Secure.putString(mContext.getContentResolver(), KEY, (String) value)) {
            showError();
            return false;
        }
        mPending = (String) value;
        mAttempts = 0;
        preference.setEnabled(false);
        updateState(preference);
        mHandler.postDelayed(mCheck, 150);
        return false; // The kernel readback, not the dialog, commits the displayed choice.
    }

    private void checkResult() {
        if (mPending == null || mPreference == null) return;
        if (!mPending.equals(SystemProperties.get(ACTIVE))) {
            if (++mAttempts < 16) {
                mHandler.postDelayed(mCheck, 150);
                return;
            }
            showError();
        }
        mPending = null;
        updateState(mPreference);
        mPreference.setEnabled(DevelopmentSettingsEnabler.isDevelopmentSettingsEnabled(mContext));
    }

    private void showError() {
        Toast.makeText(mContext, R.string.valky_tcp_error, Toast.LENGTH_LONG).show();
    }

    @Override protected void onDeveloperOptionsSwitchDisabled() {
        mHandler.removeCallbacks(mCheck);
        mPending = null;
        Settings.Secure.putString(mContext.getContentResolver(), KEY, null);
        if (mPreference != null) {
            super.onDeveloperOptionsSwitchDisabled();
            updateState(mPreference);
        }
    }
}
