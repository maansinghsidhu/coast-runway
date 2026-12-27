# Keep Kotlinx Serialization models & serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.northfield.coastrunway.**$$serializer { *; }
-keepclassmembers class com.northfield.coastrunway.** {
    *** Companion;
}

# Room & SQLite
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.**

# Google Play Billing v8
-keep class com.android.billingclient.api.** { *; }

# Firebase AI Logic & Firestore / Auth
-keepattributes Signature
-keepattributes Exceptions
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }

# Glance AppWidget
-keep class com.northfield.coastrunway.widget.** { *; }
