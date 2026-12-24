# DroidNux M1 ProGuard / R8 keep rules

# Keep kotlinx.serialization serializers generated for core/app diagnostic & audit models.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.droidnux.**$$serializer { *; }
-keepclassmembers class io.droidnux.** {
    *** Companion;
}
-keepclasseswithmembers class io.droidnux.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve JNI native bridge class & external methods for libdroidnux_pty.so.
-keep class io.droidnux.app.platform.pty.NativePtyBridge {
    native <methods>;
}

# Preserve WorkManager worker constructors instantiated reflectively by WorkerFactory.
-keep class io.droidnux.app.platform.WorkspaceIntegrityWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Preserve line numbers for redacted stacktrace/error-code diagnostics.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
