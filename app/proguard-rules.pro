# =====================================================================
# Peraturan R8 / ProGuard untuk KlipSync (Release APK Minified)
# =====================================================================

# Kekalkan maklumat generik & kelas dalaman untuk Kotlin/Compose
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Kekalkan anotasi @Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Kekalkan semua kelas model & enum (digunakan oleh DraftStorageManager & PckPatchManager)
-keep class com.muzrc.klipsync.model.** { *; }
-keepclassmembers enum com.muzrc.klipsync.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# WAJIB: Kekalkan NativeCoreBridge & semua fungsi JNI Rust tanpa obfuscation
-keep class com.muzrc.klipsync.nativecore.NativeCoreBridge { *; }
-keep class com.muzrc.klipsync.nativecore.NativeCoreBridge$* { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Kekalkan komponen AndroidX Media3 (ExoPlayer, Transformer, Effect) yang diakses melalui refleksi
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.transformer.** { *; }
-keep class androidx.media3.effect.** { *; }
-keep class androidx.media3.common.** { *; }
-dontwarn androidx.media3.**

# Elakkan amaran binaan yang tidak berkaitan
-dontwarn kotlinx.coroutines.**
-dontwarn kotlin.**
