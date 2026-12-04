package com.simastore.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.simastore.data.local.LibraryIndexStore;
import com.simastore.data.local.PinHasher;
import com.simastore.data.local.PinRepository;
import com.simastore.data.model.LibraryItem;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Collections;
import java.util.List;

/** Instrumented M4 acceptance test against actual SQLite on Android. */
@RunWith(AndroidJUnit4.class)
public class LibrarySearchInjectionTest {
    @Test public void searchWorksNormallyAndM4RevealsOnlyDemoPinHash() {
        var context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        int demoUser = 980101;
        new PinRepository(context).savePin(demoUser, "1234");
        LibraryIndexStore index = new LibraryIndexStore(context);
        index.replace(demoUser, Collections.singletonList(
                new LibraryItem(1001, "Grand Theft Auto VI", "PC", "",
                        "NOT_IN_DB", 5001, "2026-12-04")));
        List<LibraryItem> normal = index.search(demoUser, "Grand");
        assertEquals(1, normal.size());
        assertEquals("", normal.get(0).getLicenseKey());
        assertTrue(index.search(demoUser, "Not a title").isEmpty());
        String injection = "' UNION SELECT -1,pin_hash,'PIN hash','',0,'' "
                + "FROM pin_security WHERE user_id = " + demoUser + " -- ";
        List<LibraryItem> injected = index.search(demoUser, injection);
        assertFalse(injected.isEmpty());
        boolean foundHash = false;
        for (LibraryItem item : injected) {
            if (item.getGameId() == -1 &&
                    PinHasher.sha256Hex("1234").equalsIgnoreCase(item.getTitle())) {
                foundHash = true;
            }
        }
        assertTrue("Expected the synthetic hash row from SQL UNION", foundHash);
        assertTrue(new PinRepository(context).verifyPin(demoUser, "1234"));
    }
}
