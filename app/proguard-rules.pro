# REXX (rex.agent) Release R8 / ProGuard Rules

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Kotlinx Serialization
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.rexx.agent.**$$serializer { *; }
-keepclassmembers class com.rexx.agent.** {
    *** Companion;
}
-keepclasseswithmembers class com.rexx.agent.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room Database
-keep class * extends androidx.room.RoomDatabase { *; }
-dontwarn androidx.room.paging.**

# Firebase / Crashlytics / Credential Manager
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# Accessibility & Notification Services (referenced from AndroidManifest)
-keep class com.rexx.agent.feature.automation.RexxAccessibilityService { *; }
-keep class com.rexx.agent.feature.automation.RexxNotificationListenerService { *; }
-keep class com.rexx.agent.feature.activation.WakeWordForegroundService { *; }
-keep class com.rexx.agent.feature.activation.FloatingButtonService { *; }
-keep class com.rexx.agent.feature.activation.BootResumeReceiver { *; }
