package com.simastore.data.local;

import static org.junit.Assert.*;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.simastore.data.model.LibraryItem;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Arrays;
import java.util.List;

/** Same game and same order can contain multiple unique backend-issued licenses. */
@RunWith(AndroidJUnit4.class)
public class LibraryIndexStoreTest {
    @Test public void repeatPurchasesHaveDistinctLocalSlots() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        int fixtureUser = 990816;
        LibraryIndexStore index = new LibraryIndexStore(context);
        try {
            index.replace(fixtureUser, Arrays.asList(
                    new LibraryItem(1001, "Grand Theft Auto VI", "PS5", "", "KEY-A", 5010, "date"),
                    new LibraryItem(1001, "Grand Theft Auto VI", "PS5", "", "KEY-B", 5010, "date"),
                    new LibraryItem(1001, "Grand Theft Auto VI", "Xbox Series X|S", "", "KEY-C", 5010, "date")));
            List<LibraryItem> results = index.search(fixtureUser, "Grand Theft");
            assertEquals(3, results.size());
            boolean[] seen = new boolean[3];
            for (LibraryItem item : results) {
                assertEquals(1001, item.getGameId());
                assertEquals(5010, item.getOrderId());
                assertEquals("", item.getLicenseKey()); // only metadata in SQLite
                assertTrue(item.getLicenseSlot() >= 0 && item.getLicenseSlot() < seen.length);
                assertFalse(seen[item.getLicenseSlot()]);
                seen[item.getLicenseSlot()] = true;
            }
            assertTrue(seen[0] && seen[1] && seen[2]);
        } finally {
            new PinDatabaseHelper(context).getWritableDatabase().delete(
                    PinDatabaseHelper.TABLE_LIBRARY_INDEX, "user_id = ?",
                    new String[]{String.valueOf(fixtureUser)});
        }
    }
}
