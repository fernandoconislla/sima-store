package com.simastore.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.simastore.R;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.CartStore;
import com.simastore.data.local.CatalogCacheAsync;
import com.simastore.data.local.CatalogConnectionState;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.GameDetail;

import java.util.Locale;

public class GameDetailActivity extends AppCompatActivity {
    public static final String EXTRA_GAME_ID = "extra_game_id";

    private ProgressBar progressBar;
    private LinearLayout contentContainer;
    private LinearLayout errorContainer;
    private TextView tvError;
    private ImageView ivCover;
    private TextView tvPlatform;
    private TextView tvPrice;
    private TextView tvTitle;
    private TextView tvDescription;
    private MaterialButton btnAddToCart;
    private MaterialButton btnRetry;
    private TextView tvCartBadge;

    private ApiClient apiClient;
    private CartStore cartStore;
    private int gameId;
    private GameDetail loadedGame;
    private boolean showingOfflineDetail;
    private String lastSessionIdentity;
    private boolean firstResume = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game_detail);
        InsetsHelper.applyTopAndBottomInsets(
                findViewById(R.id.topBar),
                findViewById(R.id.bottomActionBar)
        );

        gameId = getIntent().getIntExtra(EXTRA_GAME_ID, -1);
        if (gameId <= 0) {
            finish();
            return;
        }

        apiClient = new ApiClient(this);
        cartStore = new CartStore(this);
        lastSessionIdentity = currentSessionIdentity();

        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnCart = findViewById(R.id.btnCart);
        progressBar = findViewById(R.id.progressBar);
        contentContainer = findViewById(R.id.contentContainer);
        errorContainer = findViewById(R.id.errorContainer);
        tvError = findViewById(R.id.tvError);
        btnRetry = findViewById(R.id.btnRetry);

        ivCover = findViewById(R.id.ivCover);
        tvPlatform = findViewById(R.id.tvPlatform);
        tvPrice = findViewById(R.id.tvPrice);
        tvTitle = findViewById(R.id.tvTitle);
        tvDescription = findViewById(R.id.tvDescription);
        btnAddToCart = findViewById(R.id.btnAddToCart);
        tvCartBadge = findViewById(R.id.tvCartBadge);

        btnBack.setOnClickListener(v -> finish());
        btnCart.setOnClickListener(v -> startActivity(new Intent(this, CartActivity.class)));
        btnRetry.setOnClickListener(v -> loadGameDetail());

        btnAddToCart.setOnClickListener(v -> {
            if (showingOfflineDetail || loadedGame == null || loadedGame.isPurchased()) {
                return;
            }
            if (cartStore.contains(loadedGame.getId())) {
                startActivity(new Intent(this, CartActivity.class));
            } else {
                if (cartStore.addItem(loadedGame)) {
                    updateCartButton();
                    showAddedToCartSheet();
                } else {
                    updateCartButton();
                    startActivity(new Intent(this, CartActivity.class));
                }
            }
        });

        loadGameDetail();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateCartButton();
        if (firstResume) {
            firstResume = false;
        } else {
            // Re-fetch after Cart closes: ownership can change without a new session.
            lastSessionIdentity = currentSessionIdentity();
            loadGameDetail();
        }
    }

    private String currentSessionIdentity() {
        SessionStore session = new SessionStore(this);
        return session.isLoggedIn()
                ? session.getUserId() + ":" + session.getToken() : "guest";
    }

    private void loadGameDetail() {
        contentContainer.setVisibility(View.GONE);
        errorContainer.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        btnAddToCart.setEnabled(false);
        if (new CatalogConnectionState(this).isOffline()) {
            loadOfflineDetail();
            return;
        }
        apiClient.getGameDetail(gameId, new ApiCallback<>() {
            @Override public void onSuccess(GameDetail result) {
                if (isFinishing() || isDestroyed()) return;
                if (new CatalogConnectionState(GameDetailActivity.this).isManuallyOffline()) {
                    loadOfflineDetail();
                    return;
                }
                showingOfflineDetail = false;
                new CatalogConnectionState(GameDetailActivity.this).setOffline(false);
                CatalogCacheAsync.saveDetail(getApplicationContext(), result);
                displayDetail(result, false);
            }
            @Override public void onError(ApiException error) {
                if (isFinishing() || isDestroyed()) return;
                if (error.isNetworkFailure() || error.getStatusCode() >= 500) {
                    new CatalogConnectionState(GameDetailActivity.this).setOffline(true);
                    loadOfflineDetail();
                } else {
                    progressBar.setVisibility(View.GONE);
                    errorContainer.setVisibility(View.VISIBLE);
                    ApiErrorPresentation presentation =
                            ApiErrorPresentation.describe(GameDetailActivity.this, error);
                    tvError.setText(presentation.title + "\n" + presentation.description);
                    switch (presentation.action) {
                        case SIGN_IN:
                            btnRetry.setText(R.string.action_login);
                            btnRetry.setOnClickListener(v ->
                                    startActivity(new Intent(GameDetailActivity.this, LoginActivity.class)));
                            break;
                        case OPEN_LAB:
                            btnRetry.setText(R.string.nav_lab);
                            btnRetry.setOnClickListener(v -> {
                                Intent lab = new Intent(GameDetailActivity.this, MainActivity.class);
                                lab.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                                lab.putExtra(MainActivity.EXTRA_TARGET_TAB, R.id.nav_lab);
                                startActivity(lab);
                            });
                            break;
                        case NONE:
                            btnRetry.setText(R.string.cd_back);
                            btnRetry.setOnClickListener(v -> finish());
                            break;
                        case RETRY:
                            btnRetry.setText(R.string.retry);
                            btnRetry.setOnClickListener(v -> loadGameDetail());
                            break;
                    }
                }
            }
        });
    }

    private void loadOfflineDetail() {
        CatalogCacheAsync.loadDetail(getApplicationContext(), gameId, (game, failure) -> {
            if (isFinishing() || isDestroyed()) return;
            if (failure != null || game == null) {
                progressBar.setVisibility(View.GONE);
                errorContainer.setVisibility(View.VISIBLE);
                tvError.setText(R.string.store_no_saved_catalog);
            } else {
                showingOfflineDetail = true;
                displayDetail(game, true);
            }
        });
    }

    private void displayDetail(GameDetail result, boolean offline) {
        loadedGame = result;
        progressBar.setVisibility(View.GONE);
        contentContainer.setVisibility(View.VISIBLE);
        errorContainer.setVisibility(View.GONE);
        ivCover.setImageResource(CoverDrawableResolver.resolve(result.getId(), result.getImage()));
        tvPlatform.setText(result.getPlatform());
        tvTitle.setText(result.getTitle());
        tvPrice.setText(PriceFormatter.format(result.getCurrency(), result.getPrice()));
        String description = result.getDescription().isEmpty()
                ? getString(R.string.store_offline_description_missing)
                : result.getDescription();
        tvDescription.setText(offline
                ? getString(R.string.store_offline_detail) + "\n\n" + description
                : result.getDescription());
        updateCartButton();
    }

    /** Only this sheet's actions are interactive until dismissed. */
    private void showAddedToCartSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        dialog.setContentView(R.layout.bottom_sheet_cart_added);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);

        MaterialButton viewCart = dialog.findViewById(R.id.btnSheetViewCart);
        MaterialButton continueShopping = dialog.findViewById(R.id.btnSheetContinueShopping);
        TextView count = dialog.findViewById(R.id.tvSheetCartCount);
        if (viewCart == null || continueShopping == null || count == null) {
            dialog.dismiss();
            return;
        }
        int total = cartStore.getCount();
        count.setText(getResources().getQuantityString(R.plurals.cart_added_count, total, total));
        viewCart.setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(this, CartActivity.class));
        });
        continueShopping.setOnClickListener(v -> {
            dialog.dismiss();
            finish(); // Return to Store.
        });
        dialog.show();
        View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheet != null) sheet.setBackgroundColor(android.graphics.Color.TRANSPARENT);
    }

    private void updateCartButton() {
        int count = cartStore.getCount();
        tvCartBadge.setText(String.valueOf(count));
        tvCartBadge.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        if (loadedGame == null) return;
        if (loadedGame.isPurchased() && !showingOfflineDetail) {
            // The backend is authoritative; do not allow a purchased game into the cart.
            cartStore.removeItem(loadedGame.getId());
            btnAddToCart.setText(R.string.purchased);
            btnAddToCart.setEnabled(false);
            btnAddToCart.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            androidx.core.content.ContextCompat.getColor(this, R.color.sima_disabled)));
            btnAddToCart.setTextColor(
                    androidx.core.content.ContextCompat.getColor(this, R.color.sima_white_70));
            return;
        }
        // Reset the material tint after returning from a purchased/offline state.
        btnAddToCart.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        androidx.core.content.ContextCompat.getColor(this, R.color.sima_blue)));
        btnAddToCart.setTextColor(
                androidx.core.content.ContextCompat.getColor(this, R.color.sima_white));
        if (showingOfflineDetail) {
            btnAddToCart.setEnabled(false);
            btnAddToCart.setText(R.string.store_purchase_offline);
        } else if (cartStore.contains(loadedGame.getId())) {
            btnAddToCart.setEnabled(true);
            btnAddToCart.setText(R.string.in_cart_view);
        } else {
            btnAddToCart.setEnabled(true);
            btnAddToCart.setText(R.string.add_to_cart);
        }
    }
}
