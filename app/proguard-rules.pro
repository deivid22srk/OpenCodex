# kotlinx.serialization uses generated serializers, no reflection needed,
# but keep the companion/serializer symbols that are looked up by name.
-keepattributes *Annotation*, InnerClasses, Signature
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class **$$serializer {
    *;
}
-keepnames class app.opencodex.codex.model.** { *; }

# Jetpack Compose is handled by the default Android rules.
-dontwarn androidx.compose.**
