package com.simastore.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.simastore.R;
import com.simastore.data.api.ApiCallback;
import com.simastore.data.api.ApiClient;
import com.simastore.data.api.ApiException;
import com.simastore.data.local.PinRepository;
import com.simastore.data.local.LicenseSync;
import com.simastore.data.local.ServerConfigStore;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.LibraryItem;

import java.util.List;

public class LibraryFragment extends Fragment {
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvLibrary;
    private ProgressBar progressBar;
    private LinearLayout stateContainer;
    private TextView tvStateTitle;
    private TextView tvStateBody;
    private MaterialButton btnStateAction;

    private LibraryAdapter adapter;
    private ApiClient apiClient;
    private SessionStore sessionStore;
    private ServerConfigStore serverConfigStore;
    private PinRepository pinRepository;

    private LibraryItem pendingKeyItem;

    private final ActivityResultLauncher<Intent> loginLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> loadLibrary(true));

    private final ActivityResultLauncher<Intent> pinVerifyLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && pendingKeyItem != null) {
                    openActivationKey(pendingKeyItem);
                }
                pendingKeyItem = null;
            });

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_library, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        apiClient = new ApiClient(requireContext());
        sessionStore = new SessionStore(requireContext());
        serverConfigStore = new ServerConfigStore(requireContext());
        pinRepository = new PinRepository(requireContext());

        swipeRefresh = view.findViewById(R.id.swipeRefresh);
        rvLibrary = view.findViewById(R.id.rvLibrary);
        progressBar = view.findViewById(R.id.progressBar);
        stateContainer = view.findViewById(R.id.stateContainer);
        tvStateTitle = view.findViewById(R.id.tvStateTitle);
        tvStateBody = view.findViewById(R.id.tvStateBody);
        btnStateAction = view.findViewById(R.id.btnStateAction);

        adapter = new LibraryAdapter(this::handleViewKeyClick);
        rvLibrary.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvLibrary.setAdapter(adapter);

        swipeRefresh.setColorSchemeResources(R.color.sima_blue);
        swipeRefresh.setOnRefreshListener(() -> loadLibrary(false));

        loadLibrary(true);
    }

    public void reloadFromServerChange() {
        if (isAdded() && getView() != null) {
            loadLibrary(true);
        }
    }

    private void handleViewKeyClick(LibraryItem item) {
        int userId = sessionStore.getUserId();
        if (userId <= 0) {
            loginLauncher.launch(new Intent(requireContext(), LoginActivity.class));
            return;
        }
        pendingKeyItem = item;
        Intent pinIntent = new Intent(requireContext(), PinActivity.class);
        pinIntent.putExtra(PinActivity.EXTRA_USER_ID, userId);
        pinIntent.putExtra(
                PinActivity.EXTRA_MODE,
                pinRepository.hasPin(userId) ? PinActivity.MODE_VERIFY : PinActivity.MODE_SETUP
        );
        pinVerifyLauncher.launch(pinIntent);
    }

    private void openActivationKey(LibraryItem item) {
        Intent intent = new Intent(requireContext(), ActivationKeyActivity.class);
        intent.putExtra(ActivationKeyActivity.EXTRA_GAME_ID, item.getGameId());
        intent.putExtra(ActivationKeyActivity.EXTRA_TITLE, item.getTitle());
        intent.putExtra(ActivationKeyActivity.EXTRA_PLATFORM, item.getPlatform());
        intent.putExtra(ActivationKeyActivity.EXTRA_IMAGE, item.getImage());
        intent.putExtra(ActivationKeyActivity.EXTRA_ORDER_ID, item.getOrderId());
        startActivity(intent);
    }

    private void showLibraryItems(List<LibraryItem> items) {
        if (items.isEmpty()) {
            rvLibrary.setVisibility(View.GONE);
            stateContainer.setVisibility(View.VISIBLE);
            tvStateTitle.setText(R.string.library_empty_title);
            tvStateBody.setText(R.string.library_empty_body);
            btnStateAction.setText(R.string.retry);
            btnStateAction.setOnClickListener(v -> loadLibrary(true));
        } else {
            stateContainer.setVisibility(View.GONE);
            rvLibrary.setVisibility(View.VISIBLE);
            adapter.submitList(items);
        }
    }

    private void loadLibrary(boolean showSpinner) {
        if (!sessionStore.isLoggedIn()) {
            swipeRefresh.setRefreshing(false);
            progressBar.setVisibility(View.GONE);
            rvLibrary.setVisibility(View.GONE);
            stateContainer.setVisibility(View.VISIBLE);
            tvStateTitle.setText(R.string.library_guest_title);
            tvStateBody.setText(R.string.library_guest_body);
            btnStateAction.setText(R.string.action_login);
            btnStateAction.setOnClickListener(v ->
                    loginLauncher.launch(new Intent(requireContext(), LoginActivity.class)));
            return;
        }

        if (!serverConfigStore.isConfigured()) {
            swipeRefresh.setRefreshing(false);
            progressBar.setVisibility(View.GONE);
            rvLibrary.setVisibility(View.GONE);
            stateContainer.setVisibility(View.VISIBLE);
            tvStateTitle.setText(R.string.server_not_configured_title);
            tvStateBody.setText(R.string.server_not_configured_body);
            btnStateAction.setText(R.string.server_configure_action);
            btnStateAction.setOnClickListener(v ->
                    ServerConfigDialog.show(requireContext(), this::reloadFromServerChange));
            return;
        }

        stateContainer.setVisibility(View.GONE);
        if (showSpinner && !swipeRefresh.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        apiClient.getLibrary(sessionStore.getToken(), new ApiCallback<>() {
            @Override
            public void onSuccess(List<LibraryItem> result) {
                if (!isAdded() || getView() == null) {
                    return;
                }
                progressBar.setVisibility(View.GONE);
                swipeRefresh.setRefreshing(false);
                int syncUserId = sessionStore.getUserId();
                if (syncUserId <= 0) return;
                // Display only after ciphertext is safely persisted: no PIN/Activity race.
                LicenseSync.save(requireContext(), syncUserId, result, success -> {
                    if (!isAdded() || getView() == null || !sessionStore.isLoggedIn()
                            || sessionStore.getUserId() != syncUserId) return;
                    if (!success) {
                        rvLibrary.setVisibility(View.GONE);
                        stateContainer.setVisibility(View.VISIBLE);
                        tvStateTitle.setText(R.string.m10_cache_save_failed);
                        tvStateBody.setText("");
                        btnStateAction.setText(R.string.retry);
                        btnStateAction.setOnClickListener(v -> loadLibrary(true));
                        return;
                    }
                    showLibraryItems(result);
                });
            }

            @Override
            public void onError(ApiException error) {
                if (!isAdded() || getView() == null) {
                    return;
                }
                progressBar.setVisibility(View.GONE);
                swipeRefresh.setRefreshing(false);
                rvLibrary.setVisibility(View.GONE);
                stateContainer.setVisibility(View.VISIBLE);

                if (error.isUnauthorized()) {
                    sessionStore.clear();
                    tvStateTitle.setText(R.string.session_expired);
                    tvStateBody.setText(R.string.library_guest_body);
                    btnStateAction.setText(R.string.action_login);
                    btnStateAction.setOnClickListener(v ->
                            loginLauncher.launch(new Intent(requireContext(), LoginActivity.class)));
                } else {
                    // Last synced, locally encrypted licenses remain available without network.
                    int offlineUserId = sessionStore.getUserId();
                    if (offlineUserId > 0) {
                        LicenseSync.load(requireContext(), offlineUserId, items -> {
                            if (!isAdded() || getView() == null || !sessionStore.isLoggedIn()
                                    || sessionStore.getUserId() != offlineUserId) return;
                            if (items != null && !items.isEmpty()) {
                                stateContainer.setVisibility(View.GONE);
                                rvLibrary.setVisibility(View.VISIBLE);
                                adapter.submitList(items);
                                android.widget.Toast.makeText(requireContext(),
                                        getString(R.string.m10_offline_library),
                                        android.widget.Toast.LENGTH_SHORT).show();
                            } else {
                                tvStateTitle.setText(error.getMessage());
                                tvStateBody.setText("");
                                btnStateAction.setText(R.string.retry);
                                btnStateAction.setOnClickListener(v -> loadLibrary(true));
                            }
                        });
                    } else {
                        tvStateTitle.setText(error.getMessage());
                        tvStateBody.setText("");
                        btnStateAction.setText(R.string.retry);
                        btnStateAction.setOnClickListener(v -> loadLibrary(true));
                    }
                }
            }
        });
    }
}
