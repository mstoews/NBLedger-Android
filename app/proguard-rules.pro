# kotlinx.serialization — keep annotated classes and their serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclasseswithmembers class **$$serializer {
    static kotlinx.serialization.KSerializer serializer(...);
    static kotlinx.serialization.KSerializer[] childSerializers();
}
-keepclasseswithmembers class com.nobleledger.mobile.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.nobleledger.mobile.**$$serializer { *; }
-keepclassmembers class com.nobleledger.mobile.** {
    *** Companion;
}

# Retrofit
-keepattributes Signature, Exceptions
-keep class retrofit2.** { *; }
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Hilt
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# Plaid
-keep class com.plaid.** { *; }
-dontwarn com.plaid.**
