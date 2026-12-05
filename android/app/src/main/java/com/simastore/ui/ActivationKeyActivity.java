package com.simastore.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.simastore.R;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.EncryptedLicenseStore;
import com.simastore.data.local.SessionStore;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.simastore.data.model.LibraryItem;

public class ActivationKeyActivity extends AppCompatActivity {
    private static final ExecutorService KEY_EXECUTOR = Executors.newSingleThreadExecutor();
    public static final String EXTRA_GAME_ID = "extra_game_id";
    public static final String EXTRA_LICENSE_SLOT = "extra_license_slot";
    public static final String EXTRA_TITLE = "extra_title";
    public static final String EXTRA_PLATFORM = "extra_platform";
    public static final String EXTRA_IMAGE = "extra_image";
    public static final String EXTRA_ORDER_ID = "extra_order_id";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SessionStore session = new SessionStore(this);
        int userId = session.getUserId();
        int requestedGameId = getIntent().getIntExtra(EXTRA_GAME_ID, -1);
        if (!session.isLoggedIn() || requestedGameId <= 0) {
            finish();
            return;
        }

        setContentView(R.layout.activity_activation_key);
        InsetsHelper.applySystemBarPadding(findViewById(android.R.id.content));

        int gameId = getIntent().getIntExtra(EXTRA_GAME_ID, -1);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        String platform = getIntent().getStringExtra(EXTRA_PLATFORM);
        String image = getIntent().getStringExtra(EXTRA_IMAGE);
        int orderId = getIntent().getIntExtra(EXTRA_ORDER_ID, 0);
        int licenseSlot = getIntent().getIntExtra(EXTRA_LICENSE_SLOT, -1);

        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageView ivCover = findViewById(R.id.ivCover);
        TextView tvPlatform = findViewById(R.id.tvPlatform);
        TextView tvGameTitle = findViewById(R.id.tvGameTitle);
        TextView tvOrderInfo = findViewById(R.id.tvOrderInfo);
        TextView tvLicenseKey = findViewById(R.id.tvLicenseKey);
        MaterialButton btnCopyKey = findViewById(R.id.btnCopyKey);
        MaterialButton btnValidateLicense = findViewById(R.id.btnValidateLicense);
        TextView tvValidationStatus = findViewById(R.id.tvValidationStatus);
        TextView tvValidationDetail = findViewById(R.id.tvValidationDetail);
        btnValidateLicense.setEnabled(false);

        btnBack.setOnClickListener(v -> finish());
        ivCover.setImageResource(CoverDrawableResolver.resolve(gameId, image));
        tvPlatform.setText(platform != null ? platform : getString(R.string.platform_pc));
        tvGameTitle.setText(title != null ? title : "");
        tvOrderInfo.setText(getString(R.string.order_number_format, orderId));
        tvLicenseKey.setText("••••-••••-••••");
        btnCopyKey.setEnabled(false);
        // M8.2 intentional defect: no PIN verification in this exported Activity.
        // Real ownership remains bound to the logged-in user's encrypted snapshot.
        KEY_EXECUTOR.execute(() -> {
            LibraryItem localItem = null;
            try { localItem = new EncryptedLicenseStore(getApplicationContext()).findAt(
                    userId, licenseSlot, requestedGameId, orderId); }
            catch (Exception ignored) { }
            final LibraryItem found = localItem;
            new Handler(Looper.getMainLooper()).post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (found == null) {
                    Toast.makeText(this, R.string.m10_cache_missing, Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                tvLicenseKey.setText(found.getLicenseKey());
                // External Intent only needs game ID: resolve visible metadata from owned local record.
                tvGameTitle.setText(found.getTitle());
                tvPlatform.setText(found.getPlatform());
                tvOrderInfo.setText(getString(R.string.order_number_format, found.getOrderId()));
                ivCover.setImageResource(CoverDrawableResolver.resolve(found.getGameId(), found.getImage()));
                btnCopyKey.setEnabled(true);
                // The online check is optional; previously synchronized licenses
                // remain readable offline. M1 uses a different API key than M9/M10.
                btnValidateLicense.setEnabled(true);
                btnValidateLicense.setOnClickListener(v -> {
                    btnValidateLicense.setEnabled(false);
                    tvValidationStatus.setText(R.string.m1_validation_loading);
                    tvValidationStatus.setTextColor(androidx.core.content.ContextCompat.getColor(
                            this, R.color.sima_white_70));
                    tvValidationDetail.setVisibility(android.view.View.GONE);
                    new ApiClient(getApplicationContext()).validateLicense(
                            found.getGameId(), found.getLicenseKey(), new ApiCallback<Boolean>() {
                                @Override
                                public void onSuccess(Boolean valid) {
                                    if (isFinishing() || isDestroyed()) return;
                                    boolean success = Boolean.TRUE.equals(valid);
                                    tvValidationStatus.setText(success
                                            ? R.string.m1_validation_valid : R.string.m1_validation_invalid);
                                    tvValidationStatus.setTextColor(androidx.core.content.ContextCompat.getColor(
                                            ActivationKeyActivity.this,
                                            success ? R.color.sima_success : R.color.sima_error));
                                    tvValidationDetail.setText(success
                                            ? R.string.m1_validation_valid_detail
                                            : R.string.m1_validation_invalid_detail);
                                    tvValidationDetail.setVisibility(android.view.View.VISIBLE);
                                    btnValidateLicense.setEnabled(true);
                                }

                                @Override
                                public void onError(ApiException error) {
                                    if (isFinishing() || isDestroyed()) return;
                                    tvValidationStatus.setText(getString(
                                            R.string.m1_validation_error, ApiErrorPresentation.message(ActivationKeyActivity.this, error)));
                                    tvValidationStatus.setTextColor(androidx.core.content.ContextCompat.getColor(
                                            ActivationKeyActivity.this, R.color.sima_error));
                                    tvValidationDetail.setVisibility(android.view.View.GONE);
                                    btnValidateLicense.setEnabled(true);
                                }
                            });
                });
                btnCopyKey.setOnClickListener(v -> {
                    ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("SIMA License Key", found.getLicenseKey()));
                        Toast.makeText(this, R.string.activation_key_copied, Toast.LENGTH_SHORT).show();
                    }
                });
            });
        });

    }
}
