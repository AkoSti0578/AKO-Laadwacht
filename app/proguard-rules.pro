# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
# Retrofit-interfaces
-keep,allowobfuscation interface nl.arnoldkolkman.laadwacht.data.remote.** { *; }
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
# osmdroid
-dontwarn org.osmdroid.**
