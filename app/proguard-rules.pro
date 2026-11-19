# NewPipeExtractor + Rhino (JS interpreter untuk decipher YouTube)
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-keep class com.grack.nanojson.** { *; }
-keep class org.jsoup.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn org.schabi.newpipe.extractor.**
-dontwarn org.mozilla.javascript.**
-dontwarn com.google.protobuf.**
-dontwarn org.jsoup.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn com.google.errorprone.**
-dontwarn kotlin.time.jdk8.**

# Coil
-dontwarn coil.**

# Media3
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**