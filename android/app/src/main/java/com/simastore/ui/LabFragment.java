package com.simastore.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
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
import com.simastore.data.local.LabResetLocalStore;
import com.simastore.data.local.ServerConfigStore;
import com.simastore.data.model.Game;
import java.util.List;

public class LabFragment extends Fragment {
    private TextView serverAddress;
    private TextView connectionStatus;
    private boolean resetInProgress;
    private int connectionRequest;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
            @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_lab, container, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        serverAddress = view.findViewById(R.id.tvLabServerAddress);
        connectionStatus = view.findViewById(R.id.tvLabConnectionStatus);
        view.<MaterialButton>findViewById(R.id.btnLabConfigureServer)
                .setOnClickListener(v -> openServerConfiguration());
        view.<MaterialButton>findViewById(R.id.btnResetLabData)
                .setOnClickListener(v -> showResetConfirmation());
        refreshServerAddress();
    }

    public void refreshServerAddress() {
        if (!isAdded() || getView() == null) return;
        String address = new ServerConfigStore(requireContext()).getDisplayAddress();
        serverAddress.setText(address.isEmpty() ? getString(R.string.lab_server_address_missing)
                : getString(R.string.lab_server_address_format, address));
    }

    public void openServerConfiguration() {
        if (!isAdded()) return;
        ServerConfigDialog.show(requireContext(), () -> {
            refreshServerAddress();
            int request = ++connectionRequest;
            connectionStatus.setVisibility(View.VISIBLE);
            connectionStatus.setText(R.string.lab_server_connecting);
            new ApiClient(requireContext()).getGames("", new ApiCallback<List<Game>>() {
                @Override public void onSuccess(List<Game> games) {
                    if (!isAdded() || getView() == null || request != connectionRequest) return;
                    ((MainActivity) requireActivity()).showStoreAfterServerConnected();
                }
                @Override public void onError(ApiException error) {
                    if (!isAdded() || getView() == null || request != connectionRequest) return;
                    connectionStatus.setText(R.string.lab_server_connection_failed);
                }
            });
        });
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
        ++connectionRequest;
        serverAddress = null;
        connectionStatus = null;
        super.onDestroyView();
    }
}
