# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to rules stored
# in /Users/.../build/tools/proguard/proguard-android.txt
# and can be overridden here.

# Keep Compose
-keep class androidx.compose.** { *; }

# Keep FileProvider and model
-keep class com.novafilemanager.model.** { *; }
