package com.simastore.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Pure JVM checks for URL identity, same-origin rule and cross-server cache isolation. */
public class GameCoverUrlTest {
    private static final String BASE = "http://192.168.56.10:8100";

    @Test public void allTwentyPathsUseTheExactServerImageField() {
        String[] names = {
                "gta-vi", "call-of-duty-modern-warfare-4",
                "resident-evil-requiem", "marvels-wolverine", "ea-sports-fc-27",
                "ghost-of-yotei", "battlefield-6", "hollow-knight-silksong",
                "death-stranding-2", "doom-the-dark-ages", "monster-hunter-wilds",
                "clair-obscur-expedition-33", "kingdom-come-deliverance-ii",
                "split-fiction", "silent-hill-f", "metal-gear-solid-delta",
                "elden-ring-nightreign", "borderlands-4", "pragmata",
                "assassins-creed-shadows"
        };
        java.util.Set<String> urls = new java.util.HashSet<>();
        for (String name : names) {
            String path = "/images/" + name + "-pixel.webp";
            String url = GameCoverUrl.resolve(BASE, path);
            assertEquals(BASE + path, url);
            urls.add(url);
        }
        assertEquals("Each game must have its own image key", 20, urls.size());
    }

    @Test public void silentHillNeverResolvesToResidentEvil() {
        String silentHill = GameCoverUrl.resolve(BASE, "/images/silent-hill-f-pixel.webp");
        String residentEvil = GameCoverUrl.resolve(BASE, "/images/resident-evil-requiem-pixel.webp");
        assertNotEquals(silentHill, residentEvil);
        assertNotEquals(GameCoverUrl.diskKey(silentHill), GameCoverUrl.diskKey(residentEvil));
    }

    @Test public void switchingBackendChangesThePersistentCacheKey() {
        String path = "/images/silent-hill-f-pixel.webp";
        String first = GameCoverUrl.resolve(BASE, path);
        String next = GameCoverUrl.resolve("http://192.168.56.11:8100", path);
        assertNotEquals(GameCoverUrl.diskKey(first), GameCoverUrl.diskKey(next));
    }

    @Test public void rejectExternalAndAmbiguousPaths() {
        assertNull(GameCoverUrl.resolve(BASE, "https://evil.example/x.webp"));
        assertNull(GameCoverUrl.resolve(BASE, "//evil.example/x.webp"));
        assertNull(GameCoverUrl.resolve(BASE, "/images/../../escape.webp"));
        assertNull(GameCoverUrl.resolve(BASE, "/images/%2e%2e/x.webp"));
        assertNull(GameCoverUrl.resolve(BASE, "/images/game.webp?redirect=evil.example"));
        assertNull(GameCoverUrl.resolve(BASE, "/images/game.svg"));
        assertNull(GameCoverUrl.resolve(BASE, null));
        assertNull(GameCoverUrl.resolve("http://evil.example:8100/anypath", "/images/game.webp"));
    }

    @Test public void httpsIsSupportedOnTheConfiguredOrigin() {
        assertEquals("https://sima.example:8100/images/silent-hill-f-pixel.webp",
                GameCoverUrl.resolve("https://sima.example:8100",
                        "/images/silent-hill-f-pixel.webp"));
    }
}
