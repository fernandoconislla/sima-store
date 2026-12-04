package com.simastore.ui;

import android.content.Intent;
import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.widget.ImageButton;

import androidx.appcompat.app.AppCompatActivity;

import com.simastore.R;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.LibraryItem;

/**
 * M8.2 intentional exported-Activity flaw: checks only the legitimate user
 * session, NOT any PIN result or short-lived authorization. An ADB start with
 * no extras opens the same library for the currently authenticated user.
 */
public class ProtectedLibraryActivity extends AppCompatActivity {
    private SessionStore session;
    private int entryUserId;
    private String entryToken;
    private boolean openingOwnedKey;
    private boolean libraryResumed;
    private final Application.ActivityLifecycleCallbacks childLifecycle =
            new Application.ActivityLifecycleCallbacks() {
        @Override public void onActivityCreated(Activity a, Bundle state) {}
        @Override public void onActivityStarted(Activity a) {}
        @Override public void onActivityResumed(Activity a) {}
        @Override public void onActivityPaused(Activity a) {}
        @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}
        @Override public void onActivityDestroyed(Activity a) {}
        @Override public void onActivityStopped(Activity a) {
            // If the user's key detail is sent to background, the protected
            // library underneath must not survive in the recent task history.
            if (a instanceof ActivationKeyActivity && !libraryResumed
                    && !isFinishing() && !isChangingConfigurations()) finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        session = new SessionStore(this);
        if (!session.isLoggedIn()) {
            finish();
            return;
        }
        entryUserId = session.getUserId();
        entryToken = session.getToken();
        getApplication().registerActivityLifecycleCallbacks(childLifecycle);

        setContentView(R.layout.activity_protected_library);
        InsetsHelper.applyTopInsets(findViewById(R.id.protectedLibraryTopBar));
        ImageButton back = findViewById(R.id.btnProtectedLibraryBack);
        back.setOnClickListener(v -> finish());

        // Reuse the current synchronization, encrypted M10 vault, SQLite M4
        // search, purchase ordering and license cards without a second copy.
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.protectedLibraryContent, new LibraryFragment())
                    .commit();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        libraryResumed = true;
        if (session == null) return;
        if (!session.isLoggedIn() || session.getUserId() != entryUserId
                || !entryToken.equals(session.getToken())) {
            finish();
        }
    }

    public void openPurchasedKey(LibraryItem item) {
        if (session == null || !session.isLoggedIn()
                || session.getUserId() != entryUserId
                || !entryToken.equals(session.getToken())
                || item.getGameId() <= 0) {
            finish();
            return;
        }
        Intent intent = new Intent(this, ActivationKeyActivity.class);
        intent.putExtra(ActivationKeyActivity.EXTRA_GAME_ID, item.getGameId());
        intent.putExtra(ActivationKeyActivity.EXTRA_LICENSE_SLOT, item.getLicenseSlot());
        intent.putExtra(ActivationKeyActivity.EXTRA_TITLE, item.getTitle());
        intent.putExtra(ActivationKeyActivity.EXTRA_PLATFORM, item.getPlatform());
        intent.putExtra(ActivationKeyActivity.EXTRA_IMAGE, item.getImage());
        intent.putExtra(ActivationKeyActivity.EXTRA_ORDER_ID, item.getOrderId());
        openingOwnedKey = true;
        startActivity(intent);
    }

    @Override
    protected void onPause() {
        libraryResumed = false;
        super.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Explicit exit and backgrounding close this protected view; a
        // legitimate child key screen may temporarily cover the library.
        if (!openingOwnedKey && !isChangingConfigurations()) finish();
        openingOwnedKey = false;
    }

    @Override
    protected void onDestroy() {
        if (session != null && entryToken != null) {
            getApplication().unregisterActivityLifecycleCallbacks(childLifecycle);
        }
        super.onDestroy();
    }
}
