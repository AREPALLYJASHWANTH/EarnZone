package com.earnzone.app.ui.account;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.LocaleHelper;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.model.AppSettings;
import com.earnzone.app.data.model.UserProfile;
import com.earnzone.app.databinding.ActivityProfileSettingsBinding;
import com.earnzone.app.ui.compete.LevelsAchievementsActivity;
import com.earnzone.app.ui.social.FaqActivity;
import com.earnzone.app.ui.social.ReferralActivity;
import com.earnzone.app.ui.social.SupportActivity;
import com.earnzone.app.ui.splash.LoginActivity;
import com.earnzone.app.ui.splash.SplashActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.Map;

/**
 * Profile & Settings screen: user info, Language (English, Hindi, Telugu), Dark Mode,
 * Notification Settings, Levels, Referral, Support, FAQ, Privacy Policy, Terms,
 * Delete Account (deleteMyAccount with confirmation), and Logout (clears FCM token).
 */
public class ProfileSettingsActivity extends BaseActivity {

    private ActivityProfileSettingsBinding binding;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProfileSettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.profileRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        binding.switchDarkMode.setChecked(getSessionManager().isDarkMode());
        binding.switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            getSessionManager().setDarkMode(isChecked);
            getApp().applySavedNightMode();
        });

        updateLanguageButtonLabel();
        binding.btnLanguage.setOnClickListener(v -> showLanguageDialog());
        binding.btnNotifSettings.setOnClickListener(v ->
                startActivity(new Intent(this, NotificationSettingsActivity.class)));
        binding.btnOpenLevels.setOnClickListener(v ->
                startActivity(new Intent(this, LevelsAchievementsActivity.class)));
        binding.btnOpenReferral.setOnClickListener(v ->
                startActivity(new Intent(this, ReferralActivity.class)));
        binding.btnOpenSupport.setOnClickListener(v ->
                startActivity(new Intent(this, SupportActivity.class)));
        binding.btnOpenFaq.setOnClickListener(v ->
                startActivity(new Intent(this, FaqActivity.class)));

        binding.btnPrivacyPolicy.setOnClickListener(v -> {
            AppSettings s = getConfigManager().getAppSettings();
            UiUtils.openUrl(this, s.privacyPolicyUrl);
        });
        binding.btnTerms.setOnClickListener(v -> {
            AppSettings s = getConfigManager().getAppSettings();
            UiUtils.openUrl(this, s.termsUrl);
        });

        binding.btnLogout.setOnClickListener(v -> confirmLogout());
        binding.btnDeleteAccount.setOnClickListener(v -> confirmDeleteAccount());

        getUserRepository().getUserProfileLive().observe(this, this::bindProfile);
    }

    private void bindProfile(@Nullable UserProfile p) {
        if (p == null) return;
        binding.tvProfileName.setText(p.getDisplayName());
        binding.tvProfileEmail.setText(p.email != null ? p.email : "");
        binding.tvProfileStats.setText(getString(
                R.string.profile_stats_format,
                p.level,
                UiUtils.formatCoinsWithLabel(this, p.totalEarned)
        ));
        if (p.photoUrl != null && !p.photoUrl.trim().isEmpty()) {
            Glide.with(this)
                    .load(p.photoUrl)
                    .circleCrop()
                    .placeholder(R.drawable.ic_profile)
                    .into(binding.ivUserAvatar);
        }
    }

    private void updateLanguageButtonLabel() {
        String code = getSessionManager().getLanguage();
        String name;
        if ("hi".equals(code)) name = "हिन्दी (Hindi)";
        else if ("te".equals(code)) name = "తెలుగు (Telugu)";
        else name = "English";
        binding.btnLanguage.setText(getString(R.string.setting_language_value_format, name));
    }

    private void showLanguageDialog() {
        final String[] labels = {"English", "हिन्दी (Hindi)", "తెలుగు (Telugu)"};
        final String[] codes = {"en", "hi", "te"};
        String cur = getSessionManager().getLanguage();
        int checked = 0;
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equals(cur)) checked = i;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.setting_language)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    String selected = codes[which];
                    getSessionManager().setLanguage(selected);
                    LocaleHelper.applyLocale(selected);
                    dialog.dismiss();
                    Intent restart = new Intent(this, SplashActivity.class);
                    restart.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(restart);
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.action_logout)
                .setMessage(R.string.logout_confirm_msg)
                .setPositiveButton(R.string.action_logout, (d, w) -> {
                    binding.profileProgress.setVisibility(View.VISIBLE);
                    getUserRepository().removeDeviceTokenAndSignOut(() -> {
                        Intent intent = new Intent(this, LoginActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                    });
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void confirmDeleteAccount() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_account_confirm_title)
                .setMessage(R.string.delete_account_confirm_msg)
                .setPositiveButton(R.string.action_delete_permanently, (d, w) -> executeDeleteAccount())
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void executeDeleteAccount() {
        if (!NetworkUtil.isOnline(this)) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }
        binding.profileProgress.setVisibility(View.VISIBLE);
        binding.btnDeleteAccount.setEnabled(false);

        getFunctionsClient().deleteMyAccount(new CloudFunctionsClient.Callback() {
            @Override
            public void onSuccess(@NonNull Map<String, Object> data) {
                getUserRepository().removeDeviceTokenAndSignOut(() -> {
                    Intent intent = new Intent(ProfileSettingsActivity.this, LoginActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                });
            }

            @Override
            public void onError(@NonNull Exception e) {
                binding.profileProgress.setVisibility(View.GONE);
                binding.btnDeleteAccount.setEnabled(true);
                UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(ProfileSettingsActivity.this, e));
            }
        });
    }
}
