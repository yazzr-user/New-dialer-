-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keep @kotlinx.serialization.Serializable class com.sonic.dialer2.** { *; }
-keepclassmembers class com.sonic.dialer2.telecom.** { *; }
