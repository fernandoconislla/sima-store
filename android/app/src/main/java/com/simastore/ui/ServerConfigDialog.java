package com.simastore.ui;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.simastore.R;
import com.simastore.data.local.ServerConfigStore;

import org.json.JSONArray;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Validate the candidate server before replacing the working configuration.
 * Never claim a new IP is connected until /api/games returns a valid JSON catalog.
 * Preserve the previous address on failed checks (including offline lab use).
 */
public final class ServerConfigDialog {
    public interface OnSavedListener {
        void onServerSaved();
    }

    private ServerConfigDialog() {}

    public static void show(Context context, OnSavedListener listener) {
        ServerConfigStore store = new ServerConfigStore(context);
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_server_config, null);
        TextInputLayout til = view.findViewById(R.id.tilServerAddress);
        TextInputEditText et = view.findViewById(R.id.etServerAddress);

        String existing = store.getDisplayAddress();
        if (!existing.isEmpty()) {
            et.setText(existing);
            et.setSelection(existing.length());
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.server_config_title)
                .setView(view)
                .setNegativeButton(R.string.server_config_cancel, null)
                .setPositiveButton(R.string.lab_server_save_connect, null)
                .create();

        Handler main = new Handler(Looper.getMainLooper());
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String input = et.getText() == null ? "" : et.getText().toString().trim();
            ServerConfigStore.ParsedServer parsed = ServerConfigStore.parseAndNormalize(input);
            if (parsed == null) {
                til.setError(context.getString(R.string.server_config_invalid));
                return;
            }
            til.setError(null);
            til.setHelperText(context.getString(R.string.lab_server_connecting));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            et.setEnabled(false);

            new Thread(() -> {
                boolean verified = verifyCatalog(parsed.baseUrl);
                main.post(() -> {
                    if (!dialog.isShowing()) return;
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    et.setEnabled(true);
                    til.setHelperText(null);
                    if (!verified) {
                        til.setError(context.getString(R.string.lab_server_connection_failed));
                        return;
                    }
                    if (!store.saveAddress(input)) {
                        til.setError(context.getString(R.string.server_config_invalid));
                        return;
                    }
                    Toast.makeText(context,
                            context.getString(R.string.server_config_saved, store.getDisplayAddress()),
                            Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                    if (listener != null) listener.onServerSaved();
                });
            }, "SIMA-Server-Probe").start();
        }));
        dialog.show();
    }

    // Package-visible for emulator acceptance tests without public API changes.
    static boolean verifyCatalog(String baseUrl) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(baseUrl + "/api/games").openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(6000);
            connection.setReadTimeout(8000);
            if (connection.getResponseCode() != 200) return false;
            String type = connection.getContentType();
            if (type == null || !type.toLowerCase(java.util.Locale.ROOT).contains("application/json")) {
                return false;
            }
            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
            }
            return new JSONArray(body.toString()).length() >= 0;
        } catch (Exception ignored) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
