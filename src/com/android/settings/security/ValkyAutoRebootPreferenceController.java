/*
 * Copyright (C) 2026 The ValkyOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settings.security;

import android.content.Context;
import android.provider.Settings;

import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.TwoStatePreference;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

/** Toggle for the ValkyOS automatic security reboot (configurable lock interval). */
public final class ValkyAutoRebootPreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {
    private Fragment mHost;

    public void setHost(Fragment host) {
        mHost = host;
    }

    private static final String KEY = "valkyos_auto_reboot_enabled";

    public ValkyAutoRebootPreferenceController(Context context) {
        super(context, KEY);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    private boolean isChecked() {
        return Settings.Global.getInt(mContext.getContentResolver(), KEY, 1) != 0;
    }

    @Override
    public void updateState(Preference preference) {
        ((TwoStatePreference) preference).setChecked(isChecked());
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object value) {
        if (!(value instanceof Boolean)) return false;
        boolean enabled = (Boolean) value;
        if (enabled == isChecked()) return false;
        String action = mContext.getString(enabled
                ? R.string.vsc_reboot_enable : R.string.vsc_reboot_disable);
        VscRebootAuth.request(mHost, action, VscRebootReference.current(mContext), () -> {
            boolean ok = Settings.Global.putInt(mContext.getContentResolver(), KEY, enabled ? 1 : 0);
            updateState(preference);
            return ok;
        });
        // Reject the optimistic toggle. Only the authenticated callback refreshes the UI.
        return false;
    }
}
