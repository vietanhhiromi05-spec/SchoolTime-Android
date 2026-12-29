-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <methods>;
}
-keepclassmembers class com.schooltime.app.data.repository.** { *; }
-dontwarn kotlinx.serialization.**
