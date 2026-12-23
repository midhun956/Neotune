# Adapted from BitChord v1.10.1 (app/proguard-rules.pro), GPL-3.0-or-later.
# R8 optimization and obfuscation are enabled for release speed and smaller dex/APK footprint.
# The mapping file is archived as a workflow artifact on every release for stack-trace decoding.
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,Exceptions,*Annotation*

# ---- Logging ------------------------------------------------------------------
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
    public static int println(...);
}

# ---- Script engines and extractors ------------------------------------------
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-keep class org.schabi.newpipe.** { *; }
-keep class com.grack.nanojson.** { *; }
-keep class org.jsoup.** { *; }
-keep class com.metrolist.** { *; }
-keep class com.dokar.quickjs.** { *; }

# ---- Native & JNI -----------------------------------------------------------
-keepclasseswithmembernames,includedescriptorclasses class * { native <methods>; }

# ---- Serialization & Networking ---------------------------------------------
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }
-keep class io.ktor.** { *; }
-keep @kotlinx.serialization.Serializable class com.example.neotune.** { *; }
-keep @kotlinx.serialization.Serializable class com.my.kizzy.** { *; }

# ---- WebView BotGuard PoToken Bridge ----------------------------------------
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# ---- JVM-only APIs referenced by Rhino/Ktor desktop paths -------------------
-dontwarn java.beans.**
-dontwarn java.lang.management.**
-dontwarn javax.el.**
-dontwarn javax.script.**
-dontwarn jdk.dynalink.**
-dontwarn org.ietf.jgss.**
-dontwarn org.slf4j.**
