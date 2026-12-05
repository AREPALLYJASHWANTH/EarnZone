package com.earnzone.app.ui.wallet;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.AppSettings;
import com.earnzone.app.data.model.UserProfile;
import com.earnzone.app.databinding.ActivityWithdrawBinding;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

/**
 * Withdrawal form checking all withdrawal rules clearly (minimum coins, account age,
 * completed tasks required, daily withdrawal limit, frozen status) and calling requestWithdrawal.
 */
public class WithdrawActivity extends BaseActivity {

    private ActivityWithdrawBinding binding;
    private int withdrawalsToday = 0;
    private boolean eligible = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityWithdrawBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.withdrawRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        AppSettings s = getConfigManager().getAppSettings();
        List<String> methods = (s.withdrawalMethods != null && !s.withdrawalMethods.isEmpty())
                ? s.withdrawalMethods
                : java.util.Arrays.asList("UPI", "Paytm", "Bank Transfer", "Gift Card");
        ArrayAdapter<String> methodAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, methods);
        binding.spinnerMethod.setAdapter(methodAdapter);

        binding.etWithdrawCoins.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updatePreview();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        binding.btnSubmitWithdraw.setOnClickListener(v -> submitWithdrawal());

        getUserRepository().getUserProfileLive().observe(this, this::evaluateEligibility);
        checkTodayWithdrawals();
    }

    private void checkTodayWithdrawals() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Timestamp startOfDay = new Timestamp(cal.getTime());

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_WITHDRAWALS)
                .whereEqualTo("uid", uid)
                .whereGreaterThanOrEqualTo("createdAt", startOfDay)
                .get()
                .addOnSuccessListener(snap -> {
                    withdrawalsToday = snap.size();
                    evaluateEligibility(getUserRepository().getCachedProfile());
                });
    }

    private void evaluateEligibility(@Nullable UserProfile profile) {
        if (profile == null) return;
        AppSettings s = getConfigManager().getAppSettings();
        double rate = s.coinsPerRupee > 0 ? s.coinsPerRupee : 100.0;
        binding.tvWithdrawBalance.setText(
                UiUtils.formatCoinsWithLabel(this, profile.coins)
                        + " (" + UiUtils.formatRupees(profile.coins / rate) + ")"
        );

        List<String> reasons = new ArrayList<>();
        if (!getConfigManager().getFeatureFlags().withdrawals) {
            reasons.add(getString(R.string.withdraw_block_disabled));
        }
        if (profile.isFrozen()) {
            reasons.add(getString(R.string.withdraw_block_frozen));
        }
        if (profile.coins < s.minWithdrawalCoins) {
            reasons.add(getString(R.string.withdraw_block_min_coins,
                    UiUtils.formatCoinsWithLabel(this, s.minWithdrawalCoins)));
        }
        if (s.minAccountAgeDays > 0 && profile.createdAt != null) {
            long ageDays = (System.currentTimeMillis() - profile.createdAt.toDate().getTime()) / (1000L * 60 * 60 * 24);
            if (ageDays < s.minAccountAgeDays) {
                reasons.add(getString(R.string.withdraw_block_account_age, ageDays, s.minAccountAgeDays));
            }
        }
        if (s.minTasksForWithdrawal > 0 && profile.completedTasksCount < s.minTasksForWithdrawal) {
            reasons.add(getString(R.string.withdraw_block_tasks,
                    profile.completedTasksCount, s.minTasksForWithdrawal));
        }
        if (s.dailyWithdrawalLimit > 0 && withdrawalsToday >= s.dailyWithdrawalLimit) {
            reasons.add(getString(R.string.withdraw_block_daily_limit, s.dailyWithdrawalLimit));
        }

        eligible = reasons.isEmpty();
        if (eligible) {
            binding.cardBlockReason.setVisibility(View.GONE);
        } else {
            binding.cardBlockReason.setVisibility(View.VISIBLE);
            StringBuilder sb = new StringBuilder();
            for (String r : reasons) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("• ").append(r);
            }
            binding.tvBlockReasons.setText(sb.toString());
        }
        binding.btnSubmitWithdraw.setEnabled(eligible);
    }

    private void updatePreview() {
        String raw = binding.etWithdrawCoins.getText() != null ? binding.etWithdrawCoins.getText().toString().trim() : "";
        long coins = 0;
        try {
            if (!raw.isEmpty()) coins = Long.parseLong(raw);
        } catch (NumberFormatException ignored) {}
        double rate = getConfigManager().getAppSettings().coinsPerRupee;
        if (rate <= 0) rate = 100.0;
        binding.tvWithdrawRupeePreview.setText(getString(
                R.string.withdraw_receive_preview_format,
                UiUtils.formatRupees(coins / rate)
        ));
    }

    private void submitWithdrawal() {
        if (!eligible) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.withdraw_blocked_title));
            return;
        }
        if (!NetworkUtil.isOnline(this)) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }

        String method = binding.spinnerMethod.getSelectedItem() != null
                ? binding.spinnerMethod.getSelectedItem().toString() : "UPI";
        String account = binding.etAccountDetails.getText() != null
                ? binding.etAccountDetails.getText().toString().trim() : "";
        String amountStr = binding.etWithdrawCoins.getText() != null
                ? binding.etWithdrawCoins.getText().toString().trim() : "";

        if (account.isEmpty()) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_enter_account_details));
            return;
        }
        long coins;
        try {
            coins = Long.parseLong(amountStr);
        } catch (NumberFormatException e) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_invalid_amount));
            return;
        }

        AppSettings s = getConfigManager().getAppSettings();
        UserProfile p = getUserRepository().getCachedProfile();
        if (coins < s.minWithdrawalCoins) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.withdraw_block_min_coins,
                    UiUtils.formatCoinsWithLabel(this, s.minWithdrawalCoins)));
            return;
        }
        if (p != null && coins > p.coins) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_insufficient_coins));
            return;
        }

        binding.withdrawProgress.setVisibility(View.VISIBLE);
        binding.btnSubmitWithdraw.setEnabled(false);

        getFunctionsClient().requestWithdrawal(method, account, coins, new CloudFunctionsClient.Callback() {
            @Override
            public void onSuccess(@NonNull Map<String, Object> data) {
                binding.withdrawProgress.setVisibility(View.GONE);
                UiUtils.showSnack(binding.getRoot(), getString(R.string.withdraw_request_submitted));
                finish();
            }

            @Override
            public void onError(@NonNull Exception e) {
                binding.withdrawProgress.setVisibility(View.GONE);
                binding.btnSubmitWithdraw.setEnabled(true);
                UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(WithdrawActivity.this, e));
            }
        });
    }
}
