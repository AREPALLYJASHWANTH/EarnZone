package com.earnzone.app.core;

import android.content.Context;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.earnzone.app.EarnZoneApp;
import com.earnzone.app.ads.UnityAdManager;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.UserRepository;

/**
 * Shared base Activity providing locale wrapping, edge-to-edge inset handling,
 * and quick access to application singletons.
 */
public abstract class BaseActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
    }

    protected void applySystemBarInsets(android.view.View rootView) {
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return windowInsets;
        });
    }

    protected EarnZoneApp getApp() {
        return EarnZoneApp.getInstance();
    }

    protected AppConfigManager getConfigManager() {
        return getApp().getConfigManager();
    }

    protected UnityAdManager getAdManager() {
        return getApp().getUnityAdManager();
    }

    protected CloudFunctionsClient getFunctionsClient() {
        return getApp().getFunctionsClient();
    }

    protected UserRepository getUserRepository() {
        return getApp().getUserRepository();
    }

    protected SessionManager getSessionManager() {
        return getApp().getSessionManager();
    }
}
