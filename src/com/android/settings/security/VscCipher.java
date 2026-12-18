package com.android.settings.security;

import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class VscCipher {
    private static final String MODE = "AES/GCM/NoPadding";
    private static final int IV = 12;
    private static final int TAG = 16;

    static byte[] seal(SecretKey key, byte[] context, byte[] data)
            throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(MODE);
        cipher.init(Cipher.ENCRYPT_MODE, key);
        cipher.updateAAD(context);
        byte[] iv = cipher.getIV();
        if (iv.length != IV) throw new GeneralSecurityException("IV");
        byte[] encrypted = cipher.doFinal(data);
        byte[] record = Arrays.copyOf(iv, IV + encrypted.length);
        System.arraycopy(encrypted, 0, record, IV, encrypted.length);
        return record;
    }

    static byte[] open(SecretKey key, byte[] context, byte[] record)
            throws GeneralSecurityException {
        if (record.length < IV + TAG) throw new GeneralSecurityException("Length");
        Cipher cipher = Cipher.getInstance(MODE);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG * 8, record, 0, IV));
        cipher.updateAAD(context);
        return cipher.doFinal(record, IV, record.length - IV);
    }
}
