# ==============================================================================
# EarnZone ProGuard / R8 Rules
# ==============================================================================

-keepattributes SourceFile,LineNumberTable
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses

# ------------------------------------------------------------------------------
# EarnZone Data Models (Firestore POJOs & Cloud Functions payloads)
# ------------------------------------------------------------------------------
-keep class com.earnzone.app.data.model.** { *; }
-keepclassmembers class com.earnzone.app.data.model.** {
    public <init>();
    public *;
}

# ------------------------------------------------------------------------------
# Firebase (Auth, Firestore, Storage, Functions, Messaging)
# ------------------------------------------------------------------------------
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.Exclude <fields>;
    @com.google.firebase.firestore.Exclude <methods>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.ServerTimestamp <methods>;
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.DocumentId <methods>;
}
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# ------------------------------------------------------------------------------
# Unity Ads Android SDK
# ------------------------------------------------------------------------------
-keepattributes *Annotation*
-keepattributes JavascriptInterface
-keep class com.unity3d.ads.** { *; }
-keep class com.unity3d.services.** { *; }
-keep class com.unity3d.scar.** { *; }
-dontwarn com.unity3d.**
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep public class com.unity3d.services.core.webview.bridge.WebViewBridgeInterface {
    public *;
}

# ------------------------------------------------------------------------------
# Glide
# ------------------------------------------------------------------------------
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class * extends com.bumptech.glide.module.AppGlideModule {
    <init>(...);
}
-keep public enum com.bumptech.glide.load.ImageHeaderParser$** {
    **[] $VALUES;
    public *;
}
-keep class com.bumptech.glide.load.data.ParcelFileDescriptorRewinder$InternalRewinder {
    *** rewind();
}

# ------------------------------------------------------------------------------
# Facebook Shimmer & ScratchView
# ------------------------------------------------------------------------------
-keep class com.facebook.shimmer.** { *; }
-keep class com.anupkumarpanwar.scratchview.** { *; }
-dontwarn com.anupkumarpanwar.scratchview.**

# ------------------------------------------------------------------------------
# Jetpack Credential Manager & Google Identity
# ------------------------------------------------------------------------------
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**
