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
    private TextView tvCartBadge;

    private ApiClient apiClient;
    private CartStore cartStore;
    private int gameId;
    private GameDetail loadedGame;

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

        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnCart = findViewById(R.id.btnCart);
        progressBar = findViewById(R.id.progressBar);
        contentContainer = findViewById(R.id.contentContainer);
        errorContainer = findViewById(R.id.errorContainer);
        tvError = findViewById(R.id.tvError);
        MaterialButton btnRetry = findViewById(R.id.btnRetry);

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
            if (loadedGame == null) {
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
    }

    private void loadGameDetail() {
        contentContainer.setVisibility(View.GONE);
        errorContainer.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        btnAddToCart.setEnabled(false);

        apiClient.getGameDetail(gameId, new ApiCallback<>() {
            @Override
            public void onSuccess(GameDetail result) {
                loadedGame = result;
                progressBar.setVisibility(View.GONE);
                contentContainer.setVisibility(View.VISIBLE);
                btnAddToCart.setEnabled(true);

                ivCover.setImageResource(CoverDrawableResolver.resolve(result.getId(), result.getImage()));
                tvPlatform.setText(result.getPlatform());
                tvTitle.setText(result.getTitle());
                tvPrice.setText(PriceFormatter.format(result.getCurrency(), result.getPrice()));
                tvDescription.setText(result.getDescription());
                updateCartButton();
            }

            @Override
            public void onError(ApiException error) {
                progressBar.setVisibility(View.GONE);
                errorContainer.setVisibility(View.VISIBLE);
                tvError.setText(error.getMessage());
            }
        });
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
        if (loadedGame == null) {
            return;
        }
        if (cartStore.contains(loadedGame.getId())) {
            btnAddToCart.setText(R.string.in_cart_view);
        } else {
            btnAddToCart.setText(R.string.add_to_cart);
        }
    }
}
