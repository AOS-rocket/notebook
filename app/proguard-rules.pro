# قواعد ProGuard / R8 لنسخة Release من تطبيق دفتر الطالب الذكي
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Kotlinx Serialization
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# نماذج الدفتر والملاحظات
-keep class com.smartnotebook.student.ui.canvas.** { *; }
-keep class com.smartnotebook.student.data.local.entity.** { *; }

# YouTube Player & Media3
-keep class com.pierfrancescosoffritti.androidyoutubeplayer.** { *; }
-dontwarn com.google.errorprone.annotations.**
