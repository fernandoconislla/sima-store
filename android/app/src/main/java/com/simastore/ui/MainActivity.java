package com.simastore.ui;

import android.content.Intent;
import android.os.Bundle;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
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
import com.simastore.data.local.ServerConfigStore;

public class MainActivity extends AppCompatActivity {
    public static final String EXTRA_TARGET_TAB = "extra_target_tab";
    private static final String STATE_SELECTED_TAB = "selected_tab";
    private static final String STATE_PENDING_LIBRARY_USER = "pending_library_user";
    private static final String STATE_PENDING_LIBRARY_TOKEN_FINGERPRINT =
            "pending_library_token_fingerprint";

    private BottomNavigationView bottomNavigation;
    private TextView tvCartBadge;
    private CartStore cartStore;
    private SessionStore sessionStore;
    private int pendingLibraryUserId = -1;
    private String pendingLibraryToken;

    /** Verify the pending login identity after MainActivity is recreated.
     * Never store the bearer token itself in the saved Activity state. */
    private static String tokenFingerprint(String token) {
        if (token == null || token.isEmpty()) return "";
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.encodeToString(digest, Base64.NO_WRAP);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    // Library is not a tab/Fragment in the main activity anymore.
    // Both launchers are lifecycle-registered and keep the previous tab selected.
    private final ActivityResultLauncher<Intent> libraryLoginLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && sessionStore.isLoggedIn()) {
                    requestLibraryPin();
                }
            });

    // Guests go directly to sign-in when selecting Account.
    // Cancel keeps the previously selected tab; success opens the account profile.
    private final ActivityResultLauncher<Intent> accountLoginLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (sessionStore.isLoggedIn()) {
                    bottomNavigation.setSelectedItemId(R.id.nav_account);
                }
            });

    private final ActivityResultLauncher<Intent> libraryPinLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                boolean sameAccount = sessionStore.isLoggedIn()
                        && sessionStore.getUserId() == pendingLibraryUserId
                        && pendingLibraryToken != null
                        && pendingLibraryToken.equals(sessionStore.getToken());
                pendingLibraryUserId = -1;
                pendingLibraryToken = null;
                if (result.getResultCode() == RESULT_OK && sameAccount) {
                    startActivity(new Intent(this, ProtectedLibraryActivity.class));
                }
            });

    private void requestLibraryPin() {
        if (!sessionStore.isLoggedIn()) return;
        int userId = sessionStore.getUserId();
        pendingLibraryUserId = userId;
        pendingLibraryToken = sessionStore.getToken();
        com.simastore.data.local.PinRepository pins =
                new com.simastore.data.local.PinRepository(this);
        Intent pin = new Intent(this, PinActivity.class);
        pin.putExtra(PinActivity.EXTRA_USER_ID, userId);
        pin.putExtra(PinActivity.EXTRA_MODE,
                pins.hasPin(userId) ? PinActivity.MODE_VERIFY : PinActivity.MODE_SETUP);
        libraryPinLauncher.launch(pin);
    }

    private void openProtectedLibrary() {
        if (!sessionStore.isLoggedIn()) {
            // This login does not create a PIN behind the scenes. MainActivity
            // handles setup/verification and then opens ProtectedLibrary.
            Intent login = new Intent(this, LoginActivity.class);
            login.putExtra(LoginActivity.EXTRA_SKIP_PIN_SETUP, true);
            libraryLoginLauncher.launch(login);
        } else {
            requestLibraryPin();
        }
    }


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        cartStore = new CartStore(this);
        sessionStore = new SessionStore(this);
        if (savedInstanceState != null) {
            int pendingUser = savedInstanceState.getInt(STATE_PENDING_LIBRARY_USER, -1);
            String expectedFingerprint = savedInstanceState.getString(
                    STATE_PENDING_LIBRARY_TOKEN_FINGERPRINT, "");
            if (sessionStore.isLoggedIn() && sessionStore.getUserId() == pendingUser
                    && !expectedFingerprint.isEmpty()
                    && expectedFingerprint.equals(tokenFingerprint(sessionStore.getToken()))) {
                pendingLibraryUserId = pendingUser;
                pendingLibraryToken = sessionStore.getToken();
            }
        }
        tvCartBadge = findViewById(R.id.tvCartBadge);
        bottomNavigation = findViewById(R.id.bottomNavigation);
        InsetsHelper.applyTopInsets(findViewById(R.id.topBar));

        ImageButton btnCart = findViewById(R.id.btnCart);

        btnCart.setOnClickListener(v ->
                startActivity(new Intent(this, CartActivity.class)));

        bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_store) {
                showFragment(new StoreFragment());
                return true;
            } else if (itemId == R.id.nav_library) {
                // Library opens a protected Activity after Login/PIN. It is a
                // modal destination, so keep the previous tab selected and
                // restore it when PIN is cancelled or Library is closed.
                openProtectedLibrary();
                return false;
            } else if (itemId == R.id.nav_orders) {
                showFragment(new OrdersFragment());
                return true;
            } else if (itemId == R.id.nav_account) {
                if (!sessionStore.isLoggedIn()) {
                    accountLoginLauncher.launch(new Intent(this, LoginActivity.class));
                    return false;
                }
                showFragment(new AccountFragment());
                return true;
            } else if (itemId == R.id.nav_lab) {
                showFragment(new LabFragment());
                return true;
            }
            return false;
        });

        boolean firstSetup = !new ServerConfigStore(this).isConfigured();
        int initialTab = firstSetup ? R.id.nav_lab
                : (savedInstanceState == null
                    ? getIntent().getIntExtra(EXTRA_TARGET_TAB, R.id.nav_store)
                    : savedInstanceState.getInt(STATE_SELECTED_TAB, R.id.nav_store));
        if (initialTab == R.id.nav_library) {
            bottomNavigation.setSelectedItemId(R.id.nav_store);
            openProtectedLibrary();
        } else {
            bottomNavigation.setSelectedItemId(initialTab);
        }
        // First setup opens Lab with its inline IP:PORT input; no pop-up dialog.
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(STATE_SELECTED_TAB, bottomNavigation.getSelectedItemId());
        outState.putInt(STATE_PENDING_LIBRARY_USER, pendingLibraryUserId);
        outState.putString(STATE_PENDING_LIBRARY_TOKEN_FINGERPRINT,
                pendingLibraryUserId > 0 ? tokenFingerprint(pendingLibraryToken) : "");
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        int targetTab = intent.getIntExtra(EXTRA_TARGET_TAB, -1);
        if (targetTab == R.id.nav_library) {
            openProtectedLibrary();
        } else if (targetTab != -1) {
            bottomNavigation.setSelectedItemId(targetTab);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateCartBadge();
    }

    public void showLabSettings() {
        bottomNavigation.setSelectedItemId(R.id.nav_lab);
    }

    public void showStoreAfterServerConnected() {
        bottomNavigation.setSelectedItemId(R.id.nav_store);
    }

    public void showStoreAfterLabReset() {
        pendingLibraryUserId = -1;
        pendingLibraryToken = null;
        // Reset lab data but keep the configured server and connection settings.
        // Replace Store even if that tab was already selected to load fresh demo data.
        bottomNavigation.setSelectedItemId(R.id.nav_store);
        showFragment(new StoreFragment());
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

    private void showFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

}
