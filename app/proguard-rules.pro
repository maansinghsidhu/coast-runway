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
-keepclasseswithmembers class com.northfield.coastrunway.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers enum com.northfield.coastrunway.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# AndroidViewModel & SavedStateHandle reflective construction
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
    public <init>(android.app.Application, androidx.lifecycle.SavedStateHandle);
}

# Room & SQLite
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.**

# Google Play Billing v8 & Credential Manager
-keep class com.android.billingclient.api.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Firebase AI Logic & Firestore / Auth
-keepattributes Signature
-keepattributes Exceptions
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }

# Glance AppWidget
-keep class com.northfield.coastrunway.widget.** { *; }
