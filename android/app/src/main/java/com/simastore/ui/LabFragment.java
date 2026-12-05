package com.simastore.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.switchmaterial.SwitchMaterial;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.simastore.R;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.CatalogConnectionState;
import com.simastore.data.local.LabResetLocalStore;
import com.simastore.data.local.ServerConfigStore;

public class LabFragment extends Fragment {
    private TextInputEditText serverAddress;
    private TextInputLayout serverInputLayout;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private int serverProbeGeneration;
    private boolean serverProbeRunning;
    private boolean resetInProgress;
    private SwitchMaterial offlineSwitch;
    private TextView modeStatus;
    private MaterialButton configureButton;
    private MaterialButton resetButton;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_lab, container, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        serverAddress = view.findViewById(R.id.etLabServerAddress);
        serverInputLayout = view.findViewById(R.id.tilLabServerAddress);
        configureButton = view.findViewById(R.id.btnLabConfigureServer);
        configureButton.setOnClickListener(v -> openServerConfiguration());
        modeStatus = view.findViewById(R.id.tvLabModeStatus);
        offlineSwitch = view.findViewById(R.id.switchLabOfflineMode);
        offlineSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (resetInProgress) {
                refreshOfflineControl();
                return;
            }
            CatalogConnectionState network = new CatalogConnectionState(requireContext());
            if (network.isManuallyOffline() == !checked) return;
            network.setManuallyOffline(!checked);
            if (checked) network.setOffline(false);
            refreshOfflineControl();
        });
        resetButton = view.findViewById(R.id.btnResetLabData);
        resetButton.setOnClickListener(v -> showResetConfirmation());
        refreshServerAddress();
    }

    public void refreshServerAddress() {
        if (!isAdded() || getView() == null) return;
        String address = new ServerConfigStore(requireContext()).getDisplayAddress();
        if (!serverProbeRunning) serverAddress.setText(address);
        refreshOfflineControl();
    }

    private void refreshOfflineControl() {
        if (!isAdded() || offlineSwitch == null || resetButton == null) return;
        boolean offline = new CatalogConnectionState(requireContext()).isManuallyOffline();
        // Enabled means the user allows the app to connect to its configured server.
        if (offlineSwitch.isChecked() == offline) offlineSwitch.setChecked(!offline);
        offlineSwitch.setEnabled(!resetInProgress);
        modeStatus.setText(offline ? R.string.lab_disconnected : R.string.lab_connected);
        modeStatus.setTextColor(androidx.core.content.ContextCompat.getColor(
                requireContext(), offline ? R.color.sima_error : R.color.sima_success));
        resetButton.setEnabled(!offline && !resetInProgress);
        // Server settings must stay accessible while manually disconnected.
        // Saving a candidate explicitly tests that address; regular API calls remain offline.
        configureButton.setEnabled(!resetInProgress && !serverProbeRunning);
        serverAddress.setEnabled(!resetInProgress && !serverProbeRunning);
    }

    public void openServerConfiguration() {
        if (!isAdded() || getView() == null || serverProbeRunning || resetInProgress) return;
        String input = serverAddress.getText() == null ? ""
                : serverAddress.getText().toString().trim();
        ServerConfigStore.ParsedServer parsed = ServerConfigStore.parseAndNormalize(input);
        if (parsed == null) {
            serverInputLayout.setError(getString(R.string.server_config_invalid));
            return;
        }

        serverInputLayout.setError(null);
        serverInputLayout.setHelperText(getString(R.string.lab_server_connecting));
        serverProbeRunning = true;
        final int request = ++serverProbeGeneration;
        refreshOfflineControl();
        new Thread(() -> {
            boolean verified = ServerConfigDialog.verifyCatalog(parsed.baseUrl);
            mainHandler.post(() -> {
                if (!isAdded() || getView() == null || request != serverProbeGeneration) return;
                serverProbeRunning = false;
                serverInputLayout.setHelperText(null);
                refreshOfflineControl();
                if (!verified) {
                    serverInputLayout.setError(getString(R.string.lab_server_connection_failed));
                    return;
                }
                if (!new ServerConfigStore(requireContext()).saveAddress(input)) {
                    serverInputLayout.setError(getString(R.string.server_config_invalid));
                    return;
                }
                // An explicit successful Connect leaves the app online.
                CatalogConnectionState connection = new CatalogConnectionState(requireContext());
                connection.setManuallyOffline(false);
                connection.setOffline(false);
                refreshOfflineControl();
                Toast.makeText(requireContext(), R.string.lab_server_connected_toast,
                        Toast.LENGTH_SHORT).show();
                ((MainActivity) requireActivity()).showStoreAfterServerConnected();
            });
        }, "SIMA-Inline-Server-Probe").start();
    }

    private void showResetConfirmation() {
        if (resetInProgress || !isAdded()) return;
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.lab_reset_confirm_title)
                .setMessage(R.string.lab_reset_confirm_message)
                .setNegativeButton(R.string.server_config_cancel, (d, which) -> {})
                .setPositiveButton(R.string.lab_reset_confirm_action, null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(
                    androidx.core.content.ContextCompat.getColor(requireContext(), R.color.sima_error));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                if (resetInProgress) return;
                resetInProgress = true;
                dialog.setCancelable(false);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
                new ApiClient(requireContext()).resetLab(new ApiCallback<Boolean>() {
                    @Override public void onSuccess(Boolean success) {
                        if (!isAdded()) return;
                        if (!Boolean.TRUE.equals(success)) {
                            resetInProgress = false;
                            dialog.dismiss();
                            new MaterialAlertDialogBuilder(requireContext())
                                    .setTitle(R.string.lab_reset_backend_failed)
                                    .setPositiveButton(android.R.string.ok, null).show();
                            return;
                        }
                        LabResetLocalStore.clear(requireContext(), error -> {
                            if (!isAdded()) return;
                            resetInProgress = false;
                            dialog.dismiss();
                            if (error != null) {
                                new MaterialAlertDialogBuilder(requireContext())
                                        .setTitle(R.string.lab_reset_local_failed_title)
                                        .setMessage(getString(R.string.lab_reset_local_failed, error.getMessage()))
                                        .setPositiveButton(android.R.string.ok, null).show();
                            } else {
                                Toast.makeText(requireContext(), R.string.lab_reset_success,
                                        Toast.LENGTH_LONG).show();
                                ((MainActivity) requireActivity()).showStoreAfterLabReset();
                            }
                        });
                    }
                    @Override public void onError(ApiException error) {
                        if (!isAdded()) return;
                        resetInProgress = false;
                        dialog.dismiss();
                        new MaterialAlertDialogBuilder(requireContext())
                                .setTitle(R.string.lab_reset_backend_failed)
                                .setMessage(error.getMessage())
                                .setPositiveButton(android.R.string.ok, null).show();
                    }
                });
            });
        });
        dialog.show();
    }

    @Override public void onDestroyView() {
        ++serverProbeGeneration;
        serverProbeRunning = false;
        serverAddress = null;
        serverInputLayout = null;
        offlineSwitch = null;
        modeStatus = null;
        configureButton = null;
        resetButton = null;
        super.onDestroyView();
    }
}
