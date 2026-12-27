# Miad R8 / ProGuard keep rules (v14.2.0+)
-keep class app.miad.countdown.MainActivity { *; }
-keep class app.miad.countdown.widget.** { *; }
-keep class app.miad.countdown.receiver.** { *; }
-keep class app.miad.countdown.service.** { *; }

# Keep enum names & values used in SharedPreferences, JSON backups, and MIAD-STYLE presets
-keepclassmembers enum app.miad.countdown.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep FileProvider and AndroidX resources referenced by reflection
-keep class androidx.core.content.FileProvider { *; }
-dontwarn com.google.android.gms.**
