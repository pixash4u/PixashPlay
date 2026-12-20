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

# Firebase, Firestore, Auth, Play Services & Credential Manager
-keep class com.example.online.** { *; }
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
}
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**
-keep class androidx.credentials.** { *; }
-dontwarn androidx.credentials.**
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.android.libraries.identity.googleid.**
-keep class io.grpc.** { *; }
-dontwarn io.grpc.**
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.protobuf.**

