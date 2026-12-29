# Keep Room entities & Kotlinx Serialization
-keepattributes *Annotation*
-keepclassmembers class * extends androidx.room.RoomDatabase { <init>(); }
-keep class com.arthenica.ffmpegkit.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**
-dontwarn java.awt.**
# PDFBox optional JPEG-2000 codec dependency (not bundled)
-dontwarn com.gemalto.jp2.JP2Decoder
-dontwarn com.gemalto.jp2.JP2Encoder
# Apache Commons Compress optional Zstandard codec (not bundled)
-dontwarn com.github.luben.zstd.**
