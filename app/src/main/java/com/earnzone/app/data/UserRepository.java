package com.earnzone.app.data;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.earnzone.app.core.DeviceSecurityUtil;
import com.earnzone.app.core.SessionManager;
import com.earnzone.app.data.model.UserProfile;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.HashMap;
import java.util.Map;

/**
 * Observes live users/{uid} document and unread notification count, and manages
 * users/{uid}/devices/{deviceId} FCM token registration and cleanup.
 */
public class UserRepository {

    private static final String TAG = "UserRepository";

    private final Context appContext;
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final SessionManager sessionManager;

    private final MutableLiveData<UserProfile> userProfileLive = new MutableLiveData<>();
    private final MutableLiveData<Integer> unreadNotificationsLive = new MutableLiveData<>(0);

    private ListenerRegistration profileReg;
    private ListenerRegistration unreadReg;
    private String listeningUid;

    public UserRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.auth = FirebaseAuth.getInstance();
        this.db = FirebaseFirestore.getInstance();
        this.sessionManager = new SessionManager(appContext);
    }

    public void startObservingCurrentUser() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            stopObserving();
            return;
        }
        String uid = user.getUid();
        if (uid.equals(listeningUid) && profileReg != null) {
            return;
        }
        stopObserving();
        listeningUid = uid;

        profileReg = db.collection(FirebasePaths.COL_USERS).document(uid)
                .addSnapshotListener((snap, e) -> {
                    if (e != null) {
                        Log.w(TAG, "Profile listener failed", e);
                        return;
                    }
                    if (snap != null && snap.exists()) {
                        UserProfile profile = snap.toObject(UserProfile.class);
                        if (profile != null) {
                            profile.uid = snap.getId();
                            userProfileLive.postValue(profile);
                        }
                    } else {
                        userProfileLive.postValue(null);
                    }
                });

        unreadReg = db.collection(FirebasePaths.COL_USERS).document(uid)
                .collection(FirebasePaths.SUB_NOTIFICATIONS)
                .whereEqualTo("read", false)
                .addSnapshotListener((snap, e) -> {
                    if (e != null || snap == null) return;
                    unreadNotificationsLive.postValue(snap.size());
                });
    }

    public void stopObserving() {
        if (profileReg != null) {
            profileReg.remove();
            profileReg = null;
        }
        if (unreadReg != null) {
            unreadReg.remove();
            unreadReg = null;
        }
        listeningUid = null;
        userProfileLive.postValue(null);
        unreadNotificationsLive.postValue(0);
    }

    public LiveData<UserProfile> getUserProfileLive() {
        return userProfileLive;
    }

    @Nullable
    public UserProfile getCachedProfile() {
        return userProfileLive.getValue();
    }

    public LiveData<Integer> getUnreadNotificationsLive() {
        return unreadNotificationsLive;
    }

    /**
     * Fetches current FCM token, writes it to users/{uid}/devices/{deviceId}, and subscribes to "all".
     */
    public void syncFcmTokenAndTopic() {
        FirebaseMessaging.getInstance().subscribeToTopic(FirebasePaths.TOPIC_ALL);
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;

        FirebaseMessaging.getInstance().getToken()
                .addOnSuccessListener(token -> saveDeviceToken(user.getUid(), token))
                .addOnFailureListener(e -> Log.w(TAG, "Unable to fetch FCM token", e));
    }

    public void saveDeviceToken(String uid, String token) {
        if (uid == null || token == null || token.isEmpty()) return;
        sessionManager.saveFcmToken(token);
        String deviceId = DeviceSecurityUtil.getDeviceId(appContext);
        Map<String, Object> doc = new HashMap<>();
        doc.put("token", token);
        doc.put("platform", "android");
        doc.put("model", Build.MODEL);
        doc.put("updatedAt", Timestamp.now());

        db.collection(FirebasePaths.COL_USERS).document(uid)
                .collection(FirebasePaths.SUB_DEVICES).document(deviceId)
                .set(doc, SetOptions.merge())
                .addOnFailureListener(e -> Log.w(TAG, "Failed saving device token", e));
    }

    /**
     * Removes this device's FCM token from users/{uid}/devices/{deviceId} before sign-out.
     */
    public void removeDeviceTokenAndSignOut(Runnable onComplete) {
        FirebaseUser user = auth.getCurrentUser();
        String deviceId = DeviceSecurityUtil.getDeviceId(appContext);
        if (user != null) {
            db.collection(FirebasePaths.COL_USERS).document(user.getUid())
                    .collection(FirebasePaths.SUB_DEVICES).document(deviceId)
                    .delete()
                    .addOnCompleteListener(t -> finishSignOut(onComplete));
        } else {
            finishSignOut(onComplete);
        }
    }

    private void finishSignOut(Runnable onComplete) {
        stopObserving();
        auth.signOut();
        if (onComplete != null) onComplete.run();
    }
}
