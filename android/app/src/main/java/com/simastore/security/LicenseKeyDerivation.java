package com.simastore.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import javax.crypto.spec.SecretKeySpec;

/** Derives the symmetric key used for offline license storage. */
public final class LicenseKeyDerivation {
    public static final String KEY_MATERIAL = "SIMA-Store-Secret-Key";
    private LicenseKeyDerivation() {}

    public static SecretKeySpec aes256Key() throws NoSuchAlgorithmException {
        byte[] keyBytes = MessageDigest.getInstance("SHA-256")
                .digest(HARDCODED_PASSPHRASE.getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(keyBytes, "AES");
    }
}
