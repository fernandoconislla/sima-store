package com.simastore.ui;

import android.content.Intent;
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
