// SPDX-License-Identifier: Apache-2.0
package com.android.settings.connecteddevice;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.UserManager;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

/** Both radios are shared across users. Only an unrestricted admin may change the timers. */
public final class RadioIdlePreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {
    private final boolean mNfc;

    public RadioIdlePreferenceController(Context context, String key) {
        super(context, key);
        mNfc = "valky_nfc_auto_off_ms".equals(key);
        if (!mNfc && !"valky_bluetooth_auto_off_ms".equals(key)) {
            throw new IllegalArgumentException("Unknown wireless timer");
        }
    }

    @Override
    public int getAvailabilityStatus() {
        UserManager um = mContext.getSystemService(UserManager.class);
        String feature = mNfc ? PackageManager.FEATURE_NFC : PackageManager.FEATURE_BLUETOOTH;
        if (um == null || !um.isAdminUser() || um.isProfile()
                || !mContext.getPackageManager().hasSystemFeature(feature)) {
            return UNSUPPORTED_ON_DEVICE;
        }
        boolean blocked = mNfc
                ? um.hasUserRestriction(UserManager.DISALLOW_CHANGE_NEAR_FIELD_COMMUNICATION_RADIO)
                        || um.hasUserRestriction(UserManager.DISALLOW_NEAR_FIELD_COMMUNICATION_RADIO)
                : um.hasUserRestriction(UserManager.DISALLOW_CONFIG_BLUETOOTH)
                        || um.hasUserRestriction(UserManager.DISALLOW_BLUETOOTH);
        return blocked ? DISABLED_FOR_USER : AVAILABLE;
    }

    @Override
    public void updateState(Preference preference) {
        ListPreference list = (ListPreference) preference;
        String value = Settings.Global.getString(mContext.getContentResolver(), getPreferenceKey());
        list.setValue(value != null && list.findIndexOfValue(value) >= 0 ? value : "0");
        list.setSummaryProvider(p -> {
            ListPreference item = (ListPreference) p;
            if ("0".equals(item.getValue())) return item.getEntry();
            return mContext.getString(mNfc ? R.string.va138_nfc_delay
                    : R.string.va138_bluetooth_delay, item.getEntry());
        });
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object value) {
        if (!(preference instanceof ListPreference list) || !(value instanceof String delay)
                || list.findIndexOfValue(delay) < 0 || getAvailabilityStatus() != AVAILABLE) {
            return false;
        }
        return Settings.Global.putString(mContext.getContentResolver(), getPreferenceKey(), delay);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_connected_devices;
    }
}
