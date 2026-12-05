package com.earnzone.app.ui.wallet;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.earnzone.app.R;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.model.WithdrawalItem;
import com.earnzone.app.databinding.ItemWithdrawalBinding;

import java.util.ArrayList;
import java.util.List;

public class WithdrawalAdapter extends RecyclerView.Adapter<WithdrawalAdapter.VH> {

    private final List<WithdrawalItem> items = new ArrayList<>();
    private double coinsPerRupee = 100.0;

    public void setItems(List<WithdrawalItem> list, double coinsPerRupee) {
        this.coinsPerRupee = coinsPerRupee > 0 ? coinsPerRupee : 100.0;
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemWithdrawalBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Context ctx = holder.b.getRoot().getContext();
        WithdrawalItem item = items.get(position);
        holder.b.tvWdMethod.setText(item.method != null ? item.method : "Withdrawal");
        holder.b.tvWdAccount.setText(item.getDisplayAccount());
        holder.b.tvWdDate.setText(UiUtils.formatDateTime(item.createdAt));

        long c = item.getDisplayCoins();
        double inr = item.rupees > 0 ? item.rupees : (c / coinsPerRupee);
        holder.b.tvWdCoins.setText(UiUtils.formatCoinsWithLabel(ctx, c) + " (" + UiUtils.formatRupees(inr) + ")");

        String status = item.status != null ? item.status.toLowerCase() : "pending";
        if ("paid".equals(status) || "approved".equals(status) || "completed".equals(status)) {
            holder.b.tvWdStatus.setText(R.string.status_approved);
            holder.b.tvWdStatus.setTextColor(ContextCompat.getColor(ctx, R.color.ez_success));
        } else if ("rejected".equals(status)) {
            holder.b.tvWdStatus.setText(R.string.status_rejected);
            holder.b.tvWdStatus.setTextColor(ContextCompat.getColor(ctx, R.color.ez_error));
        } else {
            holder.b.tvWdStatus.setText(R.string.status_pending);
            holder.b.tvWdStatus.setTextColor(ContextCompat.getColor(ctx, R.color.ez_warning));
        }

        if (item.rejectionReason != null && !item.rejectionReason.trim().isEmpty()) {
            holder.b.tvWdReason.setVisibility(View.VISIBLE);
            holder.b.tvWdReason.setText(ctx.getString(R.string.withdrawal_reason_format, item.rejectionReason));
        } else {
            holder.b.tvWdReason.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemWithdrawalBinding b;
        VH(ItemWithdrawalBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
