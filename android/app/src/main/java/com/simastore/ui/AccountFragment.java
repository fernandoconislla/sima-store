package com.simastore.ui;

import android.content.Intent;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.LabResetLocalStore;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.simastore.R;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.User;

public class AccountFragment extends Fragment {
    private LinearLayout guestContainer;
    private LinearLayout userContainer;
    private TextView tvUserName;
    private TextView tvUserEmail;

    private SessionStore sessionStore;
    private boolean resetInProgress;

    private final ActivityResultLauncher<Intent> authLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> refreshUi());

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_account, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionStore = new SessionStore(requireContext());

        guestContainer = view.findViewById(R.id.guestContainer);
        userContainer = view.findViewById(R.id.userContainer);
        tvUserName = view.findViewById(R.id.tvUserName);
        tvUserEmail = view.findViewById(R.id.tvUserEmail);

        MaterialButton btnLogin = view.findViewById(R.id.btnLogin);
        MaterialButton btnMyProfile = view.findViewById(R.id.btnMyProfile);
        MaterialButton btnLogout = view.findViewById(R.id.btnLogout);
        MaterialButton btnResetLabData = view.findViewById(R.id.btnResetLabData);
        btnResetLabData.setOnClickListener(v -> showResetConfirmation());

        btnLogin.setOnClickListener(v ->
                authLauncher.launch(new Intent(requireContext(), LoginActivity.class)));
        btnMyProfile.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), ProfileActivity.class)));
        btnLogout.setOnClickListener(v -> {
            sessionStore.clear();
            Toast.makeText(requireContext(), R.string.logout_done, Toast.LENGTH_SHORT).show();
            ((MainActivity) requireActivity()).showStoreAfterLogout();
        });

        refreshUi();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshUi();
    }

    public void reloadFromServerChange() {
        if (isAdded()) {
            refreshUi();
        }
    }

    private void showResetConfirmation() {
        if (resetInProgress || !isAdded()) return;
        EditText codeInput = new EditText(requireContext());
        codeInput.setSingleLine(true);
        codeInput.setHint(R.string.lab_reset_code_hint);
        codeInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        codeInput.setTextSize(16);
        FrameLayout wrapper = new FrameLayout(requireContext());
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        wrapper.setPadding(pad, 0, pad, 0);
        wrapper.addView(codeInput, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.lab_reset_confirm_title)
                .setMessage(R.string.lab_reset_confirm_message)
                .setView(wrapper)
                .setNegativeButton(R.string.server_config_cancel, (d, which) -> {})
                .setPositiveButton(R.string.lab_reset_confirm_action, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String code = codeInput.getText().toString().trim();
                    if (code.isEmpty()) {
                        codeInput.setError(getString(R.string.lab_reset_code_required));
                        return;
                    }
                    if (resetInProgress) return;
                    resetInProgress = true;
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    new ApiClient(requireContext()).resetLab(code, new ApiCallback<>() {
                        @Override public void onSuccess(Boolean success) {
                            if (!isAdded()) return;
                            if (!Boolean.TRUE.equals(success)) {
                                resetInProgress = false;
                                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                codeInput.setError(getString(R.string.lab_reset_backend_failed));
                                return;
                            }
                            LabResetLocalStore.clear(requireContext(), error -> {
                                if (!isAdded()) return;
                                resetInProgress = false;
                                dialog.dismiss();
                                if (error != null) {
                                    new MaterialAlertDialogBuilder(requireContext())
                                            .setTitle(R.string.lab_reset_local_failed_title)
                                            .setMessage(getString(R.string.lab_reset_local_failed,
                                                    error.getMessage()))
                                            .setPositiveButton(android.R.string.ok, null)
                                            .show();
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
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                            codeInput.setError(error.getMessage());
                        }
                    });
                }));
        dialog.show();
    }

    private void refreshUi() {
        if (!isAdded() || getView() == null || sessionStore == null) return;
        User user = sessionStore.getUser();
        if (sessionStore.isLoggedIn() && user != null) {
            guestContainer.setVisibility(View.GONE);
            userContainer.setVisibility(View.VISIBLE);
            tvUserName.setText(user.getName());
            tvUserEmail.setText(user.getEmail());
        } else {
            userContainer.setVisibility(View.GONE);
            guestContainer.setVisibility(View.VISIBLE);
        }
    }
}
