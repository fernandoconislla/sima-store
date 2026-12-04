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
