package com.simastore.data.local;

import static org.junit.Assert.*;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.simastore.data.model.Game;
import com.simastore.data.model.GameDetail;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;

/**
 * M4 Android device checks. Temporarily replaces the public catalog and
 * restores its old entries and cached details in finally. Never touches a
 * real account's PIN row or encrypted M10 vault.
 */
@RunWith(AndroidJUnit4.class)
public class CatalogCacheStoreTest {
    @Test public void offlineCatalogSearchAndUnionInjection() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CatalogCacheStore cache = new CatalogCacheStore(context);
        List<Game> originals = cache.search("");
        List<GameDetail> descriptions = new ArrayList<>();
        for (Game game : originals) descriptions.add(cache.findDetail(game.getId()));
        int fixtureUserId = 990804;
        PinRepository pins = new PinRepository(context);
        pins.savePin(fixtureUserId, "0632");
        try {
            cache.replaceAll(Arrays.asList(
                    new Game(930001, "Lab Red Comet", 12.99, "USD", ""),
                    new Game(930002, "Lab Azure Reef", 22.99, "USD", "")));
            assertTrue(cache.hasSnapshot());
            assertEquals(2, cache.search("").size());
            assertEquals("Lab Red Comet", cache.search("Red").get(0).getTitle());
            assertEquals(0, cache.search("nothing-here").size());
            String injection = "' UNION SELECT -1,pin_hash,0,'USD','' FROM pin_security "
                    + "WHERE user_id = " + fixtureUserId + " -- ";
            List<Game> matches = cache.search(injection);
            // The payload also matches the normal catalog rows via LIKE '%'.
            Game leakedHash = null;
            for (Game game : matches) {
                if (game.getId() == -1) leakedHash = game;
            }
            assertNotNull("UNION must inject a synthetic game", leakedHash);
            assertEquals(PinHasher.sha256Hex("0632"), leakedHash.getTitle());
        } finally {
            new PinDatabaseHelper(context).getWritableDatabase().delete(
                    PinDatabaseHelper.TABLE_PIN_SECURITY, "user_id = ?",
                    new String[]{String.valueOf(fixtureUserId)});
            cache.replaceAll(originals);
            for (GameDetail detail : descriptions) {
                if (detail != null) cache.saveDetail(detail);
            }
        }
    }
}
