package com.earnzone.app.ui.tasks;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.TaskItem;
import com.earnzone.app.data.model.TaskSubmission;
import com.earnzone.app.databinding.ActivityTaskDetailBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.Map;
import java.util.UUID;

/**
 * Task detail screen with Start link, zero-permission Android Photo Picker for proof upload
 * to Firebase Storage, submitTask Cloud Function, one-attempt-per-task enforcement,
 * status display (Pending / Approved / Rejected with reason), and interstitial frequency cap.
 */
public class TaskDetailActivity extends BaseActivity {

    public static final String EXTRA_TASK = "extra_task";
    public static final String EXTRA_SUBMISSION = "extra_submission";

    private ActivityTaskDetailBinding binding;
    private TaskItem task;
    private TaskSubmission existingSubmission;
    private Uri selectedImageUri;

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    binding.ivProofPreview.setVisibility(View.VISIBLE);
                    Glide.with(this).load(uri).centerCrop().into(binding.ivProofPreview);
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTaskDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.taskDetailRoot);

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        task = (TaskItem) getIntent().getSerializableExtra(EXTRA_TASK);
        existingSubmission = (TaskSubmission) getIntent().getSerializableExtra(EXTRA_SUBMISSION);

        if (task == null) {
            finish();
            return;
        }

        bindTask();
        if (existingSubmission != null) {
            bindSubmission(existingSubmission);
        } else {
            checkExistingSubmission();
        }

        binding.btnStartTask.setOnClickListener(v -> {
            String url = task.getTargetUrl();
            if (!url.isEmpty()) {
                UiUtils.openUrl(this, url);
            } else {
                UiUtils.showSnack(binding.getRoot(), getString(R.string.error_cannot_open_link));
            }
        });

        binding.btnPickProof.setOnClickListener(v ->
                photoPickerLauncher.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));

        binding.btnSubmitProof.setOnClickListener(v -> uploadAndSubmitProof());
    }

    private void bindTask() {
        binding.tvDetailTitle.setText(task.title != null ? task.title : "");
        binding.tvDetailReward.setText("+" + UiUtils.formatCoinsWithLabel(this, task.getDisplayReward()));
        String desc = (task.instructions != null && !task.instructions.trim().isEmpty())
                ? task.instructions
                : (task.description != null ? task.description : "");
        binding.tvDetailDescription.setText(desc);
    }

    private void checkExistingSubmission() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || task.id == null) return;
        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_TASK_SUBMISSIONS)
                .whereEqualTo("uid", uid)
                .whereEqualTo("taskId", task.id)
                .limit(1)
                .get()
                .addOnSuccessListener(snap -> {
                    if (!snap.isEmpty()) {
                        DocumentSnapshot d = snap.getDocuments().get(0);
                        TaskSubmission sub = d.toObject(TaskSubmission.class);
                        if (sub != null) {
                            sub.id = d.getId();
                            existingSubmission = sub;
                            bindSubmission(sub);
                        }
                    }
                });
    }

    private void bindSubmission(TaskSubmission sub) {
        binding.cardSubmissionStatus.setVisibility(View.VISIBLE);
        // One attempt per task: lock submission card once submitted
        binding.cardProofUpload.setVisibility(View.GONE);

        String st = sub.status != null ? sub.status.toLowerCase() : "pending";
        if ("approved".equals(st)) {
            binding.cardSubmissionStatus.setCardBackgroundColor(ContextCompat.getColor(this, R.color.ez_success_bg));
            binding.tvSubmissionStatusTitle.setTextColor(ContextCompat.getColor(this, R.color.ez_success));
            binding.tvSubmissionStatusTitle.setText(R.string.task_status_approved_title);
            binding.tvSubmissionStatusDetail.setText(R.string.task_status_approved_desc);
        } else if ("rejected".equals(st)) {
            binding.cardSubmissionStatus.setCardBackgroundColor(ContextCompat.getColor(this, R.color.ez_error_bg));
            binding.tvSubmissionStatusTitle.setTextColor(ContextCompat.getColor(this, R.color.ez_error));
            binding.tvSubmissionStatusTitle.setText(R.string.task_status_rejected_title);
            String reason = sub.getReason();
            binding.tvSubmissionStatusDetail.setText(reason.isEmpty()
                    ? getString(R.string.task_status_rejected_default)
                    : getString(R.string.task_status_rejected_reason_format, reason));
        } else {
            binding.cardSubmissionStatus.setCardBackgroundColor(ContextCompat.getColor(this, R.color.ez_warning_bg));
            binding.tvSubmissionStatusTitle.setTextColor(ContextCompat.getColor(this, R.color.ez_warning));
            binding.tvSubmissionStatusTitle.setText(R.string.task_status_pending_title);
            binding.tvSubmissionStatusDetail.setText(R.string.task_status_pending_desc);
        }
    }

    private void uploadAndSubmitProof() {
        if (existingSubmission != null) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.task_already_submitted));
            return;
        }
        if (selectedImageUri == null) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_select_proof_image));
            return;
        }
        if (!NetworkUtil.isOnline(this)) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        setUploading(true);
        String filename = UUID.randomUUID().toString() + ".jpg";
        StorageReference ref = FirebaseStorage.getInstance().getReference()
                .child(FirebasePaths.STORAGE_TASK_PROOFS)
                .child(uid)
                .child(task.id != null ? task.id : "task")
                .child(filename);

        ref.putFile(selectedImageUri)
                .continueWithTask(uploadTask -> {
                    if (!uploadTask.isSuccessful() && uploadTask.getException() != null) {
                        throw uploadTask.getException();
                    }
                    return ref.getDownloadUrl();
                })
                .addOnSuccessListener(downloadUri -> {
                    String note = binding.etTaskNote.getText() != null
                            ? binding.etTaskNote.getText().toString().trim() : "";
                    getFunctionsClient().submitTask(task.id, downloadUri.toString(), note, new CloudFunctionsClient.Callback() {
                        @Override
                        public void onSuccess(@NonNull Map<String, Object> data) {
                            setUploading(false);
                            TaskSubmission submitted = new TaskSubmission();
                            submitted.taskId = task.id;
                            submitted.status = "pending";
                            submitted.proofUrl = downloadUri.toString();
                            existingSubmission = submitted;
                            bindSubmission(submitted);
                            UiUtils.showSnack(binding.getRoot(), getString(R.string.task_submit_success));

                            int everyN = getConfigManager().getAppSettings().interstitialEveryN;
                            getAdManager().maybeShowInterstitialAfterAction(TaskDetailActivity.this, everyN, null);
                        }

                        @Override
                        public void onError(@NonNull Exception e) {
                            setUploading(false);
                            UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(TaskDetailActivity.this, e));
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    setUploading(false);
                    UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(this, e));
                });
    }

    private void setUploading(boolean uploading) {
        binding.uploadProgress.setVisibility(uploading ? View.VISIBLE : View.GONE);
        binding.btnSubmitProof.setEnabled(!uploading);
        binding.btnPickProof.setEnabled(!uploading);
    }
}
