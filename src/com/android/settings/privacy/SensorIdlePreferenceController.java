// SPDX-License-Identifier: Apache-2.0
package com.android.settings.privacy;

import android.content.Context;
import android.os.UserManager;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

/** The delay belongs to the current user and remains editable while access is off. */
public final class SensorIdlePreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {
    private static final String CAMERA_KEY = "valky_camera_idle_minutes";
    private static final String MIC_KEY = "valky_mic_idle_minutes";

    public SensorIdlePreferenceController(Context context, String key) {
        super(context, key);
        if (!CAMERA_KEY.equals(key) && !MIC_KEY.equals(key)) {
            throw new IllegalArgumentException("Unexpected privacy timeout key");
        }
    }

    @Override
    public int getAvailabilityStatus() {
        boolean camera = CAMERA_KEY.equals(getPreferenceKey());
        UserManager users = mContext.getSystemService(UserManager.class);
        if (users == null || users.isProfile() || users.hasUserRestriction(camera
                ? UserManager.DISALLOW_CAMERA_TOGGLE : UserManager.DISALLOW_MICROPHONE_TOGGLE)) {
            return UNSUPPORTED_ON_DEVICE;
        }
        return camera
                ? new CameraToggleController(mContext, "privacy_camera_toggle").getAvailabilityStatus()
                : new MicToggleController(mContext, "privacy_mic_toggle").getAvailabilityStatus();
    }

    @Override
    public void updateState(Preference preference) {
        ListPreference list = (ListPreference) preference;
        String value = Settings.Secure.getString(mContext.getContentResolver(), getPreferenceKey());
        list.setValue(value != null && list.findIndexOfValue(value) >= 0 ? value : "0");
        list.setSummaryProvider(p -> {
            String selection = ((ListPreference) p).getValue();
            if ("0".equals(selection)) return mContext.getString(R.string.va137_never);
            return mContext.getString(R.string.va137_sensor_idle_summary,
                    ((ListPreference) p).getEntry());
        });
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object value) {
        if (!(value instanceof String choice) || !(preference instanceof ListPreference list)
                || list.findIndexOfValue(choice) < 0 || !isAvailable()) return false;
        return Settings.Secure.putString(mContext.getContentResolver(), getPreferenceKey(), choice);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_privacy;
    }
}
