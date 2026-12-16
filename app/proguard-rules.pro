-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.example.detectflow.domain.model.** { *; }
-keep class com.example.detectflow.update.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
