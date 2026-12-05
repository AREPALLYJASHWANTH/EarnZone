package com.earnzone.app.ui.account;

import android.os.Bundle;

import androidx.annotation.Nullable;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.NotificationPrefs;
import com.earnzone.app.databinding.ActivityNotificationSettingsBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;

/**
 * Notification preferences screen reading and writing users/{uid}/settings/notifications.
 */
public class NotificationSettingsActivity extends BaseActivity {

    private ActivityNotificationSettingsBinding binding;
    private boolean bindingValues = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityNotificationSettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.notifSettingsRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        loadPrefs();

        binding.switchRewards.setOnCheckedChangeListener((b, c) -> savePrefs());
        binding.switchWallet.setOnCheckedChangeListener((b, c) -> savePrefs());
        binding.switchTasks.setOnCheckedChangeListener((b, c) -> savePrefs());
        binding.switchReferrals.setOnCheckedChangeListener((b, c) -> savePrefs());
        binding.switchAnnouncements.setOnCheckedChangeListener((b, c) -> savePrefs());
    }

    private void loadPrefs() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_USERS).document(uid)
                .collection(FirebasePaths.SUB_SETTINGS).document(FirebasePaths.DOC_NOTIFICATIONS)
                .get()
                .addOnSuccessListener(snap -> {
                    NotificationPrefs p = (snap != null && snap.exists())
                            ? snap.toObject(NotificationPrefs.class)
                            : new NotificationPrefs();
                    if (p == null) p = new NotificationPrefs();
                    bindingValues = true;
                    binding.switchRewards.setChecked(p.rewards);
                    binding.switchWallet.setChecked(p.wallet);
                    binding.switchTasks.setChecked(p.tasks);
                    binding.switchReferrals.setChecked(p.referrals);
                    binding.switchAnnouncements.setChecked(p.announcements);
                    bindingValues = false;
                })
                .addOnFailureListener(e ->
                        UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(this, e)));
    }

    private void savePrefs() {
        if (bindingValues) return;
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        Map<String, Object> map = new HashMap<>();
        map.put("rewards", binding.switchRewards.isChecked());
        map.put("wallet", binding.switchWallet.isChecked());
        map.put("tasks", binding.switchTasks.isChecked());
        map.put("referrals", binding.switchReferrals.isChecked());
        map.put("announcements", binding.switchAnnouncements.isChecked());

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_USERS).document(uid)
                .collection(FirebasePaths.SUB_SETTINGS).document(FirebasePaths.DOC_NOTIFICATIONS)
                .set(map, SetOptions.merge())
                .addOnFailureListener(e ->
                        UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(this, e)));
    }
}
