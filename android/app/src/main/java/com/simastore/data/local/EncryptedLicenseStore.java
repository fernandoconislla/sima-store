package com.simastore.data.local;

import android.content.Context;
import com.simastore.data.model.LibraryItem;
import com.simastore.security.LicenseCrypto;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** A separate encrypted JSON snapshot per account, in application-private storage. */
public final class EncryptedLicenseStore {
    private final Context context;
    public EncryptedLicenseStore(Context context) { this.context = context.getApplicationContext(); }

    private File fileFor(int userId) {
        if (userId <= 0) throw new IllegalArgumentException("Invalid user");
        return new File(context.getFilesDir(), "licenses_" + userId + ".json");
    }

    public synchronized void save(int userId, List<LibraryItem> licenses) throws Exception {
        JSONArray records = new JSONArray();
        for (LibraryItem item : licenses) {
            records.put(new JSONObject()
                    .put("game_id", item.getGameId()).put("title", item.getTitle())
                    .put("platform", item.getPlatform()).put("image", item.getImage())
                    .put("order_id", item.getOrderId()).put("purchased_at", item.getPurchasedAt())
                    .put("license_key", item.getLicenseKey()));
        }
        // Encrypt the account identifier AND every license field in a single payload.
        JSONObject payload = new JSONObject().put("user_id", userId)
                .put("licenses", records);
        JSONObject envelope = LicenseCrypto.encrypt(userId, payload.toString());
        File dest = fileFor(userId);
        File tmp = new File(dest.getParentFile(), dest.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(envelope.toString().getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        if (!tmp.renameTo(dest)) {
            tmp.delete();
            throw new IOException("Could not persist encrypted licenses");
        }
    }

    public synchronized List<LibraryItem> read(int userId) throws Exception {
        File file = fileFor(userId);
        if (!file.isFile()) throw new IOException("No cached license file");
        byte[] bytes;
        try (FileInputStream in = new FileInputStream(file)) {
            bytes = new byte[(int)file.length()];
            int offset = 0;
            while (offset < bytes.length) {
                int got = in.read(bytes, offset, bytes.length - offset);
                if (got < 0) throw new IOException("Incomplete license file");
                offset += got;
            }
        }
        JSONObject envelope = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
        boolean legacyFormat = envelope.has("version") || envelope.has("algorithm")
                || envelope.has("iv") || envelope.has("user_id");
        String plaintext = LicenseCrypto.decrypt(userId, envelope);
        JSONArray records;
        if (plaintext.trim().startsWith("[")) {
            // Pre-migration encrypted snapshots used a bare array.
            records = new JSONArray(plaintext);
        } else {
            JSONObject payload = new JSONObject(plaintext);
            if (payload.getInt("user_id") != userId) {
                throw new java.security.GeneralSecurityException("Wrong license owner");
            }
            records = payload.getJSONArray("licenses");
        }
        List<LibraryItem> items = new ArrayList<>();
        for (int i=0; i<records.length(); i++) {
            JSONObject item = records.getJSONObject(i);
            items.add(new LibraryItem(item.getInt("game_id"), item.getString("title"),
                    item.optString("platform", ""), item.optString("image", ""),
                    item.getString("license_key"), item.getInt("order_id"),
                    item.optString("purchased_at", ""), i));
        }
        // Once successfully decrypted and parsed, rewrite older snapshots as
        // the ciphertext-only format. The temporary file also contains ONLY
        // encrypted data. A failed migration must not invalidate readable keys.
        if (legacyFormat) {
            try {
                save(userId, items);
            } catch (Exception migrationError) {
                android.util.Log.w("SIMA_STORAGE", "Legacy vault migration deferred",
                        migrationError);
            }
        }
        return items;
    }

    /** Resolve one specific issued key; gameId alone is no longer unique. */
    public synchronized LibraryItem findAt(int userId, int licenseSlot,
            int gameId, int orderId) throws Exception {
        List<LibraryItem> records = read(userId);
        if (licenseSlot < 0 || licenseSlot >= records.size()) return null;
        LibraryItem record = records.get(licenseSlot);
        return record.getGameId() == gameId && record.getOrderId() == orderId
                ? record : null;
    }

    /** Legacy helper for old callers; not suitable for selecting repeat purchases. */
    public synchronized LibraryItem find(int userId, int gameId) throws Exception {
        for (LibraryItem item : read(userId)) {
            if (item.getGameId() == gameId) return item;
        }
        return null;
    }
}
