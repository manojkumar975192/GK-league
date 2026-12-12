# GK League Release Obfuscation & R8 Hardening Rules
# Keep Firestore data models and annotations intact while obfuscating application logic.

-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,AnnotationDefault

# Keep all Firestore @Keep / @IgnoreExtraProperties models in com.example.data
-keep @androidx.annotation.Keep class * { *; }
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * { *; }
-keepclassmembers class com.example.data.** {
    public <init>(...);
    public <fields>;
    public <methods>;
}

# Keep AndroidX Credentials & Google Sign-In reflection entry points
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Keep Firebase App Check & Firestore serialization internals
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.firebase.firestore.** { *; }

# Keep Google Mobile Ads mediation & callback classes
-keep public class com.google.android.gms.ads.** { public *; }

# Strip verbose and debug logging in release APKs to prevent leaking internal flow
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
