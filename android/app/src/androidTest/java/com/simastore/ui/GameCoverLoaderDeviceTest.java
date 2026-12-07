package com.simastore.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.widget.ImageView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.simastore.data.local.CatalogConnectionState;
import com.simastore.data.local.ServerConfigStore;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/** Device/emulator-only regression tests: Android Bitmap/WebP and persistent app-private files. */
@RunWith(AndroidJUnit4.class)
public class GameCoverLoaderDeviceTest {
    private ImageView newCover(Context app, String path) {
        ImageView[] result = new ImageView[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            result[0] = new ImageView(app);
            GameCoverLoader.load(result[0], path);
        });
        return result[0];
    }

    private boolean isDecoded(ImageView view) {
        AtomicBoolean result = new AtomicBoolean();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                result.set(view.getDrawable() instanceof BitmapDrawable));
        return result.get();
    }

    private void awaitBitmap(ImageView view) throws Exception {
        long until = System.currentTimeMillis() + 10000;
        while (System.currentTimeMillis() < until && !isDecoded(view)) Thread.sleep(60);
        assertTrue("Expected cached or downloaded WebP Bitmap", isDecoded(view));
    }

    private byte[] tinyWebP() {
        Bitmap bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.GREEN);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(bitmap.compress(Bitmap.CompressFormat.WEBP, 90, out));
        bitmap.recycle();
        return out.toByteArray();
    }

    @Test public void onlineDownloadSurvivesOfflineMemoryEvictionAndIsolatesNewOrigin()
            throws Exception {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ServerConfigStore config = new ServerConfigStore(app);
        CatalogConnectionState state = new CatalogConnectionState(app);
        String original = config.getBaseUrl();
        boolean manual = state.isManuallyOffline();
        boolean offline = state.isOffline();
        try (ServerSocket server = new ServerSocket(0)) {
            String path = "/images/instrumented-" + System.nanoTime() + ".webp";
            byte[] webp = tinyWebP();
            AtomicBoolean received = new AtomicBoolean();
            Thread handler = new Thread(() -> {
                try (Socket socket = server.accept()) {
                    socket.setSoTimeout(5000);
                    InputStream in = socket.getInputStream();
                    int match = 0;
                    while (match < 4) {
                        int c = in.read();
                        if (c == -1) return;
                        match = (c == '\r' && match == 0) || (c == '\n' && match == 1)
                                || (c == '\r' && match == 2) || (c == '\n' && match == 3)
                                ? match + 1 : 0;
                    }
                    received.set(true);
                    OutputStream out = socket.getOutputStream();
                    out.write(("HTTP/1.1 200 OK\r\nContent-Type: image/webp\r\n"
                            + "Content-Length: " + webp.length + "\r\nConnection: close\r\n\r\n")
                            .getBytes(StandardCharsets.US_ASCII));
                    out.write(webp);
                    out.flush();
                } catch (Exception ignored) {}
            }, "SIMA-WebP-Stub");
            handler.start();

            assertTrue(config.saveAddress("127.0.0.1:" + server.getLocalPort()));
            state.setManuallyOffline(false);
            state.setOffline(false);
            ImageView first = newCover(app, path);
            awaitBitmap(first);
            assertTrue("Expected a request to the configured server", received.get());
            handler.join(1000);

            // Emulate cold start: drop memory, keep disk, turn off all HTTP.
            GameCoverLoader.evictMemory();
            state.setManuallyOffline(true);
            ImageView offlineCover = newCover(app, path);
            awaitBitmap(offlineCover);

            // Same relative path on another server must NOT reuse previous disk data.
            assertTrue(config.saveAddress("127.0.0.1:" + (server.getLocalPort() == 65535
                    ? 65534 : server.getLocalPort() + 1)));
            GameCoverLoader.evictMemory();
            ImageView foreignOrigin = newCover(app, path);
            Thread.sleep(400);
            assertFalse("Cover from old server reused after changing Lab IP",
                    isDecoded(foreignOrigin));

            ImageView missingOffline = newCover(app, "/images/no-cache-" + System.nanoTime()
                    + ".webp");
            Thread.sleep(400);
            assertFalse("Offline cache miss must show placeholder", isDecoded(missingOffline));
        } finally {
            GameCoverLoader.evictMemory();
            if (original == null || original.isEmpty()) config.clear();
            else config.saveAddress(original);
            state.setManuallyOffline(manual);
            state.setOffline(offline && !manual);
        }
    }
}
