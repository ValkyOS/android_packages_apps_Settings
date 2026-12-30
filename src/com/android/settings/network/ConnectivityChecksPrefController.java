package com.android.settings.network;

import android.content.Context;
import android.content.Intent;
import android.os.UserHandle;
import android.ext.settings.ConnChecksSetting;

import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.ext.IntSettingPrefController;
import com.android.settings.ext.RadioButtonPickerFragment2;

public class ConnectivityChecksPrefController extends IntSettingPrefController {

    public ConnectivityChecksPrefController(Context ctx, String key) {
        super(ctx, key, ConnChecksSetting.SYS_PROP);
    }

    @Override
    protected boolean setValue(int val) {
        if (!super.setValue(val)) return false;
        // This is a system-wide property. NetworkStack reads the value itself.
        mContext.sendBroadcastAsUser(new Intent("org.valkyos.action.CONNECTIVITY_CHECKS_CHANGED")
                .addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY), UserHandle.SYSTEM,
                "android.permission.MAINLINE_NETWORK_STACK");
        return true;
    }

    @Override
    protected void getEntries(Entries entries) {
        entries.add(R.string.conn_checks_grapheneos_server, ConnChecksSetting.VAL_GRAPHENEOS);
        entries.add(R.string.conn_checks_google_server, ConnChecksSetting.VAL_STANDARD);
        entries.add(R.string.conn_checks_disabled, ConnChecksSetting.VAL_DISABLED);
    }

    @Override
    public void addPrefsAfterList(RadioButtonPickerFragment2 fragment, PreferenceScreen screen) {
        addFooterPreference(screen, R.string.conn_checks_footer);
    }
}
