package com.earnzone.app;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import com.earnzone.app.ads.UnityAdManager;
import com.earnzone.app.core.AppConfigManager;
import com.earnzone.app.core.LocaleHelper;
import com.earnzone.app.core.SessionManager;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.UserRepository;
import com.earnzone.app.fcm.NotificationChannelHelper;
import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;

/**
 * EarnZone Application class.
 * Initializes Firebase, offline Firestore persistence, notification channels,
 * saved theme/locale, AppConfigManager, and Unity Ads SDK.
 */
public class EarnZoneApp extends Application {

    private static EarnZoneApp instance;

    private SessionManager sessionManager;
    private UnityAdManager unityAdManager;
    private AppConfigManager configManager;
    private CloudFunctionsClient functionsClient;
    private UserRepository userRepository;

    public static EarnZoneApp getInstance() {
        return instance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;

        FirebaseApp.initializeApp(this);
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.setFirestoreSettings(new FirebaseFirestoreSettings.Builder().build());

        sessionManager = new SessionManager(this);
        applySavedNightMode();
        LocaleHelper.applySavedLocale(this);
        NotificationChannelHelper.createAllChannels(this);

        unityAdManager = new UnityAdManager(this);
        configManager = new AppConfigManager(unityAdManager);
        functionsClient = new CloudFunctionsClient();
        userRepository = new UserRepository(this);

        // Start syncing settings/app, settings/features, settings/unity and initialize Unity Ads
        configManager.startListening();
    }

    public void applySavedNightMode() {
        int mode = sessionManager.isDarkMode()
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO;
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    public SessionManager getSessionManager() {
        return sessionManager;
    }

    public UnityAdManager getUnityAdManager() {
        return unityAdManager;
    }

    public AppConfigManager getConfigManager() {
        return configManager;
    }

    public CloudFunctionsClient getFunctionsClient() {
        return functionsClient;
    }

    public UserRepository getUserRepository() {
        return userRepository;
    }
}
