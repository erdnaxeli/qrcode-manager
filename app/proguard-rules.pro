# Keep Room database implementations and entity constructors
-keep class * extends androidx.room.RoomDatabase {
    void <init>();
}
-keep @androidx.room.Entity class *
-keep class io.github.erdnaxeli.qrcodemanager.data.** { *; }

# Keep ZXing core classes safe under R8 if minification is enabled later
-dontwarn com.google.zxing.**
