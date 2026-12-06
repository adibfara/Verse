-dontwarn **
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,AnnotationDefault

-keep class com.github.adibfara.verse.MainKt {
    public static void main(java.lang.String[]);
}

-keep,includedescriptorclasses class com.github.adibfara.verse.**$$serializer { *; }
-keepclassmembers class com.github.adibfara.verse.** {
    *** Companion;
}
-keepclasseswithmembers class com.github.adibfara.verse.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.github.adibfara.verse.** { *; }

-keep class kotlinx.serialization.** { *; }
-keep class kotlinx.coroutines.** { *; }
-keep class org.koin.** { *; }
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.Library { *; }
-keep class * implements com.sun.jna.Structure { *; }
-keep class * extends com.sun.jna.Structure { *; }
-keep class * implements com.sun.jna.Callback { *; }
-keep class com.github.adibfara.verse.DwmLibrary { *; }

-keep class org.jetbrains.skia.** { *; }
-keep class org.jetbrains.skiko.** { *; }
-keep class androidx.compose.** { *; }
-keep class androidx.lifecycle.** { *; }
