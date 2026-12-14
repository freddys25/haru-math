# Haru Math: reglas mínimas; el cifrado y la red usan APIs del JDK/Android.
-keep class com.haru.math.domain.** { *; }
# Tink (androidx.security-crypto) referencia anotaciones de compilacion que no viajan en el APK.
# Son solo anotaciones: no hay codigo en ejecucion que dependa de ellas.
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.CheckReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.google.errorprone.annotations.RestrictedApi
-dontwarn javax.annotation.Nullable
-dontwarn javax.annotation.concurrent.GuardedBy
