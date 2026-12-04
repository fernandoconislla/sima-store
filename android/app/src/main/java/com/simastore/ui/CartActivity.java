package com.simastore.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.simastore.R;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.CartStore;
import com.simastore.data.local.CatalogConnectionState;
import com.simastore.data.local.LicenseSync;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.Game;
import com.simastore.data.model.Order;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CartActivity extends AppCompatActivity {
    private RecyclerView rvCart;
    private LinearLayout emptyContainer;
    private TextView tvTotal;
    private TextView tvCartError;
    private ProgressBar progressBar;
    private MaterialButton btnConfirmPurchase;

    private CartAdapter adapter;
    private CartStore cartStore;
    private SessionStore sessionStore;
    private ApiClient apiClient;

    private final ActivityResultLauncher<Intent> loginLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && sessionStore.isLoggedIn()) {
                    tvCartError.setVisibility(View.GONE);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cart);
        InsetsHelper.applyTopAndBottomInsets(
                findViewById(R.id.topBar),
                findViewById(R.id.checkoutBar)
        );

        cartStore = new CartStore(this);
        sessionStore = new SessionStore(this);
        apiClient = new ApiClient(this);

        ImageButton btnBack = findViewById(R.id.btnBack);
        rvCart = findViewById(R.id.rvCart);
        emptyContainer = findViewById(R.id.emptyContainer);
        tvTotal = findViewById(R.id.tvTotal);
        tvCartError = findViewById(R.id.tvCartError);
        progressBar = findViewById(R.id.progressBar);
        btnConfirmPurchase = findViewById(R.id.btnConfirmPurchase);

        btnBack.setOnClickListener(v -> finish());

        adapter = new CartAdapter(game -> {
            cartStore.removeItem(game.getId());
            refreshCart();
        });
        rvCart.setLayoutManager(new LinearLayoutManager(this));
        rvCart.setAdapter(adapter);

        btnConfirmPurchase.setOnClickListener(v -> confirmPurchase());
        refreshCart();
    }

    @Override protected void onResume() {
        super.onResume();
        if (cartStore != null) refreshCart();
    }

    private void refreshCart() {
        List<Game> items = cartStore.getItems();
        adapter.submitList(items);
        tvTotal.setText(PriceFormatter.format(items.isEmpty() ? "USD" : items.get(0).getCurrency(), cartStore.getTotal()));
        boolean isEmpty = items.isEmpty();
        emptyContainer.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rvCart.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        boolean offline = new CatalogConnectionState(this).isOffline();
        btnConfirmPurchase.setEnabled(!isEmpty && !offline);
        if (!isEmpty && offline) {
            tvCartError.setText(R.string.store_checkout_offline);
            tvCartError.setVisibility(View.VISIBLE);
        } else if (!isEmpty && tvCartError.getText().toString()
                .equals(getString(R.string.store_checkout_offline))) {
            tvCartError.setVisibility(View.GONE);
        }
    }

    private void confirmPurchase() {
        if (new CatalogConnectionState(this).isOffline()) {
            tvCartError.setText(R.string.store_checkout_offline);
            tvCartError.setVisibility(View.VISIBLE);
            return;
        }
        List<Game> items = cartStore.getItems();
        if (items.isEmpty()) {
            return;
        }
        if (!sessionStore.isLoggedIn()) {
            Toast.makeText(this, R.string.cart_login_required, Toast.LENGTH_SHORT).show();
            loginLauncher.launch(new Intent(this, LoginActivity.class));
            return;
        }

        List<Integer> gameIds = new ArrayList<>(items.size());
        for (Game game : items) {
            gameIds.add(game.getId());
        }

        tvCartError.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        btnConfirmPurchase.setEnabled(false);

        apiClient.createOrder(sessionStore.getToken(), gameIds, new ApiCallback<>() {
            @Override
            public void onSuccess(Order order) {
                LicenseSync.fetch(CartActivity.this, apiClient, sessionStore.getToken(), sessionStore.getUserId());
                progressBar.setVisibility(View.GONE);
                cartStore.clear();
                refreshCart();

                new MaterialAlertDialogBuilder(CartActivity.this)
                        .setTitle(R.string.order_success_title)
                        .setMessage(getString(R.string.order_success_body, order.getId(), order.getTotal()))
                        .setPositiveButton(R.string.go_to_library, (d, which) -> {
                            Intent intent = new Intent(CartActivity.this, MainActivity.class);
                            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            intent.putExtra(MainActivity.EXTRA_TARGET_TAB, R.id.nav_library);
                            startActivity(intent);
                            finish();
                        })
                        .setNegativeButton(R.string.close, (d, which) -> finish())
                        .show();
            }

            @Override
            public void onError(ApiException error) {
                progressBar.setVisibility(View.GONE);
                btnConfirmPurchase.setEnabled(!cartStore.getItems().isEmpty());
                if (error.isUnauthorized()) {
                    sessionStore.clear();
                    Toast.makeText(CartActivity.this, R.string.session_expired, Toast.LENGTH_SHORT).show();
                    loginLauncher.launch(new Intent(CartActivity.this, LoginActivity.class));
                } else {
                    tvCartError.setText(error.getMessage());
                    tvCartError.setVisibility(View.VISIBLE);
                }
            }
        });
    }
}
