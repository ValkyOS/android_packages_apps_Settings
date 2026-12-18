package com.android.settings.security;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyInfo;
import android.security.keystore.KeyProperties;
import java.security.KeyStore;
import java.security.InvalidKeyException;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;

final class VscKey {
    private static final String PROVIDER = "AndroidKeyStore";
    final SecretKey key;
    final String level;

    private VscKey(SecretKey key, boolean strong) throws Exception {
        KeyInfo info = (KeyInfo) SecretKeyFactory.getInstance("AES", PROVIDER)
                .getKeySpec(key, KeyInfo.class);
        int security = info.getSecurityLevel();
        if (info.getKeySize() != 256) throw new InvalidKeyException();
        if (security == KeyProperties.SECURITY_LEVEL_STRONGBOX) {
            level = "STRONGBOX";
        } else if (!strong && security == KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT) {
            level = "TEE";
        } else {
            throw new InvalidKeyException("Hardware requirement not met");
        }
        this.key = key;
    }

    // Only call with a fixed alias owned by this application. Never replace a lost key.
    static VscKey load(String alias, boolean create, boolean strong) throws Exception {
        KeyStore store = KeyStore.getInstance(PROVIDER);
        store.load(null);
        if (create) {
            if (store.containsAlias(alias)) throw new InvalidKeyException("Already exists");
            KeyGenerator generator = KeyGenerator.getInstance("AES", PROVIDER);
            generator.init(new KeyGenParameterSpec.Builder(alias,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setKeySize(256)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .setIsStrongBoxBacked(strong).build());
            generator.generateKey();
        }
        SecretKey key = (SecretKey) store.getKey(alias, null);
        if (key == null) throw new InvalidKeyException("Missing key");
        return new VscKey(key, strong);
    }
}
