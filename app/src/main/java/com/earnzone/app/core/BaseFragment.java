package com.earnzone.app.core;

import androidx.fragment.app.Fragment;

import com.earnzone.app.EarnZoneApp;
import com.earnzone.app.ads.UnityAdManager;
import com.earnzone.app.data.CloudFunctionsClient;
import com.earnzone.app.data.UserRepository;

/**
 * Shared base Fragment exposing EarnZone singletons safely.
 */
public abstract class BaseFragment extends Fragment {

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
