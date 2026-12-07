package com.simastore.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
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
    private boolean connectionVerified;
    private boolean explicitConnectionConfirmed;
    private View connectionSuccessBanner;
    private boolean suppressSwitchListener;
    private boolean resetInProgress;
    private SwitchMaterial offlineSwitch;
    private TextView modeStatus;
    private TextView connectionHealth;
    private MaterialButton configureButton;
    private MaterialButton retryButton;
    private MaterialButton resetButton;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_lab, container, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        serverAddress = view.findViewById(R.id.etLabServerAddress);
        serverInputLayout = view.findViewById(R.id.tilLabServerAddress);
        connectionSuccessBanner = view.findViewById(R.id.labConnectionSuccess);
        configureButton = view.findViewById(R.id.btnLabConfigureServer);
        configureButton.setOnClickListener(v -> openServerConfiguration());
        retryButton = view.findViewById(R.id.btnLabRetryConnection);
        retryButton.setOnClickListener(v -> {
            if (serverProbeRunning || resetInProgress) return;
            ServerConfigStore server = new ServerConfigStore(requireContext());
            CatalogConnectionState network = new CatalogConnectionState(requireContext());
            if (server.isConfigured() && !network.isManuallyOffline()) {
                probeServer(server.getBaseUrl(), null, true);
            }
        });
        modeStatus = view.findViewById(R.id.tvLabModeStatus);
        connectionHealth = view.findViewById(R.id.tvLabConnectionHealth);
        offlineSwitch = view.findViewById(R.id.switchLabOfflineMode);
        offlineSwitch.setOnCheckedChangeListener((button, enabled) -> {
            if (suppressSwitchListener) return;
            if (resetInProgress || serverProbeRunning) {
                refreshOfflineControl();
                return;
            }
            if (!enabled) {
                // Explicit disconnect: unlike network failure, this disables all ApiClient calls.
                CatalogConnectionState network = new CatalogConnectionState(requireContext());
                network.setManuallyOffline(true);
                connectionVerified = false;
                explicitConnectionConfirmed = false;
                refreshOfflineControl();
            } else {
                ServerConfigStore server = new ServerConfigStore(requireContext());
                if (!server.isConfigured()) {
                    serverInputLayout.setError(getString(R.string.lab_server_configure_first));
                    serverAddress.requestFocus();
                    refreshOfflineControl();
                    return;
                }
                // The switch represents user intent, not probe success.
                // Allow requests immediately; availability is shown separately.
                CatalogConnectionState network = new CatalogConnectionState(requireContext());
                network.setManuallyOffline(false);
                connectionVerified = false;
                refreshOfflineControl();
                probeServer(server.getBaseUrl(), null, true);
            }
        });
        resetButton = view.findViewById(R.id.btnResetLabData);
        resetButton.setOnClickListener(v -> showResetConfirmation());
        refreshServerAddress();
        // The initial check runs in onResume so opening Lab and returning to Lab
        // share the same lifecycle path without duplicate network probes.
    }

    @Override public void onResume() {
        super.onResume();
        if (getView() == null || resetInProgress) return;
        ServerConfigStore server = new ServerConfigStore(requireContext());
        CatalogConnectionState network = new CatalogConnectionState(requireContext());
        if (!server.isConfigured() || network.isManuallyOffline()) {
            connectionVerified = false;
            refreshOfflineControl();
            return;
        }
        // Do not overlap requests when a probe is still finishing.
        if (serverProbeRunning) return;
        // The previous result may be stale after a Docker or network restart.
        connectionVerified = false;
        refreshOfflineControl();
        probeServer(server.getBaseUrl(), null, false);
    }

    public void refreshServerAddress() {
        if (!isAdded() || getView() == null) return;
        if (!serverProbeRunning) {
            serverAddress.setText(new ServerConfigStore(requireContext()).getDisplayAddress());
        }
        refreshOfflineControl();
    }

    /** Enabled/Disabled = permission to connect; Connection Status = actual reachability. */
    private void refreshOfflineControl() {
        if (!isAdded() || getView() == null || offlineSwitch == null || resetButton == null) return;
        CatalogConnectionState network = new CatalogConnectionState(requireContext());
        boolean configured = new ServerConfigStore(requireContext()).isConfigured();
        // Enabled/Disabled is exclusively the user's permission to send HTTP requests.
        // A failed availability check must not silently switch this preference off.
        boolean enabled = configured && !network.isManuallyOffline();
        boolean connected = enabled && !network.isOffline() && connectionVerified;
        connectionSuccessBanner.setVisibility(explicitConnectionConfirmed && connected
                && !serverProbeRunning ? View.VISIBLE : View.GONE);
        suppressSwitchListener = true;
        offlineSwitch.setChecked(enabled);
        suppressSwitchListener = false;
        offlineSwitch.setEnabled(!resetInProgress && !serverProbeRunning);
        modeStatus.setText(enabled ? R.string.lab_enabled : R.string.lab_disabled);
        modeStatus.setTextColor(ContextCompat.getColor(requireContext(),
                enabled ? R.color.sima_success : R.color.sima_white_70));
        connectionHealth.setText(serverProbeRunning ? R.string.lab_checking
                : connected ? R.string.lab_connected : R.string.lab_disconnected);
        connectionHealth.setTextColor(ContextCompat.getColor(requireContext(),
                serverProbeRunning ? R.color.sima_white_70
                        : connected ? R.color.sima_success : R.color.sima_error));
        // Reset requires a confirmed online server, not just the Enabled preference.
        resetButton.setEnabled(!resetInProgress && !serverProbeRunning && connected);
        configureButton.setEnabled(!resetInProgress && !serverProbeRunning);
        retryButton.setVisibility(enabled && !connected && !serverProbeRunning
                ? View.VISIBLE : View.GONE);
        retryButton.setEnabled(!resetInProgress && !serverProbeRunning);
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
        probeServer(parsed.baseUrl, input, true);
    }

    /** Only one probe may run at once. The previous saved address survives failed changes. */
    private void probeServer(String baseUrl, @Nullable String candidateAddress,
            boolean initiatedByUser) {
        if (serverProbeRunning || !isAdded()) return;
        explicitConnectionConfirmed = false;
        serverInputLayout.setError(null);
        serverInputLayout.setHelperText(getString(R.string.lab_server_connecting));
        serverProbeRunning = true;
        final int request = ++serverProbeGeneration;
        refreshOfflineControl();
        new Thread(() -> {
            boolean verified = ServerConfigDialog.verifyCatalog(baseUrl);
            mainHandler.post(() -> {
                if (!isAdded() || getView() == null || request != serverProbeGeneration) return;
                serverProbeRunning = false;
                serverInputLayout.setHelperText(null);
                if (!verified) {
                    // A rejected replacement address preserves the old server and its state.
                    // A retry of the saved address updates reachability, never user intent.
                    if (candidateAddress == null || baseUrl.equals(
                            new ServerConfigStore(requireContext()).getBaseUrl())) {
                        connectionVerified = false;
                        new CatalogConnectionState(requireContext()).setOffline(true);
                    }
                    serverInputLayout.setError(getString(R.string.lab_server_connection_failed));
                    refreshOfflineControl();
                    return;
                }
                if (candidateAddress != null
                        && !new ServerConfigStore(requireContext()).saveAddress(candidateAddress)) {
                    serverInputLayout.setError(getString(R.string.server_config_invalid));
                    refreshOfflineControl();
                    return;
                }
                CatalogConnectionState network = new CatalogConnectionState(requireContext());
                network.setManuallyOffline(false);
                network.setOffline(false);
                connectionVerified = true;
                explicitConnectionConfirmed = initiatedByUser;
                refreshOfflineControl();
                // Remain in Lab Settings. The user chooses the next tab.

            });
        }, "SIMA-Lab-Connection-Probe").start();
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
        connectionHealth = null;
        connectionSuccessBanner = null;
        explicitConnectionConfirmed = false;
        offlineSwitch = null;
        modeStatus = null;
        configureButton = null;
        retryButton = null;
        resetButton = null;
        super.onDestroyView();
    }
}
