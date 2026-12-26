# Type-safe navigation routes (kotlinx.serialization)
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.vehiclemanager.app.navigation.** { *** Companion; }
-keepclasseswithmembers class com.vehiclemanager.app.navigation.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.vehiclemanager.app.navigation.**$$serializer { *; }

# Credential Manager / Sign in with Google
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
