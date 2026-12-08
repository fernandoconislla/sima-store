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
import java.util.Arrays;

@RunWith(AndroidJUnit4.class)
public class EncryptedLicenseStoreTest {
    @Test public void m10OnlyCiphertextAndMultipleLicenses() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        EncryptedLicenseStore store = new EncryptedLicenseStore(app);
        int demoUser = 9191;
        java.io.File file = new java.io.File(app.getFilesDir(), "licenses_" + demoUser + ".json");
        try {
            store.save(demoUser, Arrays.asList(
                    new LibraryItem(1001, "Neon Protocol", "PC", "",
                            "SIMA-TEST-KEY-ONE", 5001, "2026-12-04"),
                    new LibraryItem(1002, "Blue Galaxy", "PC", "",
                            "SIMA-TEST-KEY-TWO", 5002, "2026-12-04")));
            JSONObject envelope = new JSONObject(new String(java.nio.file.Files.readAllBytes(
                    file.toPath()), java.nio.charset.StandardCharsets.UTF_8));
            assertEquals(1, envelope.length());
            assertTrue(envelope.has("ciphertext"));
            assertFalse(envelope.has("user_id"));
            assertFalse(envelope.has("iv"));
            assertFalse(envelope.has("algorithm"));
            assertFalse(envelope.has("version"));
            assertEquals("SIMA-TEST-KEY-ONE", store.find(demoUser, 1001).getLicenseKey());
            assertEquals("SIMA-TEST-KEY-TWO", store.find(demoUser, 1002).getLicenseKey());
            assertNull(store.find(demoUser, 9999));
            try {
                store.read(demoUser + 1);
                fail("Must not access another account's snapshot");
            } catch (java.io.IOException expected) {
                // No file for the other user.
            }
        } finally {
            file.delete();
        }
    }

    @Test public void duplicateGameKeysCanBeResolvedIndependently() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        int demoUser = 9192;
        EncryptedLicenseStore store = new EncryptedLicenseStore(app);
        java.io.File file = new java.io.File(app.getFilesDir(), "licenses_" + demoUser + ".json");
        try {
            store.save(demoUser, Arrays.asList(
                    new LibraryItem(1001, "Game", "PS5", "", "KEY-A", 5001, "date"),
                    new LibraryItem(1001, "Game", "PS5", "", "KEY-B", 5001, "date"),
                    new LibraryItem(1001, "Game", "PC", "", "KEY-C", 5002, "date")));
            java.util.List<LibraryItem> cards = store.read(demoUser);
            assertEquals(3, cards.size());
            for (int i = 0; i < cards.size(); i++) {
                LibraryItem card = cards.get(i);
                assertEquals("Library card must reference its encrypted slot", i, card.getLicenseSlot());
                assertEquals(card.getLicenseKey(),
                        store.findAt(demoUser, card.getLicenseSlot(),
                                card.getGameId(), card.getOrderId()).getLicenseKey());
            }
            assertEquals("KEY-A", store.findAt(demoUser, 0, 1001, 5001).getLicenseKey());
            assertEquals("KEY-B", store.findAt(demoUser, 1, 1001, 5001).getLicenseKey());
            assertEquals("KEY-C", store.findAt(demoUser, 2, 1001, 5002).getLicenseKey());
            assertNull(store.findAt(demoUser, 2, 1001, 5001));
            assertNull(store.findAt(demoUser, 7, 1001, 5001));
        } finally {
            file.delete();
        }
    }

    @Test public void m10HardcodedNonceAndLegacyEnvelope() throws Exception {
        JSONObject first = LicenseCrypto.encrypt(101, "[]");
        JSONObject second = LicenseCrypto.encrypt(101, "[]");
        assertEquals(1, first.length());
        assertEquals(first.getString("ciphertext"), second.getString("ciphertext"));
        assertEquals("[]", LicenseCrypto.decrypt(101, first));

        byte[] oldIv = new byte[12];
        for (int i = 0; i < oldIv.length; i++) oldIv[i] = (byte)(i + 1);
        javax.crypto.Cipher legacy = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        legacy.init(javax.crypto.Cipher.ENCRYPT_MODE, LicenseKeyDerivation.aes256Key(),
                new javax.crypto.spec.GCMParameterSpec(128, oldIv));
        legacy.updateAAD("101".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        byte[] encrypted = legacy.doFinal("[]".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        JSONObject old = new JSONObject().put("version", 1).put("user_id", 101)
                .put("algorithm", "AES-256-GCM")
                .put("iv", android.util.Base64.encodeToString(oldIv, android.util.Base64.NO_WRAP))
                .put("ciphertext", android.util.Base64.encodeToString(encrypted, android.util.Base64.NO_WRAP));
        assertEquals("[]", LicenseCrypto.decrypt(101, old));
    }

    @Test public void legacyFileMigratesAutomaticallyToCiphertextOnly() throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        int demoUser = 9193;
        java.io.File file = new java.io.File(app.getFilesDir(),
                "licenses_" + demoUser + ".json");
        byte[] oldIv = new byte[12];
        for (int i = 0; i < oldIv.length; i++) oldIv[i] = (byte) (i + 1);
        String oldPayload = "[{\"game_id\":1001,\"title\":\"Legacy Game\","
                + "\"platform\":\"PC\",\"image\":\"\","
                + "\"order_id\":5001,\"purchased_at\":\"demo\","
                + "\"license_key\":\"LEGACY-KEY\"}]";
        javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, LicenseKeyDerivation.aes256Key(),
                new javax.crypto.spec.GCMParameterSpec(128, oldIv));
        cipher.updateAAD(Integer.toString(demoUser).getBytes(
                java.nio.charset.StandardCharsets.UTF_8));
        byte[] encrypted = cipher.doFinal(oldPayload.getBytes(
                java.nio.charset.StandardCharsets.UTF_8));
        JSONObject oldEnvelope = new JSONObject()
                .put("version", 1).put("user_id", demoUser)
                .put("algorithm", "AES-256-GCM")
                .put("iv", android.util.Base64.encodeToString(oldIv, android.util.Base64.NO_WRAP))
                .put("ciphertext", android.util.Base64.encodeToString(
                        encrypted, android.util.Base64.NO_WRAP));
        try {
            java.nio.file.Files.write(file.toPath(), oldEnvelope.toString().getBytes(
                    java.nio.charset.StandardCharsets.UTF_8));
            EncryptedLicenseStore store = new EncryptedLicenseStore(app);
            assertEquals("LEGACY-KEY", store.read(demoUser).get(0).getLicenseKey());
            JSONObject migrated = new JSONObject(new String(java.nio.file.Files.readAllBytes(
                    file.toPath()), java.nio.charset.StandardCharsets.UTF_8));
            assertEquals(1, migrated.length());
            assertTrue(migrated.has("ciphertext"));
            assertEquals("LEGACY-KEY", store.read(demoUser).get(0).getLicenseKey());
            assertFalse(new java.io.File(file.getAbsolutePath() + ".tmp").exists());
        } finally {
            file.delete();
            new java.io.File(file.getAbsolutePath() + ".tmp").delete();
        }
    }

    @Test public void m10AuthenticatedEncryptionRejectsWrongAccount() throws Exception {
        JSONObject envelope = LicenseCrypto.encrypt(101, "{\"user_id\":101,\"licenses\":[]}");
        assertEquals("{\"user_id\":101,\"licenses\":[]}", LicenseCrypto.decrypt(101, envelope));
        try {
            LicenseCrypto.decrypt(102, envelope);
            fail("Wrong account must be rejected");
        } catch (java.security.GeneralSecurityException expected) {
            // Associated data binds ciphertext to the selected account.
        }
    }
}
