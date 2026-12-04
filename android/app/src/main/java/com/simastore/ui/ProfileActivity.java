package com.simastore.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.simastore.R;
import com.simastore.security.RootDetector;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.PinRepository;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.User;

public class ProfileActivity extends AppCompatActivity {
    private ProgressBar progressBar;
    private LinearLayout profileCard;
    private TextView tvProfileId;
    private TextView tvProfileName;
    private TextView tvProfileEmail;
    private TextView tvProfilePhone;
    private TextView tvProfileBillingAddress;
    private TextView tvProfileDateOfBirth;
    private TextView tvProfileLastLoginIp;
    private TextView tvProfilePinStatus;
    private TextView tvError;
    private View rootBlockedCard;

    private ApiClient apiClient;
    private SessionStore sessionStore;
    private PinRepository pinRepository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        InsetsHelper.applySystemBarPadding(findViewById(android.R.id.content));

        apiClient = new ApiClient(this);
        sessionStore = new SessionStore(this);
        pinRepository = new PinRepository(this);

        if (!sessionStore.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        ImageButton btnBack = findViewById(R.id.btnBack);
        progressBar = findViewById(R.id.progressBar);
        profileCard = findViewById(R.id.profileCard);
        tvProfileId = findViewById(R.id.tvProfileId);
        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvProfilePhone = findViewById(R.id.tvProfilePhone);
        tvProfileBillingAddress = findViewById(R.id.tvProfileBillingAddress);
        tvProfileDateOfBirth = findViewById(R.id.tvProfileDateOfBirth);
        tvProfileLastLoginIp = findViewById(R.id.tvProfileLastLoginIp);
        tvProfilePinStatus = findViewById(R.id.tvProfilePinStatus);
        tvError = findViewById(R.id.tvError);
        rootBlockedCard = findViewById(R.id.rootBlockedCard);
        findViewById(R.id.btnRootBlockedBack).setOnClickListener(v -> finish());

        btnBack.setOnClickListener(v -> finish());
        // All M7 checks are inside one interceptable gate; run off the UI thread.
        profileCard.setVisibility(View.GONE);
        tvError.setVisibility(View.GONE);
        rootBlockedCard.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            boolean rooted = RootDetector.isRooted(getApplicationContext());
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                progressBar.setVisibility(View.GONE);
                if (rooted) {
                    // Prominent full-screen state, distinct from regular API errors.
                    profileCard.setVisibility(View.GONE);
                    rootBlockedCard.setVisibility(View.VISIBLE);
                } else {
                    loadProfile();
                }
            });
        }, "SIMA-M7-RootCheck").start();
    }

    private void loadProfile() {
        User cached = sessionStore.getUser();
        if (cached != null) {
            bindUser(cached);
        } else {
            profileCard.setVisibility(View.GONE);
        }

        progressBar.setVisibility(View.VISIBLE);
        tvError.setVisibility(View.GONE);

        apiClient.getMe(sessionStore.getToken(), new ApiCallback<>() {
            @Override
            public void onSuccess(User user) {
                progressBar.setVisibility(View.GONE);
                sessionStore.updateUser(user);
                profileCard.setVisibility(View.VISIBLE);
                bindUser(user);
            }

            @Override
            public void onError(ApiException error) {
                progressBar.setVisibility(View.GONE);
                if (error.isUnauthorized()) {
                    sessionStore.clear();
                    Toast.makeText(ProfileActivity.this, R.string.session_expired, Toast.LENGTH_SHORT).show();
                    startActivity(new Intent(ProfileActivity.this, LoginActivity.class));
                    finish();
                } else {
                    tvError.setText(error.getMessage());
                    tvError.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void bindUser(User user) {
        tvProfileId.setText(String.valueOf(user.getId()));
        tvProfileName.setText(user.getName());
        tvProfileEmail.setText(user.getEmail());
        tvProfilePhone.setText(profileValue(user.getPhone()));
        tvProfileBillingAddress.setText(profileValue(user.getBillingAddress()));
        tvProfileDateOfBirth.setText(profileValue(user.getDateOfBirth()));
        tvProfileLastLoginIp.setText(profileValue(user.getLastLoginIp()));
        boolean hasPin = pinRepository.hasPin(user.getId());
        tvProfilePinStatus.setText(
                hasPin ? R.string.profile_pin_configured : R.string.profile_pin_not_configured
        );
    }
    private String profileValue(String value) {
        return value == null || value.isEmpty()
                ? getString(R.string.profile_not_available) : value;
    }
}
