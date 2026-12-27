# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.jchuang1977.numbertrail.**$$serializer { *; }
-keepclassmembers class com.jchuang1977.numbertrail.** {
    *** Companion;
}
-keepclasseswithmembers class com.jchuang1977.numbertrail.** {
    kotlinx.serialization.KSerializer serializer(...);
}
