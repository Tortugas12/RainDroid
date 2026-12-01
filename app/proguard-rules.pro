# Keep zero-argument Jetpack Glance ActionCallback subclasses for reflection instantiation
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# Keep Room 3 generated database implementations
-keep class * extends androidx.room3.RoomDatabase {
    <init>();
}

# Keep kotlinx.serialization models and generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.raindroid.app.**$$serializer { *; }
-keepclassmembers class com.raindroid.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.raindroid.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
