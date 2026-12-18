/* SPDX-License-Identifier: Apache-2.0 */
package com.android.settings.security;

import android.content.Context;
import android.icu.text.MeasureFormat;
import android.icu.util.Measure;
import android.icu.util.MeasureUnit;
import android.provider.Settings;

import androidx.fragment.app.Fragment;
import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

/** Lock interval in minutes. Keep in sync with ValkyAutoRebootService. */
public final class ValkyRebootIntervalController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {
    private Fragment mHost;

    public void setHost(Fragment host) {
        mHost = host;
    }

    private static final String KEY = "valkyos_auto_reboot_minutes";
    private static final int[] MINUTES = {
        10, 30, 60, 120, 240, 360, 480, 720, 1080, 1440, 2160, 2880, 4320
    };

    public ValkyRebootIntervalController(Context context) {
        super(context, KEY);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    static int readMinutes(Context context) {
        int saved = Settings.Global.getInt(context.getContentResolver(), KEY, 480);
        for (int minutes : MINUTES) {
            if (minutes == saved) return saved;
        }
        return 480;
    }

    @Override
    public void updateState(Preference preference) {
        ListPreference list = (ListPreference) preference;
        MeasureFormat format = MeasureFormat.getInstance(
                mContext.getResources().getConfiguration().getLocales().get(0),
                MeasureFormat.FormatWidth.WIDE);
        String[] entries = new String[MINUTES.length];
        String[] values = new String[MINUTES.length];
        for (int i = 0; i < MINUTES.length; i++) {
            int m = MINUTES[i];
            entries[i] = format.format(new Measure(m < 60 ? m : m / 60,
                    m < 60 ? MeasureUnit.MINUTE : MeasureUnit.HOUR));
            values[i] = Integer.toString(m);
        }
        list.setEntries(entries);
        list.setEntryValues(values);
        list.setValue(Integer.toString(readMinutes(mContext)));
        list.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object value) {
        for (int minutes : MINUTES) {
            if (Integer.toString(minutes).equals(value)) {
                if (minutes == readMinutes(mContext) || !preference.isEnabled()) return false;
                ListPreference list = (ListPreference) preference;
                int index = list.findIndexOfValue((String) value);
                if (index < 0) return false;
                String action = mContext.getString(R.string.vsc_reboot_interval,
                        list.getEntries()[index]);
                VscRebootAuth.request(mHost, action, VscRebootReference.current(mContext), () -> {
                    boolean ok = Settings.Global.putInt(mContext.getContentResolver(), KEY, minutes);
                    updateState(preference);
                    return ok;
                });
                return false;
            }
        }
        return false;
    }
}
