package com.earnzone.app.ui.main;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.DeepLinkRouter;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.model.FeatureFlags;
import com.earnzone.app.data.model.UserProfile;
import com.earnzone.app.databinding.ActivityMainBinding;
import com.earnzone.app.ui.account.NotificationsActivity;
import com.earnzone.app.ui.account.ProfileSettingsActivity;
import com.earnzone.app.ui.common.FullScreenNoticeDialog;
import com.earnzone.app.ui.compete.TournamentsFragment;
import com.earnzone.app.ui.earn.ScratchFragment;
import com.earnzone.app.ui.earn.SpinFragment;
import com.earnzone.app.ui.splash.LoginActivity;
import com.earnzone.app.ui.tasks.TasksActivity;
import com.earnzone.app.ui.wallet.WalletFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Main host Activity with 5-tab BottomNavigationView (Home, Spin, Scratch, Tournaments, Wallet)
 * and top bar displaying Profile, live Coin balance, Tasks shortcut, and Notifications bell with unread badge.
 */
public class MainActivity extends BaseActivity {

    public static final String EXTRA_INITIAL_TAB = "extra_initial_tab";
    public static final int TAB_HOME = 0;
    public static final int TAB_SPIN = 1;
    public static final int TAB_SCRATCH = 2;
    public static final int TAB_TOURNAMENTS = 3;
    public static final int TAB_WALLET = 4;

    private ActivityMainBinding binding;
    private boolean frozenDialogShown = false;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    getUserRepository().syncFcmTokenAndTopic();
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.mainRoot);

        getUserRepository().startObservingCurrentUser();
        getUserRepository().syncFcmTokenAndTopic();

        setupTopBar();
        setupBottomNav();
        observeUserAndConfig();
        maybeAskNotificationPermission();

        if (savedInstanceState == null) {
            int initialTab = getIntent().getIntExtra(EXTRA_INITIAL_TAB, TAB_HOME);
            selectTab(initialTab);
        }

        handleDeepLinkIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.hasExtra(EXTRA_INITIAL_TAB)) {
            selectTab(intent.getIntExtra(EXTRA_INITIAL_TAB, TAB_HOME));
        }
        handleDeepLinkIntent(intent);
    }

    private void handleDeepLinkIntent(@Nullable Intent intent) {
        if (intent == null) return;
        String deepLink = intent.getStringExtra("deepLink");
        if (deepLink != null && !deepLink.isEmpty()) {
            intent.removeExtra("deepLink");
            DeepLinkRouter.open(this, deepLink);
        }
    }

    private void setupTopBar() {
        binding.btnProfile.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileSettingsActivity.class)));
        binding.btnTopTasks.setOnClickListener(v ->
                startActivity(new Intent(this, TasksActivity.class)));
        binding.btnTopNotifications.setOnClickListener(v ->
                startActivity(new Intent(this, NotificationsActivity.class)));
        binding.pillCoinBalance.setOnClickListener(v -> selectTab(TAB_WALLET));
    }

    private void setupBottomNav() {
        binding.bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                replaceFragment(new HomeFragment());
                return true;
            } else if (id == R.id.nav_spin) {
                replaceFragment(new SpinFragment());
                return true;
            } else if (id == R.id.nav_scratch) {
                replaceFragment(new ScratchFragment());
                return true;
            } else if (id == R.id.nav_tournaments) {
                replaceFragment(new TournamentsFragment());
                return true;
            } else if (id == R.id.nav_wallet) {
                replaceFragment(new WalletFragment());
                return true;
            }
            return false;
        });
    }

    public void selectTab(int tabIndex) {
        int menuId;
        switch (tabIndex) {
            case TAB_SPIN: menuId = R.id.nav_spin; break;
            case TAB_SCRATCH: menuId = R.id.nav_scratch; break;
            case TAB_TOURNAMENTS: menuId = R.id.nav_tournaments; break;
            case TAB_WALLET: menuId = R.id.nav_wallet; break;
            default: menuId = R.id.nav_home; break;
        }
        binding.bottomNav.setSelectedItemId(menuId);
    }

    private void replaceFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    private void observeUserAndConfig() {
        getUserRepository().getUserProfileLive().observe(this, this::bindUser);

        getUserRepository().getUnreadNotificationsLive().observe(this, count -> {
            int unread = count != null ? count : 0;
            if (unread > 0) {
                binding.tvUnreadBadge.setVisibility(View.VISIBLE);
                binding.tvUnreadBadge.setText(unread > 99 ? "99+" : String.valueOf(unread));
            } else {
                binding.tvUnreadBadge.setVisibility(View.GONE);
            }
        });

        getConfigManager().getFeatureFlagsLive().observe(this, this::applyFeatureFlags);
    }

    private void bindUser(@Nullable UserProfile profile) {
        if (profile == null) return;
        binding.tvTopCoins.setText(UiUtils.formatCoins(profile.coins));

        if (profile.isBanned()) {
            FullScreenNoticeDialog.showBannedUser(this, profile.banReason, () ->
                    getUserRepository().removeDeviceTokenAndSignOut(() -> {
                        startActivity(new Intent(this, LoginActivity.class));
                        finishAffinity();
                    })
            );
            return;
        }

        if (profile.isFrozen()) {
            binding.bannerFrozen.setVisibility(View.VISIBLE);
            String msg = (profile.freezeReason != null && !profile.freezeReason.trim().isEmpty())
                    ? getString(R.string.frozen_reason_format, profile.freezeReason)
                    : getString(R.string.frozen_default_msg);
            binding.tvFrozenBanner.setText(msg);
            if (!frozenDialogShown) {
                frozenDialogShown = true;
                FullScreenNoticeDialog.showFrozenNotice(this, profile.freezeReason);
            }
        } else {
            binding.bannerFrozen.setVisibility(View.GONE);
        }
    }

    private void applyFeatureFlags(@Nullable FeatureFlags flags) {
        if (flags == null) return;
        binding.btnTopTasks.setVisibility(flags.tasks ? View.VISIBLE : View.GONE);
        binding.bottomNav.getMenu().findItem(R.id.nav_spin).setVisible(flags.spin);
        binding.bottomNav.getMenu().findItem(R.id.nav_scratch).setVisible(flags.scratch);
        binding.bottomNav.getMenu().findItem(R.id.nav_tournaments).setVisible(flags.tournaments);
        binding.bottomNav.getMenu().findItem(R.id.nav_wallet).setVisible(flags.wallet);
    }

    /**
     * Requests POST_NOTIFICATIONS on Android 13+ with a friendly explanation first.
     */
    private void maybeAskNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        if (getSessionManager().isNotificationPermissionPrompted()) return;
        getSessionManager().setNotificationPermissionPrompted(true);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.notif_permission_title)
                .setMessage(R.string.notif_permission_rationale)
                .setPositiveButton(R.string.action_allow, (d, w) ->
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS))
                .setNegativeButton(R.string.action_not_now, null)
                .show();
    }
}
