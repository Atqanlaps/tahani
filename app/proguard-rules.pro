# Keep Room database & entities
-keep class * extends androidx.room.RoomDatabase
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}
-dontwarn androidx.room.paging.**

# Keep data models
-keep class com.tahani.islamia.data.** { *; }
