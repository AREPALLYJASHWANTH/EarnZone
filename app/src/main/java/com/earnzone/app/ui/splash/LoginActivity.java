package com.earnzone.app.ui.splash;

import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.earnzone.app.R;
import com.earnzone.app.core.BaseActivity;
import com.earnzone.app.core.DeviceSecurityUtil;
import com.earnzone.app.core.NetworkUtil;
import com.earnzone.app.core.UiUtils;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.AppSettings;
import com.earnzone.app.data.model.UserProfile;
import com.earnzone.app.databinding.ActivityLoginBinding;
import com.earnzone.app.ui.common.FullScreenNoticeDialog;
import com.earnzone.app.ui.main.MainActivity;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;

/**
 * Handles Google Sign-In via Jetpack Credential Manager and first-time user registration
 * (18+ confirmation, Privacy Policy & Terms acceptance, optional referral code, deviceId -> registerUser).
 */
public class LoginActivity extends BaseActivity {

    private ActivityLoginBinding binding;
    private FirebaseAuth auth;
    private CredentialManager credentialManager;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarInsets(binding.loginRoot);

        auth = FirebaseAuth.getInstance();
        credentialManager = CredentialManager.create(this);

        if (DeviceSecurityUtil.isIntegrityWarningNeeded() && !getSessionManager().isRootNoticeShown()) {
            getSessionManager().setRootNoticeShown(true);
            FullScreenNoticeDialog.showDeviceIntegrityNotice(
                    this,
                    DeviceSecurityUtil.isEmulator(),
                    DeviceSecurityUtil.isRooted()
            );
        }

        binding.btnGoogleSignIn.setOnClickListener(v -> startGoogleSignIn());
        binding.btnCompleteRegistration.setOnClickListener(v -> submitRegistration());
        binding.btnSwitchAccount.setOnClickListener(v -> {
            auth.signOut();
            showSignInStep();
        });

        binding.btnViewPrivacy.setOnClickListener(v -> {
            AppSettings s = getConfigManager().getAppSettings();
            UiUtils.openUrl(this, s.privacyPolicyUrl);
        });
        binding.btnViewTerms.setOnClickListener(v -> {
            AppSettings s = getConfigManager().getAppSettings();
            UiUtils.openUrl(this, s.termsUrl);
        });

        // If Google sign-in completed earlier but registerUser wasn't completed yet
        FirebaseUser existing = auth.getCurrentUser();
        if (existing != null) {
            checkExistingUserDoc(existing);
        }
    }

    private void startGoogleSignIn() {
        if (!NetworkUtil.isOnline(this)) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }
        String webClientId = getString(R.string.default_web_client_id);
        setLoading(true);

        GetSignInWithGoogleOption googleOption = new GetSignInWithGoogleOption.Builder(webClientId)
                .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build();

        credentialManager.getCredentialAsync(
                this,
                request,
                new CancellationSignal(),
                ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        handleCredentialResponse(result.getCredential());
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        setLoading(false);
                        UiUtils.showSnack(binding.getRoot(), getString(R.string.error_google_signin_failed));
                    }
                }
        );
    }

    private void handleCredentialResponse(Credential credential) {
        if (credential instanceof CustomCredential
                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            try {
                GoogleIdTokenCredential googleCred = GoogleIdTokenCredential.createFrom(credential.getData());
                AuthCredential firebaseCred = GoogleAuthProvider.getCredential(googleCred.getIdToken(), null);
                auth.signInWithCredential(firebaseCred)
                        .addOnSuccessListener(authResult -> {
                            FirebaseUser user = authResult.getUser();
                            if (user != null) {
                                checkExistingUserDoc(user);
                            } else {
                                setLoading(false);
                                UiUtils.showSnack(binding.getRoot(), getString(R.string.error_google_signin_failed));
                            }
                        })
                        .addOnFailureListener(e -> {
                            setLoading(false);
                            UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(this, e));
                        });
            } catch (Exception e) {
                setLoading(false);
                UiUtils.showSnack(binding.getRoot(), getString(R.string.error_google_signin_failed));
            }
        } else {
            setLoading(false);
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_google_signin_failed));
        }
    }

    private void checkExistingUserDoc(FirebaseUser user) {
        setLoading(true);
        FirebaseFirestore.getInstance()
                .collection(FirebasePaths.COL_USERS)
                .document(user.getUid())
                .get()
                .addOnSuccessListener(snap -> {
                    setLoading(false);
                    if (snap != null && snap.exists()) {
                        UserProfile profile = snap.toObject(UserProfile.class);
                        if (profile != null && profile.isBanned()) {
                            FullScreenNoticeDialog.showBannedUser(this, profile.banReason, () -> {
                                getUserRepository().removeDeviceTokenAndSignOut(this::showSignInStep);
                            });
                            return;
                        }
                        enterMainApp();
                    } else {
                        showRegistrationStep(user);
                    }
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(this, e));
                });
    }

    private void showSignInStep() {
        binding.cardGoogleSignIn.setVisibility(View.VISIBLE);
        binding.cardRegisterConsent.setVisibility(View.GONE);
    }

    private void showRegistrationStep(FirebaseUser user) {
        binding.cardGoogleSignIn.setVisibility(View.GONE);
        binding.cardRegisterConsent.setVisibility(View.VISIBLE);
        String label = user.getEmail() != null ? user.getEmail() : user.getDisplayName();
        binding.tvSignedInAs.setText(getString(R.string.signed_in_as_format, label));
    }

    private void submitRegistration() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            showSignInStep();
            return;
        }
        if (!binding.cbAge18.isChecked()) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_confirm_age_18));
            return;
        }
        if (!binding.cbPolicies.isChecked()) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_accept_policies));
            return;
        }
        if (!NetworkUtil.isOnline(this)) {
            UiUtils.showSnack(binding.getRoot(), getString(R.string.error_offline));
            return;
        }

        String referral = binding.etReferralCode.getText() != null
                ? binding.etReferralCode.getText().toString().trim() : "";
        String deviceId = DeviceSecurityUtil.getDeviceId(this);
        String photoUrl = user.getPhotoUrl() != null ? user.getPhotoUrl().toString() : "";

        setLoading(true);
        getFunctionsClient().registerUser(
                user.getDisplayName(),
                user.getEmail(),
                photoUrl,
                deviceId,
                referral,
                getSessionManager().getLanguage(),
                new CloudFunctionsClient.Callback() {
                    @Override
                    public void onSuccess(@NonNull Map<String, Object> data) {
                        setLoading(false);
                        enterMainApp();
                    }

                    @Override
                    public void onError(@NonNull Exception e) {
                        setLoading(false);
                        UiUtils.showSnack(binding.getRoot(), NetworkUtil.friendlyError(LoginActivity.this, e));
                    }
                }
        );
    }

    private void enterMainApp() {
        getUserRepository().startObservingCurrentUser();
        getUserRepository().syncFcmTokenAndTopic();
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private void setLoading(boolean loading) {
        binding.loginProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnGoogleSignIn.setEnabled(!loading);
        binding.btnCompleteRegistration.setEnabled(!loading);
    }
}
