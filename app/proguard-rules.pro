# Meru Browser ProGuard / R8 rules
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

# Keep Mozilla GeckoView JNI / reflection hooks
-keep class org.mozilla.geckoview.** { *; }
-keep class org.mozilla.gecko.** { *; }
-dontwarn org.mozilla.geckoview.**
-dontwarn org.mozilla.gecko.**

# Keep ZXing QR encoder
-keep class com.google.zxing.** { *; }
