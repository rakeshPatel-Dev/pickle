# Keep kotlinx.serialization metadata and generated serializers for Supabase models.
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, Exceptions
-keep,includedescriptorclasses class com.pickle.app.**$$serializer { *; }
-keepclasseswithmembers class com.pickle.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Ktor / OkHttp / Supabase optional integrations.
-dontwarn io.ktor.**
-dontwarn io.github.jan.supabase.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn javax.naming.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
