# Keep Navigation3 @Serializable NavKey classes and their generated serializers
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class com.earnreels.app.**NavKey* {
    *;
}

# Keep WorkManager Workers instantiated via reflection
-keep class com.earnreels.app.worker.MidnightResetWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Room database & entities
-keep class * extends androidx.room.RoomDatabase
-keep class com.earnreels.app.data.local.entity.** { *; }
