package com.earnzone.app.ui.account;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.DeepLinkRouter;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.NotificationItem;
import com.earnzone.app.databinding.ActivityNotificationsBinding;
import com.earnzone.app.databinding.ItemNotificationBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.List;

/**
 * Notification History: newest first, paginated, icon by type, unread dot,
 * tap to mark read=true and open deepLink, Mark all as read, swipe to delete, empty/error states.
 */
public class NotificationsActivity extends BaseActivity {

    private static final int PAGE_SIZE = 20;

    private ActivityNotificationsBinding binding;
    private NotificationAdapter adapter;
    private DocumentSnapshot lastDoc;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityNotificationsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.notificationsRoot);

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnMarkAllRead.setOnClickListener(v -> markAllRead());
        binding.swipeRefresh.setOnRefreshListener(() -> loadNotifications(true));
        binding.notifError.btnRetry.setOnClickListener(v -> loadNotifications(true));
        binding.btnLoadMoreNotif.setOnClickListener(v -> loadNotifications(false));

        adapter = new NotificationAdapter();
        binding.rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        binding.rvNotifications.setAdapter(adapter);

        // Swipe to delete
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh, @NonNull RecyclerView.ViewHolder t) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int pos = viewHolder.getBindingAdapterPosition();
                if (pos >= 0 && pos < adapter.items.size()) {
                    NotificationItem removed = adapter.items.remove(pos);
                    adapter.notifyItemRemoved(pos);
                    deleteNotification(removed);
                    if (adapter.items.isEmpty()) showEmptyState();
                }
            }
        }).attachToRecyclerView(binding.rvNotifications);

        loadNotifications(true);
    }

    private void loadNotifications(boolean reset) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        if (reset) {
            lastDoc = null;
            if (!binding.swipeRefresh.isRefreshing()) {
                binding.notifShimmer.getRoot().setVisibility(View.VISIBLE);
                binding.rvNotifications.setVisibility(View.GONE);
                binding.notifEmpty.getRoot().setVisibility(View.GONE);
                binding.notifError.getRoot().setVisibility(View.GONE);
            }
        }

        Query q = FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_USERS).document(uid)
                .collection(FirebasePaths.SUB_NOTIFICATIONS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(PAGE_SIZE);
        if (!reset && lastDoc != null) {
            q = q.startAfter(lastDoc);
        }

        q.get().addOnSuccessListener(snap -> {
            binding.swipeRefresh.setRefreshing(false);
            binding.notifShimmer.getRoot().setVisibility(View.GONE);
            binding.notifError.getRoot().setVisibility(View.GONE);

            List<NotificationItem> list = new ArrayList<>();
            for (DocumentSnapshot d : snap.getDocuments()) {
                NotificationItem n = d.toObject(NotificationItem.class);
                if (n != null) {
                    n.id = d.getId();
                    list.add(n);
                }
            }
            if (!snap.isEmpty()) {
                lastDoc = snap.getDocuments().get(snap.size() - 1);
            }
            if (reset) {
                adapter.setItems(list);
            } else {
                adapter.appendItems(list);
            }
            binding.btnLoadMoreNotif.setVisibility(list.size() == PAGE_SIZE ? View.VISIBLE : View.GONE);

            if (adapter.getItemCount() == 0) {
                showEmptyState();
            } else {
                binding.notifEmpty.getRoot().setVisibility(View.GONE);
                binding.rvNotifications.setVisibility(View.VISIBLE);
            }
        }).addOnFailureListener(e -> {
            binding.swipeRefresh.setRefreshing(false);
            binding.notifShimmer.getRoot().setVisibility(View.GONE);
            binding.notifError.getRoot().setVisibility(View.VISIBLE);
            binding.notifError.tvErrorMessage.setText(NetworkUtil.friendlyError(this, e));
        });
    }

    private void showEmptyState() {
        binding.rvNotifications.setVisibility(View.GONE);
        binding.btnLoadMoreNotif.setVisibility(View.GONE);
        binding.notifEmpty.getRoot().setVisibility(View.VISIBLE);
        binding.notifEmpty.tvEmptyTitle.setText(R.string.empty_notifications_title);
        binding.notifEmpty.tvEmptySubtitle.setText(R.string.empty_notifications_sub);
    }

    private void markReadAndOpen(NotificationItem item, int position) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid != null && item.id != null && !item.read) {
            item.read = true;
            adapter.notifyItemChanged(position);
            // Data contract: app may update ONLY "read"
            FirebaseFirestore.getInstance()
                    .collection(FirebasePaths.COL_USERS).document(uid)
                    .collection(FirebasePaths.SUB_NOTIFICATIONS).document(item.id)
                    .update("read", true);
        }
        if (item.deepLink != null && !item.deepLink.trim().isEmpty()) {
            DeepLinkRouter.open(this, item.deepLink);
        }
    }

    private void markAllRead() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || adapter.items.isEmpty()) return;
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        WriteBatch batch = db.batch();
        int count = 0;
        for (NotificationItem item : adapter.items) {
            if (!item.read && item.id != null) {
                item.read = true;
                batch.update(
                        db.collection(FirebasePaths.COL_USERS).document(uid)
                                .collection(FirebasePaths.SUB_NOTIFICATIONS).document(item.id),
                        "read", true
                );
                count++;
            }
        }
        if (count > 0) {
            adapter.notifyDataSetChanged();
            batch.commit().addOnSuccessListener(v ->
                    UiUtils.showSnack(binding.getRoot(), getString(R.string.notif_marked_all_read)));
        }
    }

    private void deleteNotification(NotificationItem item) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || item.id == null) return;
        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_USERS).document(uid)
                .collection(FirebasePaths.SUB_NOTIFICATIONS).document(item.id)
                .delete();
    }

    private int iconForType(@Nullable String type) {
        if (type == null) return R.drawable.ic_bell;
        switch (type.toLowerCase()) {
            case "reward":
            case "rewards":
            case "spin":
            case "scratch":
            case "streak":
                return R.drawable.ic_coin;
            case "wallet":
            case "withdrawal":
                return R.drawable.ic_wallet;
            case "task":
            case "tasks":
                return R.drawable.ic_tasks;
            case "referral":
            case "referrals":
                return R.drawable.ic_share;
            case "support":
            case "ticket":
                return R.drawable.ic_support;
            default:
                return R.drawable.ic_bell;
        }
    }

    private class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.VH> {
        final List<NotificationItem> items = new ArrayList<>();

        void setItems(List<NotificationItem> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }

        void appendItems(List<NotificationItem> more) {
            int start = items.size();
            items.addAll(more);
            notifyItemRangeInserted(start, more.size());
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemNotificationBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            NotificationItem item = items.get(position);
            holder.b.ivNotifTypeIcon.setImageResource(iconForType(item.type));
            holder.b.tvNotifTitle.setText(item.title != null ? item.title : getString(R.string.app_name));
            holder.b.tvNotifBody.setText(item.body != null ? item.body : "");
            holder.b.tvNotifTime.setText(UiUtils.formatRelativeTime(item.createdAt));
            holder.b.viewUnreadDot.setVisibility(item.read ? View.GONE : View.VISIBLE);
            holder.b.getRoot().setOnClickListener(v -> markReadAndOpen(item, holder.getBindingAdapterPosition()));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final ItemNotificationBinding b;
            VH(ItemNotificationBinding b) {
                super(b.getRoot());
                this.b = b;
            }
        }
    }
}
