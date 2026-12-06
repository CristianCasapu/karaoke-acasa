# kotlinx.serialization: keep generated serializers
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class ro.cristiancasapu.karaoke.** { *** Companion; }
-keepclasseswithmembers class ro.cristiancasapu.karaoke.** { kotlinx.serialization.KSerializer serializer(...); }
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
