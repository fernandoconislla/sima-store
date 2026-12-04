package com.simastore.security;

import static org.junit.Assert.*;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.simastore.data.api.JsonParsers;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.User;

import org.junit.Test;
import org.junit.runner.RunWith;

/** Actual Android JSON parsing and local profile persistence for the fictional M6 data. */
@RunWith(AndroidJUnit4.class)
public class M6ProfileIntegrationTest {
    private static final String RESPONSE = "{"
            + "\"id\":101,\"name\":\"Alice Johnson\",\"email\":\"alice@sima-store.test\","
            + "\"phone\":\"+1-202-555-0142\","
            + "\"billing_address\":\"100 Demo Street, Seattle\","
            + "\"date_of_birth\":\"1995-06-15\","
            + "\"last_login_ip\":\"192.0.2.10\"}";

    @Test public void parsesSevenFieldsFromMeResponse() throws Exception {
        User u = JsonParsers.parseUser(RESPONSE);
        assertEquals(101, u.getId());
        assertEquals("Alice Johnson", u.getName());
        assertEquals("alice@sima-store.test", u.getEmail());
        assertEquals("+1-202-555-0142", u.getPhone());
        assertEquals("100 Demo Street, Seattle", u.getBillingAddress());
        assertEquals("1995-06-15", u.getDateOfBirth());
        assertEquals("192.0.2.10", u.getLastLoginIp());
    }

    @Test public void existingSessionPersistenceRemainsBackwardCompatible() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SessionStore store = new SessionStore(context);
        store.clear();
        try {
            User source = JsonParsers.parseUser(RESPONSE);
            store.saveSession("M6-TEST-JWT", source);
            User cached = new SessionStore(context).getUser();
            assertNotNull(cached);
            assertEquals(source.getId(), cached.getId());
            assertEquals(source.getName(), cached.getName());
            assertEquals(source.getEmail(), cached.getEmail());
            // New PII stays in the live User object; do not create additional
            // unencrypted PII-at-rest fields in the pre-existing M9 preferences.
            assertEquals("", cached.getPhone());
            assertEquals("", cached.getBillingAddress());
            assertEquals("", cached.getDateOfBirth());
            assertEquals("", cached.getLastLoginIp());
            assertEquals("M6-TEST-JWT", store.getToken());
        } finally {
            store.clear();
        }
    }

    @Test public void oldThreeFieldJsonRemainsSupported() throws Exception {
        User u = JsonParsers.parseUser("{\"id\":101,\"name\":\"Alice\",\"email\":\"alice@sima-store.test\"}");
        assertEquals("Alice", u.getName());
        assertEquals("", u.getPhone());
        assertEquals("", u.getLastLoginIp());
    }
}
