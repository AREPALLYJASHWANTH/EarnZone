package com.earnzone.app.ui.wallet;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseFragment;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.AppSettings;
import com.earnzone.app.data.model.TransactionItem;
import com.earnzone.app.data.model.UserProfile;
import com.earnzone.app.data.model.WithdrawalItem;
import com.earnzone.app.databinding.FragmentWalletBinding;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

/**
 * Wallet screen displaying live Coin balance, Coins-to-Rupees calculator,
 * withdrawal rules, paginated Transaction History, and Withdrawal History.
 */
public class WalletFragment extends BaseFragment {

    private static final int PAGE_SIZE = 15;

    private FragmentWalletBinding binding;
    private TransactionAdapter transactionAdapter;
    private WithdrawalAdapter withdrawalAdapter;
    private DocumentSnapshot lastTxDoc;
    private boolean showingWithdrawals = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentWalletBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        transactionAdapter = new TransactionAdapter();
        withdrawalAdapter = new WithdrawalAdapter();
        binding.rvWalletList.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvWalletList.setAdapter(transactionAdapter);

        binding.tabWalletHistory.addTab(binding.tabWalletHistory.newTab().setText(R.string.tab_transactions));
        binding.tabWalletHistory.addTab(binding.tabWalletHistory.newTab().setText(R.string.tab_withdrawals));
        binding.tabWalletHistory.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                showingWithdrawals = tab.getPosition() == 1;
                loadActiveTab(true);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });

        binding.btnOpenWithdraw.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), WithdrawActivity.class)));

        binding.etCalcCoins.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateCalculator();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        binding.swipeRefresh.setOnRefreshListener(() -> loadActiveTab(true));
        binding.walletError.btnRetry.setOnClickListener(v -> loadActiveTab(true));
        binding.btnLoadMoreTx.setOnClickListener(v -> loadTransactions(false));

        getUserRepository().getUserProfileLive().observe(getViewLifecycleOwner(), this::bindUser);
        getConfigManager().getAppSettingsLive().observe(getViewLifecycleOwner(), this::bindSettings);

        loadActiveTab(true);
    }

    private void bindUser(@Nullable UserProfile profile) {
        if (binding == null || profile == null) return;
        AppSettings s = getConfigManager().getAppSettings();
        double rate = s.coinsPerRupee > 0 ? s.coinsPerRupee : 100.0;
        binding.tvWalletCoins.setText(UiUtils.formatCoinsWithLabel(requireContext(), profile.coins));
        binding.tvWalletRupees.setText("≈ " + UiUtils.formatRupees(profile.coins / rate));
    }

    private void bindSettings(@Nullable AppSettings s) {
        if (binding == null || s == null) return;
        double rate = s.coinsPerRupee > 0 ? s.coinsPerRupee : 100.0;
        binding.tvConversionRate.setText(getString(R.string.wallet_rate_format, (long) rate));
        binding.tvWithdrawalRulesSummary.setText(getString(
                R.string.withdrawal_rules_summary_format,
                UiUtils.formatCoinsWithLabel(requireContext(), s.minWithdrawalCoins),
                s.minAccountAgeDays,
                s.minTasksForWithdrawal,
                s.dailyWithdrawalLimit
        ));
        updateCalculator();
        bindUser(getUserRepository().getCachedProfile());
    }

    private void updateCalculator() {
        if (binding == null) return;
        String text = binding.etCalcCoins.getText() != null ? binding.etCalcCoins.getText().toString().trim() : "";
        long coins = 0;
        try {
            if (!text.isEmpty()) coins = Long.parseLong(text);
        } catch (NumberFormatException ignored) {}
        double rate = getConfigManager().getAppSettings().coinsPerRupee;
        if (rate <= 0) rate = 100.0;
        binding.tvCalcResult.setText("= " + UiUtils.formatRupees(coins / rate));
    }

    private void loadActiveTab(boolean reset) {
        if (showingWithdrawals) {
            binding.rvWalletList.setAdapter(withdrawalAdapter);
            binding.btnLoadMoreTx.setVisibility(View.GONE);
            loadWithdrawals();
        } else {
            binding.rvWalletList.setAdapter(transactionAdapter);
            loadTransactions(reset);
        }
    }

    private void loadTransactions(boolean reset) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || binding == null) return;

        if (reset) {
            lastTxDoc = null;
            if (!binding.swipeRefresh.isRefreshing()) {
                binding.walletShimmer.getRoot().setVisibility(View.VISIBLE);
                binding.rvWalletList.setVisibility(View.GONE);
                binding.walletEmpty.getRoot().setVisibility(View.GONE);
                binding.walletError.getRoot().setVisibility(View.GONE);
            }
        }

        Query q = FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_TRANSACTIONS)
                .whereEqualTo("uid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(PAGE_SIZE);
        if (!reset && lastTxDoc != null) {
            q = q.startAfter(lastTxDoc);
        }

        q.get().addOnSuccessListener(snap -> {
            if (binding == null) return;
            binding.swipeRefresh.setRefreshing(false);
            binding.walletShimmer.getRoot().setVisibility(View.GONE);
            binding.walletError.getRoot().setVisibility(View.GONE);

            List<TransactionItem> list = new ArrayList<>();
            for (DocumentSnapshot d : snap.getDocuments()) {
                TransactionItem item = d.toObject(TransactionItem.class);
                if (item != null) {
                    item.id = d.getId();
                    list.add(item);
                }
            }
            if (!snap.isEmpty()) {
                lastTxDoc = snap.getDocuments().get(snap.size() - 1);
            }
            if (reset) {
                transactionAdapter.setItems(list);
            } else {
                transactionAdapter.appendItems(list);
            }
            binding.btnLoadMoreTx.setVisibility(list.size() == PAGE_SIZE ? View.VISIBLE : View.GONE);

            if (transactionAdapter.getItemCount() == 0) {
                binding.rvWalletList.setVisibility(View.GONE);
                binding.walletEmpty.getRoot().setVisibility(View.VISIBLE);
                binding.walletEmpty.tvEmptyTitle.setText(R.string.empty_transactions_title);
                binding.walletEmpty.tvEmptySubtitle.setText(R.string.empty_transactions_sub);
            } else {
                binding.walletEmpty.getRoot().setVisibility(View.GONE);
                binding.rvWalletList.setVisibility(View.VISIBLE);
            }
        }).addOnFailureListener(e -> {
            if (binding == null) return;
            binding.swipeRefresh.setRefreshing(false);
            binding.walletShimmer.getRoot().setVisibility(View.GONE);
            binding.walletError.getRoot().setVisibility(View.VISIBLE);
            binding.walletError.tvErrorMessage.setText(NetworkUtil.friendlyError(requireContext(), e));
        });
    }

    private void loadWithdrawals() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || binding == null) return;
        if (!binding.swipeRefresh.isRefreshing()) {
            binding.walletShimmer.getRoot().setVisibility(View.VISIBLE);
            binding.rvWalletList.setVisibility(View.GONE);
            binding.walletEmpty.getRoot().setVisibility(View.GONE);
            binding.walletError.getRoot().setVisibility(View.GONE);
        }

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_WITHDRAWALS)
                .whereEqualTo("uid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .get()
                .addOnSuccessListener(snap -> {
                    if (binding == null) return;
                    binding.swipeRefresh.setRefreshing(false);
                    binding.walletShimmer.getRoot().setVisibility(View.GONE);
                    binding.walletError.getRoot().setVisibility(View.GONE);

                    List<WithdrawalItem> list = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        WithdrawalItem item = d.toObject(WithdrawalItem.class);
                        if (item != null) {
                            item.id = d.getId();
                            list.add(item);
                        }
                    }
                    withdrawalAdapter.setItems(list, getConfigManager().getAppSettings().coinsPerRupee);
                    if (list.isEmpty()) {
                        binding.rvWalletList.setVisibility(View.GONE);
                        binding.walletEmpty.getRoot().setVisibility(View.VISIBLE);
                        binding.walletEmpty.tvEmptyTitle.setText(R.string.empty_withdrawals_title);
                        binding.walletEmpty.tvEmptySubtitle.setText(R.string.empty_withdrawals_sub);
                    } else {
                        binding.walletEmpty.getRoot().setVisibility(View.GONE);
                        binding.rvWalletList.setVisibility(View.VISIBLE);
                    }
                })
                .addOnFailureListener(e -> {
                    if (binding == null) return;
                    binding.swipeRefresh.setRefreshing(false);
                    binding.walletShimmer.getRoot().setVisibility(View.GONE);
                    binding.walletError.getRoot().setVisibility(View.VISIBLE);
                    binding.walletError.tvErrorMessage.setText(NetworkUtil.friendlyError(requireContext(), e));
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
