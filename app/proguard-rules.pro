# The save is kotlinx.serialization JSON. The library ships its own rules; these keep this
# app's generated serializers even if a class is only reached through them.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.buffup.app.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.buffup.app.**$$serializer { *; }
# Enum names are the save format (lifts, exercises, slots): keep them as written.
-keepclassmembers enum com.buffup.app.** { <fields>; }
