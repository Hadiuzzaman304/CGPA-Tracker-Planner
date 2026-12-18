-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt

# Keep kotlinx.serialization serializers for release minification
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.cgpatracker.app.domain.model.**$$serializer { *; }
-keepclassmembers class com.cgpatracker.app.domain.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.cgpatracker.app.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.cgpatracker.app.data.**$$serializer { *; }
-keepclassmembers class com.cgpatracker.app.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.cgpatracker.app.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
