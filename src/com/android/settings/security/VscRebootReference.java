package com.android.settings.security;

import android.content.Context;
import android.provider.Settings;
import android.util.AtomicFile;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.AEADBadTagException;

final class VscRebootReference {
    private static final String ALIAS = "valkyos.settings.vsc.reboot.v1";
    private static final String SETTING = "valkyos_auto_reboot_enabled";
    private static final byte[] DOMAIN = ("VSC/v1/global/" + SETTING)
            .getBytes(StandardCharsets.UTF_8);

    enum State { BUSY, EMPTY, MATCH, DIFFERENT, INVALID, MISSING, ERROR }

    // Only an explicit save may replace the reference. Never write Settings.Global.
    static synchronized State check(Context context, byte[] approved) {
        boolean save = approved != null;
        try {
            AtomicFile file = new AtomicFile(new File(context.createCredentialProtectedStorageContext()
                    .getNoBackupFilesDir(), "vsc-reboot-v1.bin"));
            KeyStore store = KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            boolean exists = file.getBaseFile().exists();
            boolean hasKey = store.containsAlias(ALIAS);
            if (!save && !exists) return hasKey ? State.MISSING : State.EMPTY;
            if (!hasKey && exists) return State.MISSING;
            VscKey key = VscKey.load(ALIAS, !hasKey, false);
            if (save) {
                if (!Arrays.equals(approved, current(context))) return State.ERROR;
                byte[] record = VscCipher.seal(key.key, DOMAIN, approved);
                FileOutputStream out = file.startWrite();
                try {
                    out.write(record);
                    file.finishWrite(out);
                } catch (Exception e) {
                    file.failWrite(out);
                    throw e;
                }
            }
            // A legacy reference has one state byte and implicitly means eight hours.
            long size = file.getBaseFile().length();
            if (size != 29 && size != 31) return State.INVALID;
            byte[] value = VscCipher.open(key.key, DOMAIN, file.readFully());
            if (value.length != 1 && value.length != 3) return State.INVALID;
            if (value[0] != 0 && value[0] != 1) return State.INVALID;
            if (value.length == 1) value = encode(value[0], 480);
            return Arrays.equals(value, current(context)) ? State.MATCH : State.DIFFERENT;
        } catch (AEADBadTagException e) {
            return State.INVALID;
        } catch (Exception e) {
            return State.ERROR;
        }
    }

    private static byte[] encode(int enabled, int minutes) {
        return new byte[]{(byte) enabled, (byte) (minutes >>> 8), (byte) minutes};
    }

    static byte[] current(Context context) {
        int enabled = Settings.Global.getInt(context.getContentResolver(), SETTING, 1);
        return encode(enabled == 0 ? 0 : 1, ValkyRebootIntervalController.readMinutes(context));
    }
}
