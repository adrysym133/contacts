# ProGuard / R8 Rules for Daftar (phone.alidrisi.app)

# Preserve readable line numbers for crash debugging
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# Keep app entry points, Telecom InCallService, Activities, and BroadcastReceivers
-keep class phone.alidrisi.DaftarApplication { *; }
-keep class phone.alidrisi.MainActivity { *; }
-keep class phone.alidrisi.telecom.InCallActivity { *; }
-keep class phone.alidrisi.telecom.DaftarInCallService { *; }
-keep class phone.alidrisi.telecom.CallActionReceiver { *; }

# Keep Room entities, DAOs, and generated database classes
-keep class phone.alidrisi.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep enums used by DataStore / valueOf()
-keepclassmembers enum phone.alidrisi.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Kotlin coroutines & metadata safely
-keep class kotlin.Metadata { *; }
-dontwarn kotlinx.coroutines.**

# Keep DataStore Preferences & Protobuf internals
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Keep Coil image loader optional classes quiet
-dontwarn coil.**
-dontwarn okhttp3.**
-dontwarn okio.**

# Keep AndroidX / Telecom / Crypto safe
-dontwarn java.lang.invoke.**
-dontwarn android.security.keystore.**
-dontwarn javax.crypto.**
