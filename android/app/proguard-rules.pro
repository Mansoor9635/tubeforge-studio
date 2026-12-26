# Keep Kotlinx Serialization generated classes
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class com.tubeforge.studio.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.tubeforge.studio.data.** { *; }

# Keep youtubedl-android and Jackson mapper classes
-keep class com.yausername.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
-dontwarn org.apache.commons.compress.**

# Keep OkHttp / Media3 / Haze
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class androidx.media3.** { *; }
-keep class dev.chrisbanes.haze.** { *; }
