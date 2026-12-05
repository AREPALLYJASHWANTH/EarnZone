package com.earnzone.app.ui.tasks;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.earnzone.app.R;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.model.TaskItem;
import com.earnzone.app.data.model.TaskSubmission;
import com.earnzone.app.databinding.ItemTaskBinding;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * RecyclerView adapter displaying Featured tasks first followed by all active tasks,
 * with user submission status badges (Pending, Approved, Rejected).
 */
public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.VH> {

    public interface Listener {
        void onTaskClicked(TaskItem task, TaskSubmission submission);
    }

    private final List<TaskItem> tasks = new ArrayList<>();
    private final Map<String, TaskSubmission> submissionsByTaskId = new HashMap<>();
    private final Listener listener;

    public TaskAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setData(List<TaskItem> items, Map<String, TaskSubmission> subs) {
        tasks.clear();
        if (items != null) tasks.addAll(items);
        submissionsByTaskId.clear();
        if (subs != null) submissionsByTaskId.putAll(subs);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemTaskBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Context ctx = holder.b.getRoot().getContext();
        TaskItem item = tasks.get(position);
        TaskSubmission sub = submissionsByTaskId.get(item.id);

        holder.b.tvTaskTitle.setText(item.title != null ? item.title : "");
        holder.b.tvTaskDesc.setText(item.description != null ? item.description : "");
        holder.b.tvTaskReward.setText("+" + UiUtils.formatCoinsWithLabel(ctx, item.getDisplayReward()));
        holder.b.tvFeaturedTag.setVisibility(item.featured ? View.VISIBLE : View.GONE);

        if (item.iconUrl != null && !item.iconUrl.trim().isEmpty()) {
            Glide.with(holder.b.ivTaskIcon)
                    .load(item.iconUrl)
                    .circleCrop()
                    .placeholder(R.drawable.ic_tasks)
                    .into(holder.b.ivTaskIcon);
        } else {
            holder.b.ivTaskIcon.setImageResource(R.drawable.ic_tasks);
        }

        if (sub != null && sub.status != null) {
            holder.b.tvTaskStatus.setVisibility(View.VISIBLE);
            String st = sub.status.toLowerCase();
            if ("approved".equals(st)) {
                holder.b.tvTaskStatus.setText(R.string.status_approved);
                holder.b.tvTaskStatus.setTextColor(ContextCompat.getColor(ctx, R.color.ez_success));
            } else if ("rejected".equals(st)) {
                holder.b.tvTaskStatus.setText(R.string.status_rejected);
                holder.b.tvTaskStatus.setTextColor(ContextCompat.getColor(ctx, R.color.ez_error));
            } else {
                holder.b.tvTaskStatus.setText(R.string.status_pending);
                holder.b.tvTaskStatus.setTextColor(ContextCompat.getColor(ctx, R.color.ez_warning));
            }
        } else {
            holder.b.tvTaskStatus.setVisibility(View.GONE);
        }

        holder.b.getRoot().setOnClickListener(v -> {
            if (listener != null) listener.onTaskClicked(item, sub);
        });
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemTaskBinding b;
        VH(ItemTaskBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }
}
