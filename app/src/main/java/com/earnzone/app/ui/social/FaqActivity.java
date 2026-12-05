package com.earnzone.app.ui.social;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.FaqItem;
import com.earnzone.app.databinding.ActivityFaqBinding;
import com.earnzone.app.databinding.ItemFaqBinding;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * FAQ and "How it works" screen reading Firestore faqs collection with expandable answers.
 */
public class FaqActivity extends BaseActivity {

    private ActivityFaqBinding binding;
    private FaqAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityFaqBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.faqRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.faqError.btnRetry.setOnClickListener(v -> loadFaqs());

        adapter = new FaqAdapter();
        binding.rvFaqs.setLayoutManager(new LinearLayoutManager(this));
        binding.rvFaqs.setAdapter(adapter);

        loadFaqs();
    }

    private void loadFaqs() {
        binding.faqShimmer.getRoot().setVisibility(View.VISIBLE);
        binding.rvFaqs.setVisibility(View.GONE);
        binding.faqEmpty.getRoot().setVisibility(View.GONE);
        binding.faqError.getRoot().setVisibility(View.GONE);

        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_FAQS)
                .get()
                .addOnSuccessListener(snap -> {
                    binding.faqShimmer.getRoot().setVisibility(View.GONE);
                    List<FaqItem> list = new ArrayList<>();
                    for (DocumentSnapshot d : snap.getDocuments()) {
                        FaqItem f = d.toObject(FaqItem.class);
                        if (f != null) {
                            f.id = d.getId();
                            list.add(f);
                        }
                    }
                    Collections.sort(list, (a, b) -> Integer.compare(a.order, b.order));
                    if (list.isEmpty()) {
                        binding.faqEmpty.getRoot().setVisibility(View.VISIBLE);
                        binding.faqEmpty.tvEmptyTitle.setText(R.string.empty_faqs_title);
                        binding.faqEmpty.tvEmptySubtitle.setText(R.string.empty_faqs_sub);
                    } else {
                        binding.rvFaqs.setVisibility(View.VISIBLE);
                        adapter.setItems(list);
                    }
                })
                .addOnFailureListener(e -> {
                    binding.faqShimmer.getRoot().setVisibility(View.GONE);
                    binding.faqError.getRoot().setVisibility(View.VISIBLE);
                    binding.faqError.tvErrorMessage.setText(NetworkUtil.friendlyError(this, e));
                });
    }

    private static class FaqAdapter extends RecyclerView.Adapter<FaqAdapter.VH> {
        private final List<FaqItem> items = new ArrayList<>();
        void setItems(List<FaqItem> list) {
            items.clear();
            items.addAll(list);
            notifyDataSetChanged();
        }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(ItemFaqBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }
        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            FaqItem item = items.get(position);
            holder.b.tvFaqQuestion.setText(item.question != null ? item.question : "");
            holder.b.tvFaqAnswer.setText(item.answer != null ? item.answer : "");
            holder.b.tvFaqAnswer.setVisibility(item.expanded ? View.VISIBLE : View.GONE);
            holder.b.getRoot().setOnClickListener(v -> {
                item.expanded = !item.expanded;
                notifyItemChanged(holder.getBindingAdapterPosition());
            });
        }
        @Override public int getItemCount() { return items.size(); }
        static class VH extends RecyclerView.ViewHolder {
            final ItemFaqBinding b;
            VH(ItemFaqBinding b) { super(b.getRoot()); this.b = b; }
        }
    }
}
