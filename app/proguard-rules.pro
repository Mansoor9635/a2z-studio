# Keep Room entities & Kotlinx Serialization
-keepattributes *Annotation*
-keepclassmembers class * extends androidx.room.RoomDatabase { <init>(); }
-keep class com.arthenica.ffmpegkit.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**
-dontwarn java.awt.**
