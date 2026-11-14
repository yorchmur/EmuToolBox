# GitHub API models are (de)serialised by kotlinx.serialization through Retrofit.
# The library ships rules for @Serializable classes; these keep the DTOs and their
# generated serializers explicitly so R8 cannot rename fields the JSON maps onto.
-keep,includedescriptorclasses class com.emutoolbox.data.network.**$$serializer { *; }
-keepclassmembers class com.emutoolbox.data.network.** {
    *** Companion;
}
-keepclasseswithmembers class com.emutoolbox.data.network.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.emutoolbox.data.network.** { *; }

# Retrofit service interface with suspend functions returning Response<T>.
-keep,allowobfuscation interface com.emutoolbox.data.network.GitHubApi
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep,allowobfuscation interface com.emutoolbox.data.network.GitHubDeviceFlowApi
