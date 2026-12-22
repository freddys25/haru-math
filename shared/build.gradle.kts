@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    kotlin("multiplatform")
    id("com.android.library")
    kotlin("plugin.serialization")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    jacoco
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.haru.math.shared.resources"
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
                implementation(compose.components.resources)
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

jacoco {
    toolVersion = "0.8.12"
}

tasks.withType<Test>().configureEach {
    extensions.configure<JacocoTaskExtension> {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.internal.*")
    }
}

/**
 * Cobertura de las pruebas unitarias Android de :shared. Se centra en el filtro
 * anti-spoilers de Ola 2; el reporte completo se obtiene ampliando `include`.
 */
tasks.register<JacocoReport>("jacocoSharedUnitTestReport") {
    group = "verification"
    description = "Reporte de cobertura de TutorReplyGuard y TutorVoiceRules."
    dependsOn("testDebugUnitTest")
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
    classDirectories.setFrom(
        fileTree(layout.buildDirectory.dir("tmp/kotlin-classes/debug")) {
            include(
                "com/haru/math/domain/tutor/TutorReplyGuard*.class",
                "com/haru/math/domain/tutor/TutorVoiceRules*.class",
            )
        },
    )
    sourceDirectories.setFrom(files("commonMain/kotlin"))
    executionData.setFrom(
        fileTree(layout.buildDirectory) {
            include("jacoco/testDebugUnitTest.exec")
        },
    )
}
