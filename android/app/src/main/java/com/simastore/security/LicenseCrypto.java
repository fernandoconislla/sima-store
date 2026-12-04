package com.simastore.security;

import android.util.Base64;
import org.json.JSONException;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;

/** AES-GCM is sound; the deliberately extractable key in LabCryptoKey is not. */
public final class LicenseCrypto {
    private static final int NONCE_LENGTH = 12;
    private LicenseCrypto() {}

    public static JSONObject encrypt(int userId, String plaintext) throws GeneralSecurityException, JSONException {
        byte[] iv = new byte[NONCE_LENGTH];
        new SecureRandom().nextBytes(iv);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, LabCryptoKey.aes256Key(), new GCMParameterSpec(128, iv));
        cipher.updateAAD(Integer.toString(userId).getBytes(StandardCharsets.UTF_8));
        byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        return new JSONObject().put("version", 1).put("user_id", userId)
                .put("algorithm", "AES-256-GCM")
                .put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                .put("ciphertext", Base64.encodeToString(encrypted, Base64.NO_WRAP));
    }

    public static String decrypt(int userId, JSONObject envelope) throws GeneralSecurityException, JSONException {
        if (envelope.getInt("version") != 1 || envelope.getInt("user_id") != userId ||
                !"AES-256-GCM".equals(envelope.getString("algorithm"))) {
            throw new GeneralSecurityException("Invalid license envelope");
        }
        byte[] iv = Base64.decode(envelope.getString("iv"), Base64.DEFAULT);
        if (iv.length != NONCE_LENGTH) throw new GeneralSecurityException("Invalid nonce");
        byte[] ciphertext = Base64.decode(envelope.getString("ciphertext"), Base64.DEFAULT);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, LabCryptoKey.aes256Key(), new GCMParameterSpec(128, iv));
        cipher.updateAAD(Integer.toString(userId).getBytes(StandardCharsets.UTF_8));
        return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
    }
}
