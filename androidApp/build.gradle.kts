import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

/**
 * Reconocimiento de tinta opcional. Ambos son false por defecto para que el APK
 * normal no incluya Google Play Services. ActÃ­valos solo con -PenableMlKitInk=true
 * o -PenableTfliteInk=true desde la lÃ­nea de comandos.
 */
val enableMlKitInk = providers.gradleProperty("enableMlKitInk").map(String::toBoolean).getOrElse(false)
val enableTfliteInk = providers.gradleProperty("enableTfliteInk").map(String::toBoolean).getOrElse(false)

val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun localProperty(name: String): String = localProperties.getProperty(name, "").trim()
fun androidString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

/**
 * Credenciales de firma release. Se leen de `keystore.properties` (ignorado por
 * Git) o de variables de entorno; nunca del repositorio ni del codigo.
 * Si faltan, el APK release se genera sin firmar y el build debug no se afecta.
 */
val keystoreProperties = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun signingValue(property: String, environment: String): String? =
    keystoreProperties.getProperty(property)?.trim()?.takeIf { it.isNotEmpty() }
        ?: System.getenv(environment)?.trim()?.takeIf { it.isNotEmpty() }

val releaseStoreFile = signingValue("storeFile", "HARU_KEYSTORE_FILE")
val releaseStorePassword = signingValue("storePassword", "HARU_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "HARU_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "HARU_KEY_PASSWORD")
val hasReleaseSigning = listOf(releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
    .all { it != null }

android {
    namespace = "com.haru.math"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.haru.math"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0-bloque2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("Boolean", "ENABLE_MLKIT_INK", enableMlKitInk.toString())
        buildConfigField("Boolean", "ENABLE_TFLITE_INK", enableTfliteInk.toString())
        }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "DEBUG_GEMINI_API_KEY", androidString(localProperty("HARU_GEMINI_API_KEY")))
            buildConfigField("String", "DEBUG_ELEVENLABS_API_KEY", androidString(localProperty("HARU_ELEVENLABS_API_KEY")))
            buildConfigField("String", "DEFAULT_ELEVENLABS_VOICE_ID", androidString(localProperty("HARU_ELEVENLABS_VOICE_ID")))
        }
        release {
            // El release jamas lee local.properties: los tres campos existen vacios
            // para que ParentalSettingsStore compile sin embeber claves en el APK.
            buildConfigField("String", "DEBUG_GEMINI_API_KEY", "\"\"")
            buildConfigField("String", "DEBUG_ELEVENLABS_API_KEY", "\"\"")
            buildConfigField("String", "DEFAULT_ELEVENLABS_VOICE_ID", "\"\"")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeVersion = "1.6.8"
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.runtime:runtime:$composeVersion")
    implementation("androidx.compose.runtime:runtime-saveable:$composeVersion")
    implementation("androidx.compose.ui:ui:$composeVersion")
    implementation("androidx.compose.ui:ui-graphics:$composeVersion")
    implementation("androidx.compose.ui:ui-tooling-preview:$composeVersion")
    implementation("androidx.compose.animation:animation:$composeVersion")
    implementation("androidx.compose.foundation:foundation:$composeVersion")
    implementation("androidx.compose.foundation:foundation-layout:$composeVersion")
    implementation("androidx.compose.material:material:$composeVersion")
    implementation("androidx.compose.material:material-icons-core:$composeVersion")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation(libs.kotlinx.serialization.json)
    // Ktor Client: lo expone el constructor publico de los clientes de :shared.
    // No es una dependencia nueva de red; :shared ya lo usa por dentro.
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.android)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(project(":shared"))

    // Reconocimiento de voz offline. No depende de Google Play Services.
    implementation("com.alphacephei:vosk-android:0.3.47")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // Adapters opcionales: NUNCA se incluyen en el APK por defecto.
    if (enableMlKitInk) {
        implementation("com.google.mlkit:digital-ink-recognition:18.0.1")
    }
    if (enableTfliteInk) {
        implementation("org.tensorflow:tensorflow-lite:2.14.0")
    }

    debugImplementation("androidx.compose.ui:ui-tooling:$composeVersion")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}

/**
 * Sincroniza el avatar artesanal de Haru. La ruta tiene dos espacios ("profe haru/haru avatar"),
 * por eso se usa file(...) y nunca una cadena interpolada en un comando shell.
 * Los nombres con espacio se normalizan porque aapt2 no los maneja bien en assets.
 */
val syncHaruAvatar by tasks.registering(Copy::class) {
    val source = rootProject.file("haru avatar")
    from(source)
    into(layout.projectDirectory.dir("src/main/assets/avatar"))
    exclude("avatar_engine.js", "README.md")
    eachFile { path = path.replace(' ', '_') }
    onlyIf { source.exists() }
}

tasks.named("preBuild") {
    dependsOn(syncHaruAvatar)
}
