# PaceBand R8 Full-Mode ProGuard Rules

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.northfield.paceband.**$$serializer { *; }
-keepclassmembers class com.northfield.paceband.** {
    *** Companion;
}
-keepclasseswithmembers class com.northfield.paceband.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room & Entities
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep @androidx.room.Entity class com.northfield.paceband.** { *; }
-keep @androidx.room.Dao interface com.northfield.paceband.** { *; }
-dontwarn androidx.room.**

# Play Billing Library v8
-keep class com.android.billingclient.api.** { *; }
-dontwarn com.android.billingclient.api.**

# Firebase AI Logic, Auth, Firestore & Credential Manager
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.playservices.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Jetpack Glance AppWidget
-keep class com.northfield.paceband.widget.** { *; }
-keep class androidx.glance.** { *; }
