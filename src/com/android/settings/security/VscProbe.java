package com.android.settings.security;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyInfo;
import android.security.keystore.KeyProperties;
import android.security.keystore.StrongBoxUnavailableException;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.util.UUID;

final class VscProbe {
    enum Result {
        ERROR, UNAVAILABLE, CLEANUP, UNKNOWN, SOFTWARE, TEE, STRONGBOX;

        static Result best(Result first, Result second) {
            for (Result level : new Result[]{STRONGBOX, TEE, SOFTWARE}) {
                if (first == level || second == level) return level;
            }
            return UNKNOWN;
        }
    }

    static Result test(boolean strong) {
        String alias = "valky.vsc.probe." + UUID.randomUUID();
        KeyStore store;
        try {
            store = KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            if (store.containsAlias(alias)) return Result.ERROR;
        } catch (Exception e) {
            return Result.ERROR;
        }
        Result result;
        try {
            result = signAndVerify(alias, strong);
        } catch (StrongBoxUnavailableException e) {
            result = strong ? Result.UNAVAILABLE : Result.ERROR;
        } catch (Exception e) {
            result = Result.ERROR;
        } finally {
            try {
                if (store.containsAlias(alias)) store.deleteEntry(alias);
                if (store.containsAlias(alias)) result = Result.CLEANUP;
            } catch (Exception e) {
                result = Result.CLEANUP;
            }
        }
        return result;
    }

    private static Result signAndVerify(String alias, boolean strong)
            throws java.security.GeneralSecurityException {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("EC", "AndroidKeyStore");
        gen.initialize(new KeyGenParameterSpec.Builder(alias,
                KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY)
                .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setIsStrongBoxBacked(strong).build());
        KeyPair pair = gen.generateKeyPair();
        KeyInfo info = KeyFactory.getInstance("EC", "AndroidKeyStore")
                .getKeySpec(pair.getPrivate(), KeyInfo.class);
        byte[] challenge = new byte[32];
        new SecureRandom().nextBytes(challenge);
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(pair.getPrivate());
        signer.update(challenge);
        byte[] signature = signer.sign();
        Signature verifier = Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(pair.getPublic());
        verifier.update(challenge);
        if (!verifier.verify(signature)) return Result.ERROR;
        switch (info.getSecurityLevel()) {
            case KeyProperties.SECURITY_LEVEL_STRONGBOX: return Result.STRONGBOX;
            case KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT: return Result.TEE;
            case KeyProperties.SECURITY_LEVEL_SOFTWARE: return Result.SOFTWARE;
            default: return Result.UNKNOWN;
        }
    }
}
