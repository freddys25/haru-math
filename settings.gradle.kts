pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // PREFER_PROJECT: el plugin Kotlin/JS registra el repositorio de
    // distribuciones de Node en el proyecto; FAIL_ON_PROJECT_REPOS lo bloquea.
    repositoriesMode.set(RepositoriesMode.PREFER_PROJECT)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "HaruMath"
include(":androidApp")
include(":server")
include(":webApp")
include(":shared")
