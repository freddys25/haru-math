@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins {
    kotlin("multiplatform")
    id("com.android.library")
    kotlin("plugin.serialization")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    androidTarget {
        compilations.all {
            kotlinOptions {
                jvmTarget = "17"
            }
        }
    }

    wasmJs {
        // Al incorporar Compose Multiplatform a commonMain, el ejecutable de pruebas
        // enlaza el runtime Skiko (Wasm), que no puede cargarse en Node. El target
        // wasm se prueba en navegador con ChromeHeadless, como exige CMP.
        browser {
            testTask {
                useKarma {
                    useChromeHeadless()
                }
            }
        }
    }

    sourceSets {
        val commonMain by getting {
            // Layout heredado documentado en .antigravity/multiplataforma.md seccion 2.
            kotlin.srcDir("commonMain/kotlin")
            dependencies {
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.serialization.kotlinx.json)
                // Compose Multiplatform: UI compartida entre Android y Web/Wasm.
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.ui)
                implementation(compose.material3)
            }
        }

        val androidMain by getting {
            kotlin.srcDir("androidMain/kotlin")
            dependencies {
                implementation(libs.ktor.client.android)
                implementation(libs.androidx.security.crypto)
            }
        }

        val wasmJsMain by getting {
            kotlin.srcDir("wasmJsMain/kotlin")
            dependencies {
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.ktor.client.js)
            }
        }

        val commonTest by getting {
            kotlin.srcDir("commonTest/kotlin")
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.ktor.client.mock)
            }
        }

        val wasmJsTest by getting {
            kotlin.srcDir("wasmJsTest/kotlin")
            dependencies {
                implementation(libs.kotlinx.coroutines.test)
            }
        }
    }
}

android {
    namespace = "com.haru.math.shared"
    compileSdk = 34

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
