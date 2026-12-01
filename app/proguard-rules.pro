# Preserve line numbers and annotations for readable release crash reports
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Pixash Data Models, Navigation Routes & ViewModels
-keep class com.example.data.model.** { *; }
-keep class com.example.data.local.** { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.*Route* { *; }

# kotlinx.serialization (Navigation Compose type-safe routes & JSON models)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}

# Room Database & DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *
-keepclassmembers class * extends androidx.room.RoomDatabase {
    *;
}
-dontwarn androidx.room.paging.**

# Media3 / ExoPlayer & MediaSession
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keepclassmembers class * implements androidx.media3.common.Player$Listener {
    *;
}
-keepclassmembers class * extends androidx.media3.exoplayer.DefaultRenderersFactory {
    *;
}

# Haze Blur Library
-keep class dev.chrisbanes.haze.** { *; }
-dontwarn dev.chrisbanes.haze.**

# Coil Image Loading
-keep class coil.** { *; }
-dontwarn coil.**

# AndroidX Palette, Lifecycle & Navigation
-keep class androidx.palette.** { *; }
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# DataStore
-keepclassmembers class * extends androidx.datastore.** {
    *;
}

# LibVLC native compatibility playback engine (JNI callbacks & interfaces)
-keep class org.videolan.** { *; }
-keepclassmembers class org.videolan.** { *; }
-keepclasseswithmembers class org.videolan.** {
    native <methods>;
}
-dontwarn org.videolan.**

# Baseline Profile Installer
-keep class androidx.profileinstaller.** { *; }
-dontwarn androidx.profileinstaller.**

# TDLib (Telegram Database Library JNI callbacks & TdApi objects)
-keep class org.drinkless.tdlib.** { *; }
-keepclassmembers class org.drinkless.tdlib.** { *; }
-keepclasseswithmembers class org.drinkless.tdlib.** {
    native <methods>;
}
-keepclassmembers class * implements org.drinkless.tdlib.Client$ResultHandler { *; }
-keepclassmembers class * implements org.drinkless.tdlib.Client$ExceptionHandler { *; }
-keepclassmembers class * implements org.drinkless.tdlib.Client$LogMessageHandler { *; }
-dontwarn org.drinkless.tdlib.**
-keep class com.example.data.telegram.** { *; }
-keep class * implements androidx.media3.datasource.DataSource { *; }
-keep class * implements androidx.media3.datasource.DataSource$Factory { *; }

# WorkManager
-keep class * extends androidx.work.CoroutineWorker { *; }
-keep class * extends androidx.work.ListenableWorker { *; }
