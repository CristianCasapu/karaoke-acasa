# kotlinx.serialization: keep generated serializers
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class ro.cristiancasapu.karaoke.** { *** Companion; }
-keepclasseswithmembers class ro.cristiancasapu.karaoke.** { kotlinx.serialization.KSerializer serializer(...); }
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
# jaudiotagger: ID3 frame bodies are loaded by name (reflection); its desktop-only artwork classes are never used
# on Android (TagOptionSingleton.isAndroid = true), so their java.awt / javax.imageio / javax.swing refs are absent.
-keep class org.jaudiotagger.** { *; }
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn javax.swing.**
