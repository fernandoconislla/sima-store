package com.simastore.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.simastore.R;
import com.simastore.data.local.ServerConfigStore;

public final class ServerConfigDialog {
    public interface OnSavedListener {
        void onServerSaved();
    }

    private ServerConfigDialog() {
    }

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
                .setPositiveButton(R.string.server_config_save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String input = et.getText() != null ? et.getText().toString().trim() : "";
            if (!store.saveAddress(input)) {
                til.setError(context.getString(R.string.server_config_invalid));
                return;
            }
            til.setError(null);
            Toast.makeText(
                    context,
                    context.getString(R.string.server_config_saved, store.getDisplayAddress()),
                    Toast.LENGTH_SHORT
            ).show();
            dialog.dismiss();
            if (listener != null) {
                listener.onServerSaved();
            }
        }));

        dialog.show();
    }
}
