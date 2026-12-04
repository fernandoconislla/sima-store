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
    @Test public void purchasedGamesAppearNewestFirst() {
        var context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        int demoUser = 980102;
        LibraryIndexStore index = new LibraryIndexStore(context);
        index.replace(demoUser, java.util.Arrays.asList(
                new LibraryItem(1002, "Older game", "PC", "", "", 5001, "2026-11-28T13:00:00Z"),
                new LibraryItem(1003, "Newest game", "PC", "", "", 5003, "2026-12-04T13:00:00Z"),
                new LibraryItem(1004, "Middle game", "PC", "", "", 5002, "2026-12-02T13:00:00Z")));
        List<LibraryItem> result = index.search(demoUser, "");
        assertEquals(3, result.size());
        assertEquals("Newest game", result.get(0).getTitle());
        assertEquals("Middle game", result.get(1).getTitle());
        assertEquals("Older game", result.get(2).getTitle());
    }
}
