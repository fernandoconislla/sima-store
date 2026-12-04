package com.simastore.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.simastore.R;
import com.simastore.data.local.CartStore;
import com.simastore.data.local.SessionStore;

public class MainActivity extends AppCompatActivity {
    public static final String EXTRA_TARGET_TAB = "extra_target_tab";

    private BottomNavigationView bottomNavigation;
    private TextView tvCartBadge;
    private CartStore cartStore;
    private SessionStore sessionStore;

    // Login is a separate full-screen Activity. A cancelled login leaves Store visible.
    private final ActivityResultLauncher<Intent> accountLoginLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (sessionStore.isLoggedIn()) {
                    bottomNavigation.setSelectedItemId(R.id.nav_account);
                } else {
                    bottomNavigation.setSelectedItemId(R.id.nav_store);
                }
            });


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        cartStore = new CartStore(this);
        sessionStore = new SessionStore(this);
        tvCartBadge = findViewById(R.id.tvCartBadge);
        bottomNavigation = findViewById(R.id.bottomNavigation);
        InsetsHelper.applyTopInsets(findViewById(R.id.topBar));

        ImageButton btnServerSettings = findViewById(R.id.btnServerSettings);
        ImageButton btnCart = findViewById(R.id.btnCart);

        btnServerSettings.setOnClickListener(v ->
                ServerConfigDialog.show(this, this::notifyActiveFragmentServerChanged));

        btnCart.setOnClickListener(v ->
                startActivity(new Intent(this, CartActivity.class)));

        bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_store) {
                showFragment(new StoreFragment());
                return true;
            } else if (itemId == R.id.nav_library) {
                showFragment(new LibraryFragment());
                return true;
            } else if (itemId == R.id.nav_orders) {
                showFragment(new OrdersFragment());
                return true;
            } else if (itemId == R.id.nav_account) {
                if (!sessionStore.isLoggedIn()) {
                    // Avoid an intermediate Guest screen. The bottom bar remains behind LoginActivity.
                    bottomNavigation.setSelectedItemId(R.id.nav_store);
                    accountLoginLauncher.launch(new Intent(this, LoginActivity.class));
                    return false;
                }
                showFragment(new AccountFragment());
                return true;
            }
            return false;
        });

        int initialTab = getIntent().getIntExtra(EXTRA_TARGET_TAB, R.id.nav_store);
        bottomNavigation.setSelectedItemId(initialTab);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        int targetTab = intent.getIntExtra(EXTRA_TARGET_TAB, -1);
        if (targetTab != -1) {
            bottomNavigation.setSelectedItemId(targetTab);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateCartBadge();
    }

    public void showStoreAfterLogout() {
        bottomNavigation.setSelectedItemId(R.id.nav_store);
    }

    private void updateCartBadge() {
        int count = cartStore.getCount();
        if (count > 0) {
            tvCartBadge.setVisibility(View.VISIBLE);
            tvCartBadge.setText(String.valueOf(count));
        } else {
            tvCartBadge.setVisibility(View.GONE);
        }
    }

    private void notifyActiveFragmentServerChanged() {
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
        if (current instanceof StoreFragment) {
            ((StoreFragment) current).reloadFromServerChange();
        } else if (current instanceof LibraryFragment) {
            ((LibraryFragment) current).reloadFromServerChange();
        } else if (current instanceof OrdersFragment) {
            ((OrdersFragment) current).reloadFromServerChange();
        } else if (current instanceof AccountFragment) {
            ((AccountFragment) current).reloadFromServerChange();
        }
    }

    private void showFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

}
