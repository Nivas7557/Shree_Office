# Keep rules for Shree Office release builds (R8 / ProGuard)

# Preserve native methods if any are loaded
-keepclasseswithmembernames class * {
    native <methods>;
}

# Preserve Kotlin metadata and kotlinx.serialization generated serializers for document persistence
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Keep serializable model classes and their generated Companion/$$serializer classes
-keep,includedescriptorclasses class shree.office.model.** { *; }
-keepclassmembers class shree.office.model.** {
    *** Companion;
}
-keepclasseswithmembers class shree.office.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class shree.office.model.**$$serializer { *; }
