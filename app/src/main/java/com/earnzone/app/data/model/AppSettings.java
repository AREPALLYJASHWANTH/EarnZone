package com.earnzone.app.data.model;

import com.google.firebase.firestore.IgnoreExtraProperties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Read-only mirror of settings/app document.
 */
@IgnoreExtraProperties
public class AppSettings {
    public boolean maintenanceMode = false;
    public String maintenanceMessage = "";
    public int minAppVersionCode = 1;
    public int latestVersionCode = 1;
    public String updateUrl = "";
    public String updateMessage = "";
    public int interstitialEveryN = 3;
    public int dailyDoubleRewardCap = 5;
    public double coinsPerRupee = 100.0;
    public long minWithdrawalCoins = 1000;
    public int minAccountAgeDays = 3;
    public int minTasksForWithdrawal = 2;
    public int dailyWithdrawalLimit = 1;
    public List<String> withdrawalMethods = new ArrayList<>(Arrays.asList("UPI", "Paytm", "Bank Transfer", "Gift Card"));
    public long referralMinFriendCoins = 200;
    public int referralMinFriendTasks = 2;
    public long referralBonusCoins = 100;
    public String privacyPolicyUrl = "https://earnzone.app/privacy";
    public String termsUrl = "https://earnzone.app/terms";
    public String shareBaseUrl = "https://earnzone.app/invite/";

    public AppSettings() {}
}
