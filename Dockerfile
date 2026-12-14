# Etapa 1: Builder
FROM eclipse-temurin:17-jdk AS builder

# Copiar archivos del proyecto necesarios
WORKDIR /app
COPY gradle/ gradle/
COPY gradlew gradlew
COPY gradle/libs.versions.toml gradle/libs.versions.toml
COPY server/ server/
COPY buildSrc/ buildSrc/ 2>/dev/null || true

# Ejecutar la tarea de instalacion de distribucion
RUN chmod +x gradlew && \
    ./gradlew :server:installDist --no-daemon

# Etapa 2: Imagen final
FROM eclipse-temurin:17-jre

# Copiar el resultado desde la etapa builder
COPY --from=builder /app/server/build/install/server /app

# Exponer el puerto (soportando variable de entorno PORT si Render la inyecta)
EXPOSE 8080

# Comando de arranque ejecutando el script binario
ENTRYPOINT ["/app/bin/server"]
