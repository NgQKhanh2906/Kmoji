# ProGuard / R8 baseline rules
-keepattributes *Annotation*, InnerClasses

# Strip verbose, debug, and info logs in Release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Kotlinx Serialization (R8 Full Mode)
-dontnote kotlinx.serialization.AnnotationsKt
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.kmoji.keyboard.**$$serializer { *; }
-keepclassmembers class com.kmoji.keyboard.** {
    *** Companion;
}
-keepclasseswithmembers class com.kmoji.keyboard.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.kmoji.keyboard.** { *; }

# WorkManager workers instantiated via reflection
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.kmoji.keyboard.features.catalog.PackDownloadWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Room Database, DAOs, and Entities
-keep class * extends androidx.room.RoomDatabase
-keep class com.kmoji.keyboard.data.local.KmojiDatabase { *; }
-keep class com.kmoji.keyboard.data.local.KmojiDatabase_Impl { *; }
-keep class com.kmoji.keyboard.data.local.dao.** { *; }
-keep class com.kmoji.keyboard.data.local.entity.** { *; }
-keep class com.kmoji.keyboard.**.*Dao { *; }
-keep class com.kmoji.keyboard.**.*Entity { *; }
-keep @androidx.room.Dao class * { *; }
-keep @androidx.room.Entity class * { *; }

# Android components declared in AndroidManifest.xml
-keep public class com.kmoji.keyboard.KmojiApplication { *; }
-keep public class com.kmoji.keyboard.MainActivity { *; }
-keep public class com.kmoji.keyboard.features.studio.StickerStudioActivity { *; }
-keep public class com.kmoji.keyboard.ime.KmojiStickerImeService { *; }
-keep public class com.kmoji.keyboard.data.local.KmojiFileProvider { *; }

# Coil 3 optional dependencies
-dontwarn coil3.**

# OkHttp / Okio optional dependencies
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**

# Google ML Kit / Play Services optional warnings
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.errorprone.annotations.**

# Kotlinx Serialization optional warnings
-dontwarn kotlinx.serialization.**
