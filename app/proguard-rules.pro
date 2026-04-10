# Keep sherpa-onnx native methods
-keep class com.k2fsa.sherpa.onnx.** { *; }

# Keep llama.cpp JNI classes
-keep class de.kherud.llama.** { *; }

# Keep Room entities and converters
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep class com.alter.cbtjournal.data.local.db.Converters { *; }

# Keep kotlinx serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.alter.cbtjournal.**$$serializer { *; }
-keepclassmembers class com.alter.cbtjournal.** {
    *** Companion;
}
-keepclasseswithmembers class com.alter.cbtjournal.** {
    kotlinx.serialization.KSerializer serializer(...);
}
