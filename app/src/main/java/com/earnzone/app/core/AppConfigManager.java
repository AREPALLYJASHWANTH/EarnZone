package com.earnzone.app.core;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.earnzone.app.ads.UnityAdManager;
import com.earnzone.app.data.FirebasePaths;
import com.earnzone.app.data.model.AppSettings;
import com.earnzone.app.data.model.FeatureFlags;
import com.earnzone.app.data.model.UnitySettings;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

/**
 * Synchronizes settings/app, settings/features, and settings/unity from Firestore
 * and keeps UnityAdManager configured with remote placement IDs and testMode.
 */
public class AppConfigManager {

    private static final String TAG = "AppConfigManager";

    private final FirebaseFirestore db;
    private final UnityAdManager unityAdManager;

    private final MutableLiveData<AppSettings> appSettingsLive = new MutableLiveData<>(new AppSettings());
    private final MutableLiveData<FeatureFlags> featureFlagsLive = new MutableLiveData<>(new FeatureFlags());
    private final MutableLiveData<UnitySettings> unitySettingsLive = new MutableLiveData<>(new UnitySettings());

    private ListenerRegistration appReg;
    private ListenerRegistration featuresReg;
    private ListenerRegistration unityReg;

    public AppConfigManager(UnityAdManager unityAdManager) {
        this.db = FirebaseFirestore.getInstance();
        this.unityAdManager = unityAdManager;
    }

    public void startListening() {
        if (appReg == null) {
            appReg = db.collection(FirebasePaths.COL_SETTINGS).document(FirebasePaths.DOC_APP)
                    .addSnapshotListener((snap, e) -> {
                        if (e != null) {
                            Log.w(TAG, "settings/app listen error", e);
                            return;
                        }
                        if (snap != null && snap.exists()) {
                            AppSettings parsed = snap.toObject(AppSettings.class);
                            if (parsed != null) appSettingsLive.postValue(parsed);
                        }
                    });
        }
        if (featuresReg == null) {
            featuresReg = db.collection(FirebasePaths.COL_SETTINGS).document(FirebasePaths.DOC_FEATURES)
                    .addSnapshotListener((snap, e) -> {
                        if (e != null) {
                            Log.w(TAG, "settings/features listen error", e);
                            return;
                        }
                        if (snap != null && snap.exists()) {
                            FeatureFlags parsed = snap.toObject(FeatureFlags.class);
                            if (parsed != null) featureFlagsLive.postValue(parsed);
                        }
                    });
        }
        if (unityReg == null) {
            unityReg = db.collection(FirebasePaths.COL_SETTINGS).document(FirebasePaths.DOC_UNITY)
                    .addSnapshotListener((snap, e) -> {
                        if (e != null) {
                            Log.w(TAG, "settings/unity listen error", e);
                            unityAdManager.initialize(new UnitySettings());
                            return;
                        }
                        UnitySettings parsed = (snap != null && snap.exists())
                                ? snap.toObject(UnitySettings.class) : new UnitySettings();
                        if (parsed == null) parsed = new UnitySettings();
                        unitySettingsLive.postValue(parsed);
                        unityAdManager.initialize(parsed);
                    });
        }
    }

    public void fetchInitialConfig(Runnable onComplete) {
        Tasks.whenAllComplete(
                db.collection(FirebasePaths.COL_SETTINGS).document(FirebasePaths.DOC_APP).get(),
                db.collection(FirebasePaths.COL_SETTINGS).document(FirebasePaths.DOC_FEATURES).get(),
                db.collection(FirebasePaths.COL_SETTINGS).document(FirebasePaths.DOC_UNITY).get()
        ).addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult() != null && task.getResult().size() == 3) {
                try {
                    DocumentSnapshot appSnap = (DocumentSnapshot) task.getResult().get(0).getResult();
                    if (appSnap != null && appSnap.exists()) {
                        AppSettings s = appSnap.toObject(AppSettings.class);
                        if (s != null) appSettingsLive.setValue(s);
                    }
                } catch (Exception ignored) {}
                try {
                    DocumentSnapshot featSnap = (DocumentSnapshot) task.getResult().get(1).getResult();
                    if (featSnap != null && featSnap.exists()) {
                        FeatureFlags f = featSnap.toObject(FeatureFlags.class);
                        if (f != null) featureFlagsLive.setValue(f);
                    }
                } catch (Exception ignored) {}
                try {
                    DocumentSnapshot unitySnap = (DocumentSnapshot) task.getResult().get(2).getResult();
                    UnitySettings u = (unitySnap != null && unitySnap.exists())
                            ? unitySnap.toObject(UnitySettings.class) : new UnitySettings();
                    if (u == null) u = new UnitySettings();
                    unitySettingsLive.setValue(u);
                    unityAdManager.initialize(u);
                } catch (Exception ignored) {
                    unityAdManager.initialize(new UnitySettings());
                }
            } else {
                unityAdManager.initialize(new UnitySettings());
            }
            startListening();
            if (onComplete != null) onComplete.run();
        });
    }

    public LiveData<AppSettings> getAppSettingsLive() {
        return appSettingsLive;
    }

    public LiveData<FeatureFlags> getFeatureFlagsLive() {
        return featureFlagsLive;
    }

    public LiveData<UnitySettings> getUnitySettingsLive() {
        return unitySettingsLive;
    }

    public AppSettings getAppSettings() {
        AppSettings val = appSettingsLive.getValue();
        return val != null ? val : new AppSettings();
    }

    public FeatureFlags getFeatureFlags() {
        FeatureFlags val = featureFlagsLive.getValue();
        return val != null ? val : new FeatureFlags();
    }

    public UnitySettings getUnitySettings() {
        UnitySettings val = unitySettingsLive.getValue();
        return val != null ? val : new UnitySettings();
    }
}
