# LiteRT and ARCore use JNI: keep their Java surface.
-keep class com.google.ai.edge.litert.** { *; }
-keep class com.google.ar.core.** { *; }
-dontwarn com.google.ai.edge.litert.**
-dontwarn com.google.ar.core.**

# WorkManager (pulled in by LiteRT's ai-delivery) instantiates its Room database by reflection:
# keep Room's generated *_Impl classes and their constructors, or release builds crash at startup.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class **_Impl { <init>(...); }
-keep class androidx.work.impl.** { *; }
