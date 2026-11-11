# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.genshintracker.**$$serializer { *; }
-keepclassmembers class com.genshintracker.** { *** Companion; }
-keepclasseswithmembers class com.genshintracker.** { kotlinx.serialization.KSerializer serializer(...); }
-keep @kotlinx.serialization.Serializable class com.genshintracker.** { *; }

# Coil 3: mantener los nombres usados por ServiceLoader (descargador de red)
-keep class coil3.util.FetcherServiceLoaderTarget { *; }
-keep class coil3.util.DecoderServiceLoaderTarget { *; }
-keep class * implements coil3.util.FetcherServiceLoaderTarget { *; }
-keep class * implements coil3.util.DecoderServiceLoaderTarget { *; }
