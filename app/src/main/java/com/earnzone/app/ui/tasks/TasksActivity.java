package com.earnzone.app.ui.tasks;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.TaskItem;
import com.earnzone.app.data.model.TaskSubmission;
import com.earnzone.app.databinding.ActivityTasksBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tasks list screen showing Featured tasks at the top followed by all active tasks
 * alongside each user's submission status (Pending, Approved, Rejected).
 */
public class TasksActivity extends BaseActivity {

    private ActivityTasksBinding binding;
    private TaskAdapter adapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTasksBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.tasksRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.tasksError.btnRetry.setOnClickListener(v -> loadTasks());
        binding.swipeRefresh.setOnRefreshListener(this::loadTasks);

        adapter = new TaskAdapter((task, submission) -> {
            Intent i = new Intent(this, TaskDetailActivity.class);
            i.putExtra(TaskDetailActivity.EXTRA_TASK, task);
            if (submission != null) {
                i.putExtra(TaskDetailActivity.EXTRA_SUBMISSION, submission);
            }
            startActivity(i);
        });
        binding.rvTasks.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTasks.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTasks();
    }

    private void loadTasks() {
        if (!binding.swipeRefresh.isRefreshing()) {
            binding.tasksShimmer.getRoot().setVisibility(View.VISIBLE);
            binding.rvTasks.setVisibility(View.GONE);
            binding.tasksEmpty.getRoot().setVisibility(View.GONE);
            binding.tasksError.getRoot().setVisibility(View.GONE);
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String uid = FirebaseAuth.getInstance().getUid();

        db.collection(FirebasePaths.COL_TASKS).get()
                .addOnSuccessListener(taskSnap -> {
                    List<TaskItem> tasks = new ArrayList<>();
                    for (DocumentSnapshot d : taskSnap.getDocuments()) {
                        TaskItem t = d.toObject(TaskItem.class);
                        if (t != null && t.active) {
                            t.id = d.getId();
                            tasks.add(t);
                        }
                    }
                    // Featured tasks strictly at top, then order
                    Collections.sort(tasks, (a, b) -> {
                        if (a.featured != b.featured) return a.featured ? -1 : 1;
                        return Integer.compare(a.order, b.order);
                    });

                    if (uid == null) {
                        bindResults(tasks, new HashMap<>());
                        return;
                    }

                    db.collection(FirebasePaths.COL_TASK_SUBMISSIONS)
                            .whereEqualTo("uid", uid)
                            .get()
                            .addOnSuccessListener(subSnap -> {
                                Map<String, TaskSubmission> map = new HashMap<>();
                                for (DocumentSnapshot d : subSnap.getDocuments()) {
                                    TaskSubmission s = d.toObject(TaskSubmission.class);
                                    if (s != null && s.taskId != null) {
                                        s.id = d.getId();
                                        map.put(s.taskId, s);
                                    }
                                }
                                bindResults(tasks, map);
                            })
                            .addOnFailureListener(err -> bindResults(tasks, new HashMap<>()));
                })
                .addOnFailureListener(e -> {
                    binding.swipeRefresh.setRefreshing(false);
                    binding.tasksShimmer.getRoot().setVisibility(View.GONE);
                    binding.tasksError.getRoot().setVisibility(View.VISIBLE);
                    binding.tasksError.tvErrorMessage.setText(NetworkUtil.friendlyError(this, e));
                });
    }

    private void bindResults(List<TaskItem> tasks, Map<String, TaskSubmission> map) {
        binding.swipeRefresh.setRefreshing(false);
        binding.tasksShimmer.getRoot().setVisibility(View.GONE);
        binding.tasksError.getRoot().setVisibility(View.GONE);

        if (tasks.isEmpty()) {
            binding.rvTasks.setVisibility(View.GONE);
            binding.tasksEmpty.getRoot().setVisibility(View.VISIBLE);
            binding.tasksEmpty.tvEmptyTitle.setText(R.string.empty_tasks_title);
            binding.tasksEmpty.tvEmptySubtitle.setText(R.string.empty_tasks_sub);
        } else {
            binding.tasksEmpty.getRoot().setVisibility(View.GONE);
            binding.rvTasks.setVisibility(View.VISIBLE);
            adapter.setData(tasks, map);
        }
    }
}
