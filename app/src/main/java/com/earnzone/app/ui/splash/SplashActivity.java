package com.earnzone.app.ui.splash;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;

import com.earnzone.app.BuildConfig;
import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.AppSettings;
import com.earnzone.app.data.model.UserProfile;
import com.earnzone.app.databinding.ActivitySplashBinding;
import com.earnzone.app.ui.common.FullScreenNoticeDialog;
import com.earnzone.app.ui.main.MainActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

/**
 * Entry splash screen.
 * Fetches settings/app, settings/features, settings/unity; checks maintenance mode,
 * force update, onboarding, and user status (active/frozen/banned).
 */
public class SplashActivity extends BaseActivity {

    private ActivitySplashBinding binding;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.splashRoot);

        loadConfigAndRoute();
    }

    private void loadConfigAndRoute() {
        binding.tvStatus.setText(NetworkUtil.isOnline(this)
                ? R.string.splash_loading
                : R.string.splash_offline_loading);

        getConfigManager().fetchInitialConfig(() -> {
            if (isFinishing() || isDestroyed()) return;
            AppSettings settings = getConfigManager().getAppSettings();

            if (settings.maintenanceMode) {
                FullScreenNoticeDialog.showMaintenance(this, settings.maintenanceMessage);
                return;
            }
            if (BuildConfig.VERSION_CODE < settings.minAppVersionCode) {
                FullScreenNoticeDialog.showForceUpdate(this, settings.updateMessage, settings.updateUrl);
                return;
            }

            if (!getSessionManager().isOnboardingDone()) {
                startActivity(new Intent(this, OnboardingActivity.class));
                finish();
                return;
            }

            FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
            if (currentUser == null) {
                openLogin();
                return;
            }

            checkUserProfileAndProceed(currentUser.getUid());
        });
    }

    private void checkUserProfileAndProceed(String uid) {
        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_USERS)
                .document(uid)
                .get()
                .addOnSuccessListener(snap -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (snap == null || !snap.exists()) {
                        // Authenticated with Google but not yet registered via registerUser
                        openLogin();
                        return;
                    }
                    UserProfile profile = snap.toObject(UserProfile.class);
                    if (profile != null && profile.isBanned()) {
                        FullScreenNoticeDialog.showBannedUser(this, profile.banReason, () ->
                                getUserRepository().removeDeviceTokenAndSignOut(this::openLogin)
                        );
                        return;
                    }
                    getUserRepository().startObservingCurrentUser();
                    getUserRepository().syncFcmTokenAndTopic();

                    Intent intent = new Intent(this, MainActivity.class);
                    if (getIntent() != null && getIntent().hasExtra("deepLink")) {
                        intent.putExtra("deepLink", getIntent().getStringExtra("deepLink"));
                    }
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    // Offline fallback when cached user is signed in
                    getUserRepository().startObservingCurrentUser();
                    startActivity(new Intent(this, MainActivity.class));
                    finish();
                });
    }

    private void openLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}
