# Keep Room database schemas and entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }

# Keep kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class app.retrowave.player.**$$serializer { *; }
-keepclassmembers class app.retrowave.player.** {
    *** Companion;
}

# Keep Media3 AudioProcessor and Service entrypoints
-keep class app.retrowave.player.audio.service.RetroPlaybackService { *; }
-keep class app.retrowave.player.audio.dsp.** { *; }
