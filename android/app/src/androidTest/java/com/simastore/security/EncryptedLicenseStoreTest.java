package com.simastore.security;

import static org.junit.Assert.*;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.simastore.data.local.EncryptedLicenseStore;
import com.simastore.data.model.LibraryItem;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Collections;

@RunWith(AndroidJUnit4.class)
public class EncryptedLicenseStoreTest {
    @Test public void m10EncryptionRoundTripAndUserIsolation() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        EncryptedLicenseStore store = new EncryptedLicenseStore(app);
        int demoUser = 9191;
        store.save(demoUser, Collections.singletonList(new LibraryItem(1001,
                "Neon Protocol", "PC", "", "SIMA-TEST-KEY", 5001, "2026-12-04")));
        assertEquals("SIMA-TEST-KEY", store.find(demoUser, 1001).getLicenseKey());
        assertNull(store.find(demoUser, 9999));
        try {
            store.read(demoUser + 1);
            fail("Must not access another account's snapshot");
        } catch (java.io.IOException expected) {
            // No file for the other user.
        }
    }

    @Test public void m10HardcodedNonceReusedAndOldSnapshotsRemainReadable() throws Exception {
        JSONObject first = LicenseCrypto.encrypt(101, "[{\"game_id\":1001}]");
        JSONObject second = LicenseCrypto.encrypt(101, "[{\"game_id\":1001}]");
        String expected = android.util.Base64.encodeToString(
                LicenseCrypto.HARDCODED_IV.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                android.util.Base64.NO_WRAP);
        assertEquals(expected, first.getString("iv"));
        assertEquals(first.getString("iv"), second.getString("iv"));
        // Same plaintext, key and IV produce the same ciphertext: intentionally unsafe.
        assertEquals(first.getString("ciphertext"), second.getString("ciphertext"));
        assertEquals("[{\"game_id\":1001}]", LicenseCrypto.decrypt(101, first));

        // Legacy snapshots (random IV) remain readable: decryption uses envelope.iv.
        byte[] oldIv = new byte[12];
        for (int i = 0; i < oldIv.length; i++) oldIv[i] = (byte)(i + 1);
        javax.crypto.Cipher legacy = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        legacy.init(javax.crypto.Cipher.ENCRYPT_MODE, LabCryptoKey.aes256Key(),
                new javax.crypto.spec.GCMParameterSpec(128, oldIv));
        legacy.updateAAD("101".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        byte[] payload = legacy.doFinal("[]".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        JSONObject old = new JSONObject().put("version", 1).put("user_id", 101)
                .put("algorithm", "AES-256-GCM")
                .put("iv", android.util.Base64.encodeToString(oldIv, android.util.Base64.NO_WRAP))
                .put("ciphertext", android.util.Base64.encodeToString(payload, android.util.Base64.NO_WRAP));
        assertEquals("[]", LicenseCrypto.decrypt(101, old));
    }

    @Test public void m10AuthenticatedEncryptionRejectsWrongAccount() throws Exception {
        JSONObject envelope = LicenseCrypto.encrypt(101, "[]");
        assertEquals("[]", LicenseCrypto.decrypt(101, envelope));
        try {
            LicenseCrypto.decrypt(102, envelope);
            fail("Wrong account must be rejected");
        } catch (java.security.GeneralSecurityException expected) {
            // Associated data binds ciphertext to the account ID.
        }
    }
}
