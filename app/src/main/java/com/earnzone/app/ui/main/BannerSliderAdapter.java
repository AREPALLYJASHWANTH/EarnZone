package com.earnzone.app.ui.main;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.earnzone.app.R;
import com.earnzone.app.data.model.BannerItem;
import com.earnzone.app.databinding.ItemBannerSlideBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewPager2 adapter for Home auto-sliding banners.
 */
public class BannerSliderAdapter extends RecyclerView.Adapter<BannerSliderAdapter.VH> {

    public interface OnBannerClick {
        void onClick(BannerItem item);
    }

    private final List<BannerItem> items = new ArrayList<>();
    private final OnBannerClick listener;

    public BannerSliderAdapter(OnBannerClick listener) {
        this.listener = listener;
    }

    public void setItems(List<BannerItem> newItems) {
        items.clear();
        if (newItems != null) items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemBannerSlideBinding b = ItemBannerSlideBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new VH(b);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        BannerItem item = items.get(position);
        holder.b.tvBannerTitle.setText(item.title != null ? item.title : "");
        holder.b.tvBannerSubtitle.setText(item.subtitle != null ? item.subtitle : "");
        if (item.imageUrl != null && !item.imageUrl.trim().isEmpty()) {
            Glide.with(holder.b.ivBannerImage)
                    .load(item.imageUrl)
                    .centerCrop()
                    .placeholder(R.drawable.bg_card_emerald_gradient)
                    .into(holder.b.ivBannerImage);
        } else {
            holder.b.ivBannerImage.setImageResource(R.drawable.bg_card_emerald_gradient);
        }
        holder.b.getRoot().setOnClickListener(v -> {
            if (listener != null) listener.onClick(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemBannerSlideBinding b;
        VH(ItemBannerSlideBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
