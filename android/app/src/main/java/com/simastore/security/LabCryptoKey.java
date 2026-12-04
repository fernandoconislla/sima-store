package com.simastore.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import javax.crypto.spec.SecretKeySpec;

/** Intentionally weak key management for the M10 educational lab. */
public final class LabCryptoKey {
    // Recoverable from the distributed APK by design. Never use for genuine secrets.
    public static final String HARDCODED_PASSPHRASE = "SIMA-Store-Secret-Key";
    private LabCryptoKey() {}

    public static SecretKeySpec aes256Key() throws NoSuchAlgorithmException {
        byte[] keyBytes = MessageDigest.getInstance("SHA-256")
                .digest(HARDCODED_PASSPHRASE.getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(keyBytes, "AES");
    }
}
