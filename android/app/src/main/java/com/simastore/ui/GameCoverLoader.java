package com.simastore.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import androidx.annotation.Nullable;

import com.simastore.R;
import com.simastore.data.local.CatalogConnectionState;
import com.simastore.data.local.ServerConfigStore;
import com.simastore.data.model.Game;
import com.simastore.data.model.LibraryItem;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Central game-cover loader. The FastAPI "image" field is the only source.
 * Never use game ID as an image key and never fall back to another game's cover.
 *
 * Files are stored under app-private filesDir (not the evictable cacheDir) and
 * keyed by origin + path. Manual offline mode does not start any HTTP request.
 * HTTP redirects are rejected to prevent fetching from third-party hosts.
 */
public final class GameCoverLoader {
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final String CACHE_FOLDER = "game_cover_cache_v1";
    private static final ExecutorService IO = Executors.newFixedThreadPool(4);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> MEMORY =
            new LruCache<String, Bitmap>(16 * 1024 * 1024) {
                @Override protected int sizeOf(String key, Bitmap bitmap) {
                    return bitmap.getByteCount();
                }
            };
    private static final ConcurrentHashMap<String, CompletableFuture<Bitmap>> PENDING =
            new ConcurrentHashMap<>();

    private GameCoverLoader() {}

    /**
     * Only same-origin /images/*.webp paths are accepted. Absolute URLs,
     * query strings, fragment identifiers, dot segments and encoded redirects
     * are intentionally rejected rather than trusted as an arbitrary URL.
     */
    @Nullable public static String resolveUrl(String baseUrl, String imagePath) {
        if (baseUrl == null || imagePath == null
                || !imagePath.matches("/images/[A-Za-z0-9][A-Za-z0-9._/-]*\\.webp")
                || imagePath.contains("//")) return null;
        for (String part : imagePath.split("/")) {
            if (".".equals(part) || "..".equals(part)) return null;
        }
        try {
            URI base = new URI(baseUrl);
            if (!("http".equals(base.getScheme()) || "https".equals(base.getScheme()))
                    || base.getHost() == null || base.getPort() < 1
                    || base.getRawUserInfo() != null || base.getRawQuery() != null
                    || base.getRawFragment() != null
                    || (base.getRawPath() != null && !base.getRawPath().isEmpty()
                    && !"/".equals(base.getRawPath()))) return null;
            return baseUrl.replaceAll("/+$", "") + imagePath;
        } catch (Exception ignored) {
            return null;
        }
    }

    static String diskKey(String url) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(url.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder(64);
            for (byte b : digest) out.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
            return out.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /** Must be called on the main thread, as with other ImageView operations. */
    public static void load(ImageView target, String imagePath) {
        Context app = target.getContext().getApplicationContext();
        String base = new ServerConfigStore(app).getBaseUrl();
        String url = resolveUrl(base, imagePath);
        target.setTag(R.id.tag_game_cover_request, url == null ? "" : url);
        target.setImageResource(R.drawable.bg_cover_placeholder);
        if (url == null) return;

        Bitmap bitmap = MEMORY.get(url);
        if (bitmap != null) {
            target.setImageBitmap(bitmap);
            return;
        }
        // Offline misses can still be recovered from disk, never from HTTP.
        boolean cacheOnly = new CatalogConnectionState(app).isOffline();
        obtain(app, url, cacheOnly).whenComplete((result, failure) ->
                MAIN.post(() -> {
                    if (url.equals(target.getTag(R.id.tag_game_cover_request))
                            && failure == null && result != null) {
                        target.setImageBitmap(result);
                    }
                }));
    }

    /** Clear a recycled view so a late callback cannot display a previous item. */
    public static void clear(ImageView target) {
        target.setTag(R.id.tag_game_cover_request, "");
        target.setImageResource(R.drawable.bg_cover_placeholder);
    }

    /** Warm all returned game covers, not merely those visible in RecyclerView. */
    public static void prefetchGames(Context context, List<Game> games) {
        if (games == null) return;
        for (Game game : games) {
            if (game != null && game.getId() > 0) prefetch(context, game.getImage());
        }
    }

    public static void prefetchLibrary(Context context, List<LibraryItem> games) {
        if (games == null) return;
        for (LibraryItem game : games) {
            if (game != null && game.getGameId() > 0) prefetch(context, game.getImage());
        }
    }

    private static void prefetch(Context context, String imagePath) {
        Context app = context.getApplicationContext();
        CatalogConnectionState state = new CatalogConnectionState(app);
        if (state.isOffline()) return;
        String url = resolveUrl(new ServerConfigStore(app).getBaseUrl(), imagePath);
        if (url != null && MEMORY.get(url) == null) obtain(app, url, false);
    }

    private static CompletableFuture<Bitmap> obtain(Context app, String url, boolean cacheOnly) {
        Bitmap memory = MEMORY.get(url);
        if (memory != null) return CompletableFuture.completedFuture(memory);
        String pendingKey = url + (cacheOnly ? "#disk" : "#network");
        return PENDING.computeIfAbsent(pendingKey, key -> {
            CompletableFuture<Bitmap> future = new CompletableFuture<>();
            IO.execute(() -> {
                Bitmap result = null;
                try {
                    File file = new File(new File(app.getFilesDir(), CACHE_FOLDER),
                            diskKey(url) + ".webp");
                    result = readCached(file);
                    if (result == null && !cacheOnly
                            && !new CatalogConnectionState(app).isOffline()
                            && url.startsWith(new ServerConfigStore(app).getBaseUrl() + "/images/")) {
                        result = download(app, url, file);
                    }
                    if (result != null) MEMORY.put(url, result);
                } catch (Exception ignored) {
                    // Missing or malformed images display only the neutral placeholder.
                } finally {
                    future.complete(result);
                    MAIN.post(() -> PENDING.remove(key, future));
                }
            });
            return future;
        });
    }

    private static Bitmap readCached(File file) {
        if (!file.isFile() || file.length() <= 0 || file.length() > MAX_BYTES) return null;
        try (InputStream input = new FileInputStream(file)) {
            byte[] data = readLimited(input);
            return decode(data);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Bitmap download(Context app, String url, File file) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(4000);
            connection.setReadTimeout(5000);
            connection.setUseCaches(false);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            String type = connection.getContentType();
            if (type == null || !type.toLowerCase(java.util.Locale.ROOT)
                    .startsWith("image/webp")) return null;
            if (connection.getContentLength() > MAX_BYTES) return null;
            byte[] data;
            try (InputStream input = connection.getInputStream()) {
                data = readLimited(input);
            }
            Bitmap bitmap = decode(data);
            if (bitmap == null) return null;
            File folder = file.getParentFile();
            if (folder == null || (!folder.isDirectory() && !folder.mkdirs())) return bitmap;
            File temporary = new File(folder, file.getName() + "." + Thread.currentThread().getId() + ".tmp");
            try (FileOutputStream output = new FileOutputStream(temporary)) {
                output.write(data);
                output.getFD().sync();
            }
            if (!temporary.renameTo(file)) temporary.delete();
            return bitmap;
        } catch (Exception ignored) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static byte[] readLimited(InputStream input) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int length;
        while ((length = input.read(buffer)) != -1) {
            if (out.size() + length > MAX_BYTES) throw new java.io.IOException("Cover too large");
            out.write(buffer, 0, length);
        }
        return out.toByteArray();
    }

    @Nullable private static Bitmap decode(byte[] data) {
        if (data.length == 0) return null;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0
                || (long) bounds.outWidth * bounds.outHeight > 8_000_000L) return null;
        return BitmapFactory.decodeByteArray(data, 0, data.length);
    }
}
