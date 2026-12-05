package com.simastore.ui;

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
import com.simastore.data.local.ServerConfigStore;
import com.simastore.data.local.SessionStore;
import com.simastore.data.model.Order;

import java.util.List;

public class OrdersFragment extends Fragment {
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView rvOrders;
    private ProgressBar progressBar;
    private LinearLayout stateContainer;
    private TextView tvStateTitle;
    private TextView tvStateBody;
    private MaterialButton btnStateAction;

    private OrderAdapter adapter;
    private ApiClient apiClient;
    private SessionStore sessionStore;
    private ServerConfigStore serverConfigStore;

    private final ActivityResultLauncher<Intent> loginLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> loadOrders(true));

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_orders, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        apiClient = new ApiClient(requireContext());
        sessionStore = new SessionStore(requireContext());
        serverConfigStore = new ServerConfigStore(requireContext());

        swipeRefresh = view.findViewById(R.id.swipeRefresh);
        rvOrders = view.findViewById(R.id.rvOrders);
        progressBar = view.findViewById(R.id.progressBar);
        stateContainer = view.findViewById(R.id.stateContainer);
        tvStateTitle = view.findViewById(R.id.tvStateTitle);
        tvStateBody = view.findViewById(R.id.tvStateBody);
        btnStateAction = view.findViewById(R.id.btnStateAction);

        adapter = new OrderAdapter();
        rvOrders.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvOrders.setAdapter(adapter);

        swipeRefresh.setColorSchemeResources(R.color.sima_blue);
        swipeRefresh.setOnRefreshListener(() -> loadOrders(false));

        loadOrders(true);
    }

    public void reloadFromServerChange() {
        if (isAdded() && getView() != null) {
            loadOrders(true);
        }
    }

    private void loadOrders(boolean showSpinner) {
        btnStateAction.setVisibility(View.VISIBLE);
        if (!sessionStore.isLoggedIn()) {
            swipeRefresh.setRefreshing(false);
            progressBar.setVisibility(View.GONE);
            rvOrders.setVisibility(View.GONE);
            stateContainer.setVisibility(View.VISIBLE);
            tvStateTitle.setText(R.string.orders_guest_title);
            tvStateBody.setText(R.string.orders_guest_body);
            btnStateAction.setText(R.string.action_login);
            btnStateAction.setOnClickListener(v ->
                    loginLauncher.launch(new Intent(requireContext(), LoginActivity.class)));
            return;
        }

        if (!serverConfigStore.isConfigured()) {
            swipeRefresh.setRefreshing(false);
            progressBar.setVisibility(View.GONE);
            rvOrders.setVisibility(View.GONE);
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

        apiClient.getOrders(sessionStore.getToken(), new ApiCallback<>() {
            @Override
            public void onSuccess(List<Order> result) {
                if (!isAdded() || getView() == null) {
                    return;
                }
                progressBar.setVisibility(View.GONE);
                swipeRefresh.setRefreshing(false);
                if (result.isEmpty()) {
                    rvOrders.setVisibility(View.GONE);
                    stateContainer.setVisibility(View.VISIBLE);
                    tvStateTitle.setText(R.string.orders_empty_title);
                    tvStateBody.setText(R.string.orders_empty_body);
                    btnStateAction.setText(R.string.retry);
                    btnStateAction.setOnClickListener(v -> loadOrders(true));
                } else {
                    stateContainer.setVisibility(View.GONE);
                    rvOrders.setVisibility(View.VISIBLE);
                    adapter.submitList(result);
                }
            }

            @Override
            public void onError(ApiException error) {
                if (!isAdded() || getView() == null) {
                    return;
                }
                progressBar.setVisibility(View.GONE);
                swipeRefresh.setRefreshing(false);
                rvOrders.setVisibility(View.GONE);
                stateContainer.setVisibility(View.VISIBLE);
                btnStateAction.setVisibility(View.VISIBLE);

                if (error.isUnauthorized()) {
                    sessionStore.clear();
                    tvStateTitle.setText(R.string.session_expired);
                    tvStateBody.setText(R.string.orders_guest_body);
                    btnStateAction.setText(R.string.action_login);
                    btnStateAction.setOnClickListener(v ->
                            loginLauncher.launch(new Intent(requireContext(), LoginActivity.class)));
                } else {
                    ApiErrorPresentation presentation =
                            ApiErrorPresentation.describe(requireContext(), error);
                    tvStateTitle.setText(presentation.title);
                    tvStateBody.setText(presentation.description);
                    if (presentation.action == ApiErrorPresentation.Action.OPEN_LAB) {
                        btnStateAction.setText(R.string.nav_lab);
                        btnStateAction.setOnClickListener(v ->
                                ((MainActivity) requireActivity()).showLabSettings());
                    } else if (presentation.action == ApiErrorPresentation.Action.NONE) {
                        btnStateAction.setVisibility(View.GONE);
                        btnStateAction.setOnClickListener(null);
                    } else {
                        btnStateAction.setText(R.string.retry);
                        btnStateAction.setOnClickListener(v -> loadOrders(true));
                    }
                }
            }
        });
    }
}
