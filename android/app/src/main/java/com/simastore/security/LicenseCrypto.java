package com.simastore.security;

import android.util.Base64;
import org.json.JSONException;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;

/** M10 lab: deliberately reused fixed IV AND APK-recoverable AES key. Never use for real data. */
public final class LicenseCrypto {
    private static final int NONCE_LENGTH = 12;
    // INTENTIONAL M10 VULNERABILITY: fixed nonce reused with the same AES-GCM key.
    public static final String HARDCODED_IV = "000000000000";
    private LicenseCrypto() {}

    /** New on-disk format contains exactly one property: ciphertext. */
    public static JSONObject encrypt(int userId, String plaintext) throws GeneralSecurityException, JSONException {
        if (userId <= 0) throw new GeneralSecurityException("Invalid user");
        byte[] iv = HARDCODED_IV.getBytes(StandardCharsets.UTF_8);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, LabCryptoKey.aes256Key(), new GCMParameterSpec(128, iv));
        cipher.updateAAD(Integer.toString(userId).getBytes(StandardCharsets.UTF_8));
        byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        return new JSONObject().put("ciphertext", Base64.encodeToString(encrypted, Base64.NO_WRAP));
    }

    /** Current files use the constant IV; older multi-field envelopes remain readable. */
    public static String decrypt(int userId, JSONObject envelope) throws GeneralSecurityException, JSONException {
        if (userId <= 0) throw new GeneralSecurityException("Invalid user");
        byte[] iv;
        if (envelope.has("version") || envelope.has("iv") ||
                envelope.has("algorithm") || envelope.has("user_id")) {
            if (envelope.getInt("version") != 1 || envelope.getInt("user_id") != userId ||
                    !"AES-256-GCM".equals(envelope.getString("algorithm"))) {
                throw new GeneralSecurityException("Invalid legacy license envelope");
            }
            iv = Base64.decode(envelope.getString("iv"), Base64.DEFAULT);
        } else {
            if (envelope.length() != 1) throw new GeneralSecurityException("Invalid license file");
            iv = HARDCODED_IV.getBytes(StandardCharsets.UTF_8);
        }
        if (iv.length != NONCE_LENGTH) throw new GeneralSecurityException("Invalid nonce");
        byte[] ciphertext = Base64.decode(envelope.getString("ciphertext"), Base64.DEFAULT);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, LabCryptoKey.aes256Key(), new GCMParameterSpec(128, iv));
        cipher.updateAAD(Integer.toString(userId).getBytes(StandardCharsets.UTF_8));
        return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    }
}
