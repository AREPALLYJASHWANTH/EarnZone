package com.earnzone.app.ui.social;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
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
import com.earnzone.app.data.model.SupportTicket;
import com.earnzone.app.databinding.ActivitySupportBinding;
import com.earnzone.app.databinding.ItemTicketBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Support screen allowing users to create a ticket (subject, message, optional screenshot
 * via zero-permission Photo Picker) using createSupportTicket, and open existing tickets.
 */
public class SupportActivity extends BaseActivity {

    private ActivitySupportBinding binding;
    private TicketAdapter adapter;
    private Uri screenshotUri;

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    screenshotUri = uri;
                    binding.ivTicketScreenshot.setVisibility(View.VISIBLE);
                    Glide.with(this).load(uri).centerCrop().into(binding.ivTicketScreenshot);
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySupportBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.supportRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.ticketsError.btnRetry.setOnClickListener(v -> loadTickets());

        adapter = new TicketAdapter();
        binding.rvTickets.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTickets.setAdapter(adapter);

        binding.btnAttachScreenshot.setOnClickListener(v ->
                photoPicker.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));

        binding.btnCreateTicket.setOnClickListener(v -> submitTicket());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTickets();
    }

    private void loadTickets() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        binding.ticketsShimmer.getRoot().setVisibility(View.VISIBLE);
        binding.rvTickets.setVisibility(View.GONE);
        binding.ticketsEmpty.getRoot().setVisibility(View.GONE);
        binding.ticketsError.getRoot().setVisibility(View.GONE);

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_SUPPORT_TICKETS)
                .whereEqualTo("uid", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(snap -> {
                    binding.ticketsShimmer.getRoot().setVisibility(View.GONE);
                    List<SupportTicket> list = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        SupportTicket t = d.toObject(SupportTicket.class);
                        if (t != null) {
                            t.id = d.getId();
                            list.add(t);
                        }
                    }
                    if (list.isEmpty()) {
                        binding.ticketsEmpty.getRoot().setVisibility(View.VISIBLE);
                        binding.ticketsEmpty.tvEmptyTitle.setText(R.string.empty_tickets_title);
                        binding.ticketsEmpty.tvEmptySubtitle.setText(R.string.empty_tickets_sub);
                    } else {
                        binding.rvTickets.setVisibility(View.VISIBLE);
                        adapter.setItems(list);
                    }
                })
                .addOnFailureListener(e -> {
                    binding.ticketsShimmer.getRoot().setVisibility(View.GONE);
                    binding.ticketsError.getRoot().setVisibility(View.VISIBLE);
                    binding.ticketsError.tvErrorMessage.setText(NetworkUtil.friendlyError(this, e));
                });
    }

    private void submitTicket() {
        String subject = binding.etTicketSubject.getText() != null
                ? binding.etTicketSubject.getText().toString().trim() : "";
        String message = binding.etTicketMessage.getText() != null
                ? binding.etTicketMessage.getText().toString().trim() : "";

        if (subject.isEmpty() || message.isEmpty()) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_fill_ticket_fields));
            return;
        }
        if (!NetworkUtil.isOnline(this)) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }

        setBusy(true);
        if (screenshotUri != null) {
            String uid = FirebaseAuth.getInstance().getUid();
            StorageReference ref = FirebaseStorage.getInstance().getReference()
                    .child(FirebasePaths.STORAGE_SUPPORT_ATTACHMENTS)
                    .child(uid != null ? uid : "user")
                    .child(UUID.randomUUID().toString() + ".jpg");
            ref.putFile(screenshotUri)
                    .continueWithTask(t -> {
                        if (!t.isSuccessful() && t.getException() != null) throw t.getException();
                        return ref.getDownloadUrl();
                    })
                    .addOnSuccessListener(uri -> callCreateTicket(subject, message, uri.toString()))
                    .addOnFailureListener(e -> {
                        setBusy(false);
                        UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(this, e));
                    });
        } else {
            callCreateTicket(subject, message, null);
        }
    }

    private void callCreateTicket(String subject, String message, @Nullable String attachmentUrl) {
        getFunctionsClient().createSupportTicket(subject, message, attachmentUrl, new CloudFunctionsClient.Callback() {
            @Override
            public void onSuccess(@NonNull Map<String, Object> data) {
                setBusy(false);
                binding.etTicketSubject.setText("");
                binding.etTicketMessage.setText("");
                screenshotUri = null;
                binding.ivTicketScreenshot.setVisibility(View.GONE);
                UiUtils.showSnack(binding.getRoot(), getString(R.string.support_ticket_created));
                loadTickets();
            }

            @Override
            public void onError(@NonNull Exception e) {
                setBusy(false);
                UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(SupportActivity.this, e));
            }
        });
    }

    private void setBusy(boolean busy) {
        binding.supportProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.btnCreateTicket.setEnabled(!busy);
        binding.btnAttachScreenshot.setEnabled(!busy);
    }

    private class TicketAdapter extends RecyclerView.Adapter<TicketAdapter.VH> {
        private final List<SupportTicket> items = new ArrayList<>();
        void setItems(List<SupportTicket> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemTicketBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            SupportTicket t = items.get(position);
            holder.b.tvTicketSubject.setText(t.subject != null ? t.subject : getString(R.string.support_title));
            holder.b.tvTicketDate.setText(UiUtils.formatDateTime(t.updatedAt != null ? t.updatedAt : t.createdAt));
            String st = t.status != null ? t.status.toLowerCase() : "open";
            boolean closed = "closed".equals(st) || "resolved".equals(st);
            holder.b.tvTicketStatus.setText(closed ? R.string.status_closed : R.string.status_open);
            holder.b.tvTicketStatus.setTextColor(ContextCompat.getColor(SupportActivity.this,
                    closed ? R.color.ez_on_surface_variant : R.color.ez_primary));
            holder.b.getRoot().setOnClickListener(v -> {
                Intent i = new Intent(SupportActivity.this, TicketChatActivity.class);
                i.putExtra(TicketChatActivity.EXTRA_TICKET_ID, t.id);
                i.putExtra(TicketChatActivity.EXTRA_SUBJECT, t.subject);
                startActivity(i);
            });
        }
        @Override public int getItemCount() { return items.size(); }
        class VH extends RecyclerView.ViewHolder {
            final ItemTicketBinding b;
            VH(ItemTicketBinding b) { super(b.getRoot()); this.b = b; }
        }
    }
}
