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

# Keep Room database implementations, entities, and DAOs safe under R8 full mode
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.**

# Keep Kotlin coroutines metadata and Compose runtime helpers clean under R8 full mode
-dontwarn kotlinx.coroutines.**
-dontwarn kotlin.Metadata
-keepattributes Signature, RuntimeVisibleAnnotations, AnnotationDefault

