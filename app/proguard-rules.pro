# LitHub R8 Full-Mode ProGuard Rules

# Preserve generic signatures and annotations for Retrofit, Room, Hilt, and Kotlinx Serialization
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, RuntimeVisibleTypeAnnotations

# Kotlinx Serialization (Navigation 3 NavKeys, domain models, network DTOs)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.lithub.android.**$$serializer { *; }
-keepclassmembers class com.lithub.android.** {
    *** Companion;
}
-keepclasseswithmembers class com.lithub.android.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Navigation 3 @Serializable route keys and their sealed hierarchy
-keep class com.lithub.android.navigation.** { *; }

# Keep @Serializable classes across app modules (domain models, DTOs, NavKeys)
-keep @kotlinx.serialization.Serializable class com.lithub.android.** { *; }

# Retrofit service interfaces (R8 full mode)
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep class com.lithub.android.core.network.GitHubApiService { *; }
-keep interface com.lithub.android.core.network.** {
    @retrofit2.http.* <methods>;
}

# Hilt / Dagger (supplement consumer rules for R8 full mode)
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Room (supplement consumer rules for R8 full mode)
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# AndroidSVG + Coil 3 (R8 full mode: preserve enum names, CanvasLegacy reflection, and ServiceLoader targets)
-keep enum com.caverock.androidsvg.** { *; }
-keep class com.caverock.androidsvg.CanvasLegacy { *; }
-keep class coil3.svg.SvgDecoder$Factory { *; }
-keep class * implements coil3.util.DecoderServiceLoaderTarget { <init>(); }
-keep class * implements coil3.util.FetcherServiceLoaderTarget { <init>(); }

# dev.snipme:highlights (R8 full mode: preserve SyntaxLanguage enum names for Markdown code fence lookup)
-keep enum dev.snipme.highlights.model.SyntaxLanguage { *; }

# Strip debug/verbose/info logging in release builds
-assumenosideeffects class timber.log.Timber {
    public static void v(...);
    public static void d(...);
    public static void i(...);
}
-assumenosideeffects class timber.log.Timber$Forest {
    public void v(...);
    public void d(...);
    public void i(...);
}
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

# Suppress warnings from optional JVM-only annotations pulled by OkHttp/Retrofit
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-dontwarn kotlin.Unit
-dontwarn retrofit2.KotlinExtensions
-dontwarn retrofit2.KotlinExtensions$*
