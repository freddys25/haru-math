# Etapa 1: Builder
FROM eclipse-temurin:17-jdk AS builder

# Copiar archivos minimos para compilar :server en entorno Linux solo JDK (sin Android SDK)
WORKDIR /app
COPY gradle/ gradle/
COPY gradlew gradlew
COPY gradlew.bat gradlew.bat
COPY gradle.properties gradle.properties
COPY server/ server/

# settings.gradle.kts minimo: evita configurar :androidApp/:shared/:webApp (requieren Android SDK/local.properties)
# build.gradle.kts raiz minimo: declara solo plugins Kotlin necesarios por :server (evita resolver AGP/Compose/KMP)
RUN cat > settings.gradle.kts <<'SETTINGS'
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "HaruMathServer"
include(":server")
SETTINGS
RUN cat > build.gradle.kts <<'BUILD'
plugins {
    id("org.jetbrains.kotlin.jvm") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.0.21" apply false
}
BUILD

# Ejecutar la tarea de instalacion de distribucion
RUN chmod +x gradlew && \
    ./gradlew :server:installDist --no-daemon --console=plain

# Etapa 2: Imagen final
FROM eclipse-temurin:17-jre

# Copiar el resultado desde la etapa builder
COPY --from=builder /app/server/build/install/server /app

# Usuario no privilegiado para ejecucion en runtime
RUN apt-get update && \
    apt-get install -y --no-install-recommends curl && \
    rm -rf /var/lib/apt/lists/* && \
    useradd --system --create-home --home-dir /home/haru --shell /usr/sbin/nologin haru && \
    chown -R haru:haru /app
USER haru

# Exponer el puerto (soportando variable de entorno PORT si Render la inyecta)
EXPOSE 8080

# Healthcheck del BFF
HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=3 \
  CMD ["sh", "-c", "curl -fsS \"http://127.0.0.1:${PORT:-8080}/health\" || exit 1"]

# Comando de arranque ejecutando el script binario
ENTRYPOINT ["/app/bin/server"]