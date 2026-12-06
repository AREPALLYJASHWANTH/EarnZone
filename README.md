# EarnZone — Android User App (Java & XML)

Native Android (Java 11, XML, Material 3, ViewBinding, `minSdk 24`, package `com.earnzone.app`) user client for the **EarnZone** rewards platform backed by Firebase Auth, Cloud Firestore, Cloud Storage, Callable Cloud Functions, FCM, and Unity Ads.

---

## 1. Firebase & `google-services.json` Setup

1. Your project's `google-services.json` is already placed at:
   ```text
   app/google-services.json
   ```
   If you switch Firebase projects, download the new `google-services.json` for package **`com.earnzone.app`** from the Firebase Console (**Project Settings → Your Apps → Android App**) and replace `app/google-services.json`.
2. Ensure the following Firebase services are enabled in your project:
   - **Authentication** → Google Sign-In enabled
   - **Cloud Firestore** → Deployed rules & indexes matching the EarnZone data contract
   - **Cloud Storage** → Rules permitting authenticated users to upload to `task_proofs/{uid}/**` and `support_attachments/{uid}/**`
   - **Cloud Functions** → All 13 callable functions deployed:
     `registerUser`, `claimDailyBonus`, `spinWheel`, `scratchCard`, `claimVideoReward`, `claimDoubleReward`, `submitTask`, `joinTournament`, `buyLuckyDrawTicket`, `requestWithdrawal`, `createSupportTicket`, `addTicketMessage`, `deleteMyAccount`
   - **Cloud Messaging (FCM)** → Enabled (no server keys or service-account JSON are ever placed in the Android app)

---

## 2. SHA-1 & SHA-256 Fingerprints for Google Sign-In

Google Sign-In via Jetpack Credential Manager requires both your **debug** and **release / Play App Signing** SHA-1 (and SHA-256) fingerprints registered in Firebase Console:

### Debug Keystore SHA-1
```bash
keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
```

### Release Keystore SHA-1
```bash
keytool -list -v -keystore /path/to/your-release-keystore.jks -alias your-key-alias
```

1. Open **Firebase Console → Project Settings → Your Android App (`com.earnzone.app`) → Add fingerprint**.
2. Add both Debug SHA-1/SHA-256 and your Release / Google Play App Signing SHA-1/SHA-256.
3. Re-download `google-services.json` and place it in `app/google-services.json`.

---

## 3. Unity Ads Setup

EarnZone uses **Unity Ads SDK exclusively** (`com.unity3d.ads:unity-ads`).

1. In Firestore, create/verify the document `settings/unity` with:
   ```json
   {
     "enabled": true,
     "gameId": "800429061",
     "bannerPlacementId": "BP_Banner_Android",
     "sliderPlacementId": "BP_Slider_Android",
     "interstitialPlacementId": "BP_Interstitial_Android",
     "rewardedPlacementId": "BP_Rewarded_Android",
     "testMode": true
   }
   ```
2. Switch `"testMode": false` in Firestore **before** publishing to Google Play.
3. Configure interstitial frequency cap in `settings/app`:
   - `interstitialEveryN` (e.g., `3` — app never shows two interstitials in a row)
   - `dailyDoubleRewardCap` (e.g., `5`)
4. **Ad Policy Compliance Built In:**
   - Users are never forced or encouraged to click ads.
   - All rewarded ads are explicitly labeled (*"Watch Rewarded Ad"*).
   - Failed ad loads retry automatically and display a friendly message.

---

## 4. Building APK & Release AAB

### Debug APK
```bash
gradle :app:assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

### Signed Release AAB (for Google Play)
1. Enable R8 minification in `app/build.gradle.kts` (`isMinifyEnabled = true`) when building for Play Store production — ProGuard rules for Firebase, Unity Ads, Glide, Shimmer, ScratchView, Credential Manager, and EarnZone models are pre-configured in `app/proguard-rules.pro`.
2. Provide your release keystore environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) and run:
```bash
gradle :app:bundleRelease
```
Output: `app/build/outputs/bundle/release/app-release.aab`

### Building APK Automatically in GitHub Actions
A workflow is configured at `.github/workflows/build-apk.yml`:
1. Push this project to GitHub (via **Push to GitHub** in AI Studio or `git push` to `main`/`master`).
2. Open your repository's **Actions → Build EarnZone APK** tab to run the workflow or view the automatic build.
3. Download **`EarnZone-debug-apk`** from the workflow run's **Artifacts** section.
### Publishing a Signed Release APK on GitHub Releases
A release workflow is configured at `.github/workflows/release-apk.yml`:
1. Generate a release upload keystore (if you do not have one yet) with alias `upload`:
   ```bash
   keytool -genkeypair -v -keystore my-upload-key.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
   base64 -w 0 my-upload-key.jks
   ```
   Also register its SHA-1/SHA-256 fingerprint in Firebase Console for Google Sign-In.
2. Add three secrets under **Repository Settings → Secrets and variables → Actions**:
   - `KEYSTORE_BASE64`: the base64 output of `my-upload-key.jks`
   - `STORE_PASSWORD`: keystore password
   - `KEY_PASSWORD`: key password
3. Trigger a GitHub Release either by pushing a version tag (`git tag v1.0.0 && git push origin v1.0.0`) or from **Actions → Release EarnZone APK → Run workflow**.
4. The signed `EarnZone-<tag>-release.apk`, `EarnZone-<tag>-release.aab`, and `SHA256SUMS.txt` will be published directly to your repository's **Releases** page.

---

## 5. Google Play Store Release Checklist

- [ ] **Privacy Policy URL**: Host a live, publicly accessible Privacy Policy explaining Google Sign-In, FCM push notifications, Unity Ads, Firestore data storage, and account deletion (`deleteMyAccount`), and set its URL in both Google Play Console and Firestore `settings/app.privacyPolicyUrl`.
- [ ] **Terms of Service URL**: Host your Terms of Service (including 18+ eligibility, Coin conversion rules, anti-abuse rules) and set `settings/app.termsUrl`.
- [ ] **Account Deletion URL**: Provide a web request link or note the in-app **Profile & Settings → Delete My Account** flow in Play Console's Data Safety section.
- [ ] **Data Safety Form**:
  - Declare collection of Name, Email, User ID, Device ID (anti-fraud), App Activity, and Crash/Diagnostics.
  - Declare Unity Ads SDK advertising ID & device identifiers for ad delivery.
  - Confirm all data is encrypted in transit (HTTPS/TLS) and users can request permanent deletion.
- [ ] **Permissions Compliance**:
  - Zero broad storage permissions (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES` are NOT used — task proofs and support screenshots use the zero-permission Android Photo Picker).
  - `POST_NOTIFICATIONS` is requested at runtime on Android 13+ with a clear rationale dialog.
- [ ] **Honest App Description & Metadata**:
  - Title ≤ 30 characters (`EarnZone`), no ALL CAPS, no emojis, no misleading claims like "Get Rich Quick" or "Guaranteed Daily Income".
  - Clearly describe that users collect virtual **Coins** via daily streaks, optional rewarded ads, tasks, and competitions, subject to transparent withdrawal rules (minimum Coins, account age, completed tasks, daily cap) and verification.
- [ ] **Production Checks**:
  - Set `settings/unity.testMode = false`.
  - Verify `settings/app.maintenanceMode = false` and `minAppVersionCode`.
  - Add Play App Signing SHA-1 to Firebase Console.
