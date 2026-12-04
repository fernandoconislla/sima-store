package com.simastore.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import com.simastore.R;
import org.junit.Test;

/** Guard against returning to old five-cover IDs or generic art. */
public class CoverDrawableResolverTest {
    @Test public void allTwentySeededIdsHaveDedicatedBundledCovers() {
        for (int id = 1001; id <= 1020; id++) {
            assertNotEquals("Missing local cover for game " + id,
                    R.drawable.ic_sima_controller,
                    CoverDrawableResolver.resolve(id, "/images/anything.webp"));
        }
    }

    @Test public void gameIdWinsOverObsoleteImagePaths() {
        assertEquals(R.drawable.cover_game_1001,
                CoverDrawableResolver.resolve(1001, "/images/neon-protocol.svg"));
        assertEquals(R.drawable.cover_game_1020,
                CoverDrawableResolver.resolve(1020, "/images/pragmata-pixel.webp"));
    }

    @Test public void unknownProductsHaveSafeFallback() {
        assertEquals(R.drawable.ic_sima_controller,
                CoverDrawableResolver.resolve(-1, ""));
    }
}
