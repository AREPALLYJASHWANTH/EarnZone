package com.earnzone.app.ui.social;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.TicketMessage;
import com.earnzone.app.databinding.ActivityTicketChatBinding;
import com.earnzone.app.databinding.ItemChatMessageBinding;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Real-time support ticket chat thread observing supportTickets/{ticketId}/messages
 * and sending user replies via addTicketMessage Cloud Function.
 */
public class TicketChatActivity extends BaseActivity {

    public static final String EXTRA_TICKET_ID = "extra_ticket_id";
    public static final String EXTRA_SUBJECT = "extra_subject";

    private ActivityTicketChatBinding binding;
    private String ticketId;
    private ChatAdapter adapter;
    private ListenerRegistration messagesReg;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTicketChatBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.chatRoot);

        ticketId = getIntent().getStringExtra(EXTRA_TICKET_ID);
        String subject = getIntent().getStringExtra(EXTRA_SUBJECT);
        if (ticketId == null || ticketId.isEmpty()) {
            finish();
            return;
        }
        binding.toolbar.setTitle(subject != null && !subject.isEmpty() ? subject : getString(R.string.support_chat_title));
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new ChatAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        binding.rvMessages.setLayoutManager(lm);
        binding.rvMessages.setAdapter(adapter);

        binding.btnSendReply.setOnClickListener(v -> sendReply());
        listenToMessages();
    }

    private void listenToMessages() {
        messagesReg = FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_SUPPORT_TICKETS)
                .document(ticketId)
                .collection(FirebasePaths.SUB_MESSAGES)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .addSnapshotListener((snap, e) -> {
                    if (e != null || snap == null) return;
                    List<TicketMessage> list = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        TicketMessage m = d.toObject(TicketMessage.class);
                        if (m != null) {
                            m.id = d.getId();
                            list.add(m);
                        }
                    }
                    adapter.setItems(list);
                    if (!list.isEmpty()) {
                        binding.rvMessages.scrollToPosition(list.size() - 1);
                    }
                });
    }

    private void sendReply() {
        String text = binding.etReplyMessage.getText() != null
                ? binding.etReplyMessage.getText().toString().trim() : "";
        if (text.isEmpty()) return;
        if (!NetworkUtil.isOnline(this)) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }
        binding.btnSendReply.setEnabled(false);
        getFunctionsClient().addTicketMessage(ticketId, text, null, new CloudFunctionsClient.Callback() {
            @Override
            public void onSuccess(@NonNull Map<String, Object> data) {
                binding.btnSendReply.setEnabled(true);
                binding.etReplyMessage.setText("");
            }

            @Override
            public void onError(@NonNull Exception e) {
                binding.btnSendReply.setEnabled(true);
                UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(TicketChatActivity.this, e));
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (messagesReg != null) {
            messagesReg.remove();
            messagesReg = null;
        }
    }

    private class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.VH> {
        private final List<TicketMessage> items = new ArrayList<>();
        void setItems(List<TicketMessage> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemChatMessageBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            TicketMessage m = items.get(position);
            boolean admin = m.isFromAdmin();
            holder.b.msgWrapper.setGravity(admin ? Gravity.START : Gravity.END);
            holder.b.cardBubble.setCardBackgroundColor(ContextCompat.getColor(
                    TicketChatActivity.this,
                    admin ? R.color.ez_surface : R.color.ez_primary_container
            ));
            holder.b.tvSenderLabel.setText(admin ? R.string.chat_sender_support : R.string.chat_sender_you);
            holder.b.tvSenderLabel.setTextColor(ContextCompat.getColor(
                    TicketChatActivity.this,
                    admin ? R.color.ez_gold_dark : R.color.ez_primary
            ));
            holder.b.tvMessageBody.setText(m.getBody());
            holder.b.tvMessageTime.setText(UiUtils.formatRelativeTime(m.createdAt));

            if (m.imageUrl != null && !m.imageUrl.trim().isEmpty()) {
                holder.b.ivMessageImage.setVisibility(View.VISIBLE);
                Glide.with(holder.b.ivMessageImage).load(m.imageUrl).centerCrop().into(holder.b.ivMessageImage);
            } else {
                holder.b.ivMessageImage.setVisibility(View.GONE);
            }
        }
        @Override public int getItemCount() { return items.size(); }
        class VH extends RecyclerView.ViewHolder {
            final ItemChatMessageBinding b;
            VH(ItemChatMessageBinding b) { super(b.getRoot()); this.b = b; }
        }
    }
}
