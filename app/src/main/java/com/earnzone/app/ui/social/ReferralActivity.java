package com.earnzone.app.ui.social;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.AppSettings;
import com.earnzone.app.data.model.ReferralItem;
import com.earnzone.app.data.model.UserProfile;
import com.earnzone.app.databinding.ActivityReferralBinding;
import com.earnzone.app.databinding.ItemLeaderboardRowBinding;
import com.earnzone.app.databinding.ItemReferralFriendBinding;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Referral screen featuring user's code, one-tap branded preview image sharing via FileProvider,
 * clear rule notice, invited friends status (pending/rewarded), and referral leaderboard.
 */
public class ReferralActivity extends BaseActivity {

    private ActivityReferralBinding binding;
    private FriendsAdapter friendsAdapter;
    private RefLeaderAdapter leaderAdapter;
    private String currentCode = "";
    private boolean showingLeaderboard = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityReferralBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.referralRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        friendsAdapter = new FriendsAdapter();
        leaderAdapter = new RefLeaderAdapter();
        binding.rvReferrals.setLayoutManager(new LinearLayoutManager(this));
        binding.rvReferrals.setAdapter(friendsAdapter);

        binding.tabReferrals.addTab(binding.tabReferrals.newTab().setText(R.string.tab_my_referrals));
        binding.tabReferrals.addTab(binding.tabReferrals.newTab().setText(R.string.tab_referral_leaderboard));
        binding.tabReferrals.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                showingLeaderboard = tab.getPosition() == 1;
                loadActiveTab();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });

        binding.btnCopyCode.setOnClickListener(v -> {
            if (!currentCode.isEmpty()) {
                UiUtils.copyToClipboard(this, "Referral Code", currentCode);
            }
        });
        binding.btnShareCard.setOnClickListener(v -> shareInviteWithPreviewImage());
        binding.refError.btnRetry.setOnClickListener(v -> loadActiveTab());

        getUserRepository().getUserProfileLive().observe(this, this::bindUser);
        getConfigManager().getAppSettingsLive().observe(this, this::bindSettings);

        loadActiveTab();
    }

    private void bindUser(@Nullable UserProfile p) {
        if (p == null) return;
        currentCode = p.referralCode != null ? p.referralCode : "";
        binding.tvReferralCode.setText(currentCode.isEmpty() ? "—" : currentCode);
    }

    private void bindSettings(@Nullable AppSettings s) {
        if (s == null) return;
        binding.tvReferralBonusHighlight.setText(getString(
                R.string.referral_bonus_highlight_format,
                UiUtils.formatCoinsWithLabel(this, s.referralBonusCoins)
        ));
        binding.tvReferralRuleNotice.setText(getString(
                R.string.referral_rule_message_format,
                s.referralMinFriendCoins,
                s.referralMinFriendTasks
        ));
    }

    private void shareInviteWithPreviewImage() {
        AppSettings s = getConfigManager().getAppSettings();
        String link = (s.shareBaseUrl != null ? s.shareBaseUrl : "https://earnzone.app/invite/") + currentCode;
        String shareText = getString(R.string.referral_share_message_format, currentCode, link);

        try {
            View card = binding.shareCardPreview;
            Bitmap bitmap = Bitmap.createBitmap(
                    Math.max(1, card.getWidth()),
                    Math.max(1, card.getHeight()),
                    Bitmap.Config.ARGB_8888
            );
            Canvas canvas = new Canvas(bitmap);
            card.draw(canvas);

            File dir = new File(getCacheDir(), "shared_images");
            if (!dir.exists()) dir.mkdirs();
            File imageFile = new File(dir, "earnzone_invite.png");
            try (FileOutputStream fos = new FileOutputStream(imageFile)) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos);
            }
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", imageFile);

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("image/png");
            shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
            shareIntent.putExtra(Intent.EXTRA_TEXT, shareText);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, getString(R.string.action_share_invite)));
        } catch (Exception e) {
            Intent textIntent = new Intent(Intent.ACTION_SEND);
            textIntent.setType("text/plain");
            textIntent.putExtra(Intent.EXTRA_TEXT, shareText);
            startActivity(Intent.createChooser(textIntent, getString(R.string.action_share_invite)));
        }
    }

    private void loadActiveTab() {
        binding.refShimmer.getRoot().setVisibility(View.VISIBLE);
        binding.rvReferrals.setVisibility(View.GONE);
        binding.refEmpty.getRoot().setVisibility(View.GONE);
        binding.refError.getRoot().setVisibility(View.GONE);

        if (showingLeaderboard) {
            binding.rvReferrals.setAdapter(leaderAdapter);
            loadLeaderboard();
        } else {
            binding.rvReferrals.setAdapter(friendsAdapter);
            loadFriends();
        }
    }

    private void loadFriends() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_REFERRALS)
                .whereEqualTo("referrerUid", uid)
                .get()
                .addOnSuccessListener(snap -> {
                    binding.refShimmer.getRoot().setVisibility(View.GONE);
                    List<ReferralItem> list = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        ReferralItem r = d.toObject(ReferralItem.class);
                        if (r != null) {
                            r.id = d.getId();
                            list.add(r);
                        }
                    }
                    if (list.isEmpty()) {
                        binding.refEmpty.getRoot().setVisibility(View.VISIBLE);
                        binding.refEmpty.tvEmptyTitle.setText(R.string.empty_referrals_title);
                        binding.refEmpty.tvEmptySubtitle.setText(R.string.empty_referrals_sub);
                    } else {
                        binding.rvReferrals.setVisibility(View.VISIBLE);
                        friendsAdapter.setItems(list);
                    }
                })
                .addOnFailureListener(e -> {
                    binding.refShimmer.getRoot().setVisibility(View.GONE);
                    binding.refError.getRoot().setVisibility(View.VISIBLE);
                    binding.refError.tvErrorMessage.setText(NetworkUtil.friendlyError(this, e));
                });
    }

    private void loadLeaderboard() {
        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_USERS)
                .orderBy("referralCount", Query.Direction.DESCENDING)
                .limit(15)
                .get()
                .addOnSuccessListener(snap -> {
                    binding.refShimmer.getRoot().setVisibility(View.GONE);
                    List<UserProfile> list = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        UserProfile u = d.toObject(UserProfile.class);
                        if (u != null && u.referralCount > 0) {
                            u.uid = d.getId();
                            list.add(u);
                        }
                    }
                    if (list.isEmpty()) {
                        binding.refEmpty.getRoot().setVisibility(View.VISIBLE);
                        binding.refEmpty.tvEmptyTitle.setText(R.string.empty_leaderboard_title);
                        binding.refEmpty.tvEmptySubtitle.setText(R.string.empty_leaderboard_sub);
                    } else {
                        binding.rvReferrals.setVisibility(View.VISIBLE);
                        leaderAdapter.setItems(list);
                    }
                })
                .addOnFailureListener(e -> {
                    binding.refShimmer.getRoot().setVisibility(View.GONE);
                    binding.refError.getRoot().setVisibility(View.VISIBLE);
                    binding.refError.tvErrorMessage.setText(NetworkUtil.friendlyError(this, e));
                });
    }

    private class FriendsAdapter extends RecyclerView.Adapter<FriendsAdapter.VH> {
        private final List<ReferralItem> items = new ArrayList<>();
        void setItems(List<ReferralItem> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemReferralFriendBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ReferralItem r = items.get(position);
            holder.b.tvFriendName.setText(r.getDisplayFriendName());
            holder.b.tvFriendDate.setText(UiUtils.formatDateTime(r.createdAt));
            boolean rewarded = "rewarded".equalsIgnoreCase(r.status);
            holder.b.tvFriendStatus.setText(rewarded ? R.string.status_rewarded : R.string.status_pending);
            holder.b.tvFriendStatus.setTextColor(ContextCompat.getColor(ReferralActivity.this,
                    rewarded ? R.color.ez_success : R.color.ez_warning));
        }
        @Override public int getItemCount() { return items.size(); }
        class VH extends RecyclerView.ViewHolder {
            final ItemReferralFriendBinding b;
            VH(ItemReferralFriendBinding b) { super(b.getRoot()); this.b = b; }
        }
    }

    private class RefLeaderAdapter extends RecyclerView.Adapter<RefLeaderAdapter.VH> {
        private final List<UserProfile> items = new ArrayList<>();
        void setItems(List<UserProfile> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemLeaderboardRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            UserProfile u = items.get(position);
            holder.b.tvRank.setText("#" + (position + 1));
            holder.b.tvLeaderName.setText(u.getDisplayName());
            holder.b.tvLeaderScore.setText(getString(R.string.referral_count_format, u.referralCount));
        }
        @Override public int getItemCount() { return items.size(); }
        class VH extends RecyclerView.ViewHolder {
            final ItemLeaderboardRowBinding b;
            VH(ItemLeaderboardRowBinding b) { super(b.getRoot()); this.b = b; }
        }
    }
}
