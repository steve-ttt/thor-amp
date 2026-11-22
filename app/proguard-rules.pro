# Thor-Amp ProGuard / R8 release rules
-keep class com.thoramp.data.** { *; }
-keep class com.thoramp.audio.** { *; }

# Keep Media3 service & audio processor reflection entrypoints
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
