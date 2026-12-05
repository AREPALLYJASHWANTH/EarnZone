package com.earnzone.app.ui.wallet;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.earnzone.app.R;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.model.TransactionItem;
import com.earnzone.app.databinding.ItemTransactionBinding;

import java.util.ArrayList;
import java.util.List;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.VH> {

    private final List<TransactionItem> items = new ArrayList<>();

    public void setItems(List<TransactionItem> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    public void appendItems(List<TransactionItem> more) {
        int start = items.size();
        items.addAll(more);
        notifyItemRangeInserted(start, more.size());
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemTransactionBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Context ctx = holder.b.getRoot().getContext();
        TransactionItem item = items.get(position);
        holder.b.tvTxTitle.setText(item.getDisplayTitle());
        holder.b.tvTxDate.setText(UiUtils.formatDateTime(item.createdAt));

        long signed = item.getSignedCoins();
        String prefix = signed >= 0 ? "+" : "";
        holder.b.tvTxAmount.setText(prefix + UiUtils.formatCoins(signed));
        holder.b.tvTxAmount.setTextColor(ContextCompat.getColor(ctx,
                signed >= 0 ? R.color.ez_success : R.color.ez_error));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemTransactionBinding b;
        VH(ItemTransactionBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
