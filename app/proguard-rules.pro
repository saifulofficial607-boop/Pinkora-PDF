# Pinkora PDF R8 / ProGuard Keep Rules

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep @Keep classes and Firestore models
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers @androidx.annotation.Keep class * { *; }
-keep class com.example.model.** { *; }
-keep class com.example.data.PdfDocumentEntity { *; }

# Keep kotlinx.serialization Navigation routes
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class com.example.ui.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.ui.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# PDFBox & BouncyCastle
-dontwarn com.tom_roush.pdfbox.**
-dontwarn org.bouncycastle.**
-dontwarn org.apache.commons.**
-keep class com.tom_roush.pdfbox.** { *; }
-keep class org.bouncycastle.jcajce.** { *; }
-keep class org.bouncycastle.jce.** { *; }

# ML Kit & CameraX
-dontwarn com.google.mlkit.**
-keep class com.google.mlkit.** { *; }
-dontwarn androidx.camera.**
-keep class androidx.camera.** { *; }

# Google AdMob / GMS / Credentials
-dontwarn com.google.android.gms.**
-keep class androidx.credentials.** { *; }
