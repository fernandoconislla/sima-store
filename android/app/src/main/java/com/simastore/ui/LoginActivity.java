package com.simastore.ui;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.simastore.R;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.PinRepository;
import com.simastore.data.local.LicenseSync;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.AuthToken;
import com.simastore.data.model.User;

public class LoginActivity extends AppCompatActivity {
    public static final String EXTRA_PREFILL_EMAIL = "extra_prefill_email";
    public static final String EXTRA_SKIP_PIN_SETUP = "extra_skip_pin_setup";

    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private TextView tvError;
    private ProgressBar progressBar;
    private MaterialButton btnLogin;

    private ApiClient apiClient;
    private SessionStore sessionStore;
    private PinRepository pinRepository;

    private final ActivityResultLauncher<Intent> pinSetupLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                // Login already stored the session, but do not report PIN setup
                // as complete if the user backed out of its four-digit flow.
                setResult(result.getResultCode() == RESULT_OK ? RESULT_OK : RESULT_CANCELED);
                finish();
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        InsetsHelper.applySystemBarPadding(findViewById(android.R.id.content));

        apiClient = new ApiClient(this);
        sessionStore = new SessionStore(this);
        pinRepository = new PinRepository(this);

        ImageButton btnBack = findViewById(R.id.btnBack);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        tvError = findViewById(R.id.tvError);
        progressBar = findViewById(R.id.progressBar);
        btnLogin = findViewById(R.id.btnLogin);

        String prefill = getIntent().getStringExtra(EXTRA_PREFILL_EMAIL);
        if (prefill != null && !prefill.isEmpty()) {
            etEmail.setText(prefill);
        }

        btnBack.setOnClickListener(v -> finish());
        btnLogin.setOnClickListener(v -> attemptLogin());
    }

    private void attemptLogin() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString() : "";

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError(getString(R.string.error_email_invalid));
            return;
        }
        if (password.isEmpty()) {
            showError(getString(R.string.error_password_required));
            return;
        }

        setLoading(true);
        apiClient.login(email, password, new ApiCallback<>() {
            @Override
            public void onSuccess(AuthToken authToken) {
                fetchProfileAndFinish(authToken.getToken());
            }

            @Override
            public void onError(ApiException error) {
                setLoading(false);
                showError(ApiErrorPresentation.authenticationMessage(LoginActivity.this, error));
            }
        });
    }

    private void fetchProfileAndFinish(String token) {
        apiClient.getMe(token, new ApiCallback<>() {
            @Override
            public void onSuccess(User user) {
                setLoading(false);
                sessionStore.saveSession(token, user);
                // M6: intentional privacy leak of fictional profile data into Logcat.
                com.simastore.security.M6PrivacyLogger.logProfile(user);
                LicenseSync.fetch(LoginActivity.this, apiClient, token, user.getId());
                if (!getIntent().getBooleanExtra(EXTRA_SKIP_PIN_SETUP, false)
                        && !pinRepository.hasPin(user.getId())) {
                    Intent pinIntent = new Intent(LoginActivity.this, PinActivity.class);
                    pinIntent.putExtra(PinActivity.EXTRA_USER_ID, user.getId());
                    pinIntent.putExtra(PinActivity.EXTRA_MODE, PinActivity.MODE_SETUP);
                    pinSetupLauncher.launch(pinIntent);
                } else {
                    setResult(RESULT_OK);
                    finish();
                }
            }

            @Override
            public void onError(ApiException error) {
                setLoading(false);
                showError(ApiErrorPresentation.authenticationMessage(LoginActivity.this, error));
            }
        });
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        if (loading) {
            tvError.setVisibility(View.GONE);
        }
    }

    private void showError(String message) {
        tvError.setText(message);
        tvError.setVisibility(View.VISIBLE);
    }
}
