# Nexora X ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.nexora.x.core.** { *; }
-keep class com.nexora.x.database.** { *; }
-keep class com.nexora.x.updater.** { *; }
-keep class com.google.gson.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
