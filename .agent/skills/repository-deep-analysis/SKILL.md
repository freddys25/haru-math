---
name: repository-deep-analysis
description: Metodología estandarizada de inspección profunda, ingeniería inversa, descomposición arquitectónica y análisis de sistemas para repositorios de software. Ejecuta análisis de stack, modelo de datos, servicios, flujos de información, casos de uso, calidad, seguridad y deuda técnica.
---

# Metodología de Análisis Profundo de Repositorios de Software

Esta guía define el protocolo de inspección sistemática para auditar, entender y documentar un repositorio de software existente mediante ingeniería inversa no destructiva.

---

## 1. Protocolo de Inspección en 6 Fases

### Fase 1: Reconocimiento y Cartografía de Superficie
1. **Estructura de Directorios:**
   - Inspeccionar el árbol raíz para identificar el tipo de proyecto (Monolito, Monorepo, Microservicios, SPA + API desacoplada, Componente Analítico/IA).
   - Identificar carpetas de configuración, código fuente (`src/`, `app/`, `backend/`, `frontend/`), pruebas (`tests/`, `__tests__/`), esquemas de base de datos (`database/`, `migrations/`), datos (`data/`) y documentación (`docs/`).
2. **Manifiestos y Dependencias:**
   - Analizar archivos de gestión de paquetes (`package.json`, `pyproject.toml`, `requirements.txt`, `composer.json`, `pom.xml`, `go.mod`, `Cargo.toml`).
   - Identificar versiones exactas de frameworks base, librerías ORM/ODM, librerías UI, utilidades de red, librerías científicas/estadísticas y herramientas de prueba.
3. **Entorno y Ejecución:**
   - Revisar `.env`, `.env.example`, `docker-compose.yml`, `Dockerfile` y scripts de inicio/construcción.
   - Mapear variables de entorno requeridas, puertos predeterminados y servicios auxiliares (bases de datos, colas, caché, microservicios auxiliares).

### Fase 2: Ingeniería Inversa de Persistencia y Modelos de Datos
1. **Modelado y Esquemas:**
   - Localizar definiciones de entidades o tablas (esquemas DDL `.sql`, modelos ORM, migraciones).
   - Identificar llaves primarias, tipos de datos, índices, llaves foráneas y reglas de integridad referencial (`CASCADE`, `RESTRICT`, `SET NULL`).
2. **Cardinalidad y Relaciones:**
   - Mapear relaciones 1:1, 1:N y N:M entre entidades de dominio.
   - Detectar almacenamiento desnormalizado, tablas maestras, tablas transaccionales y datos semilla/simulados.
3. **Mecanismo de Conexión y Resiliencia:**
   - Analizar el gestor de base de datos (PostgreSQL, MySQL, SQLite, MongoDB).
   - Identificar si existen mecanismos de fallback (por ejemplo, emulación en memoria vía `pg-mem`, SQLite en memoria) y cómo se asegura la consistencia de datos.

### Fase 3: Descomposición de la Arquitectura Backend y Microservicios
1. **Patrón Arquitectónico:**
   - Identificar el paradigma: Arquitectura por Capas (Controller-Service-Repository), Arquitectura Limpia/Hexagonal, Modular, Microservicios o despachadores planos.
2. **Mapeo de Rutas y Endpoints:**
   - Extraer el catálogo completo de rutas HTTP (método, URI, middleware, controlador).
   - Mapear contratos de entrada y salida (DTOs, tipos TypeScript, esquemas Pydantic/Joi/Zod, serializadores).
3. **Comunicación Inter-Servicios:**
   - Si existen múltiples backends (por ejemplo, Node.js + Python FastAPI), analizar el protocolo de comunicación (HTTP interno, llamadas REST, IPC, subprocesos, colas de mensajería) y los mecanismos de contingencia.
4. **Seguridad y Control de Acceso:**
   - Mecanismos de autenticación y autorización (roles, permisos, tokens).
   - Sanitización de entradas, prevención de inyecciones SQL, parámetros tipados y mitigación de vulnerabilidades comunes (OWASP Top 10).
5. **Manejo Transaccional y Auditoría:**
   - Cómo se gestionan las transacciones (atomicidad, rollback en errores).
   - Bitácoras de eventos, registros de auditoría y manejo global de excepciones.

### Fase 4: Descomposición de la Interfaz y Clientes (Frontend)
1. **Framework y Renderizado:**
   - Identificar framework (React, Vue, Angular, Svelte) y empaquetador (Vite, Webpack, Next.js).
2. **Estructura de Componentes y Vistas:**
   - Mapear las pantallas o vistas principales y su correspondencia con la navegación.
   - Modularidad de componentes reutilizables (tablas, formularios, modales, gráficos).
3. **Gestión del Estado y Consumo de APIs:**
   - Estrategia de estado global (Context API, Redux, Zustand) vs. estado local.
   - Cliente HTTP utilizado (Axios, Fetch nativo, React Query), tipado de respuestas y manejo visual de estados de carga, error y éxito.

### Fase 5: Análisis Funcional y Reglas de Negocio
1. **Actores del Sistema:**
   - Definir los perfiles de usuario que interactúan con la plataforma y sus niveles de atribución.
2. **Catálogo de Requerimientos y Casos de Uso:**
   - Reconstruir los flujos operativos clave a partir del código (Happy Path, flujos alternos y casos borde).
3. **Reglas de Negocio y Lógica de Dominio:**
   - Identificar fórmulas, umbrales y algoritmos de negocio (ej. cálculos de existencias mínimas, fórmulas de predicción/tendencia, márgenes de seguridad, alertas de reabastecimiento).

### Fase 6: Diagnóstico de Deuda Técnica, Calidad y Mantenibilidad
1. **Acoplamiento y Cohesión:**
   - Detección de módulos sobrecargados ("God Objects", controladores gigantescos).
   - Inyección ciega de dependencias, falta de abstracción o lógica de negocio acoplada en la capa de presentación.
2. **Cobertura de Pruebas y Análisis Estático:**
   - Existencia y ejecución de suites de pruebas (unitarias, integración, e2e).
   - Configuración de linters, formateadores y chequeo estricto de tipos (TypeScript, mypy, Ruff, ESLint).
3. **Resiliencia Operativa y Seguridad:**
   - Manejo de fallos en servicios externos o dependientes.
   - Identificación de credenciales en código duro, desbordamiento de entradas o fugas de traza técnica en respuestas de error.

---

## 2. Estructura Obligatoria del Informe Técnico Final

Todo análisis debe consolidarse en un reporte en Markdown con la siguiente estructura:

1. **Ficha Técnica del Proyecto:** Nombre, propósito, arquitectura general, stack tecnológico detallado.
2. **Diagrama de Arquitectura Global (Mermaid):** Diagrama de bloques que ilustre la interacción entre clientes, servicios backend, microservicios analíticos y motores de base de datos.
3. **Modelo de Datos y Diagrama Entidad-Relación (Mermaid):** Representación de entidades principales, relaciones, llaves e integridad referencial.
4. **Inventario Funcional y Casos de Uso:** Matriz de requerimientos funcionales mapeados contra el código fuente y las rutas asociadas.
5. **Matriz de Hallazgos y Deuda Técnica:**
   - Clasificación por criticidad: Crítico (P0/Bloqueante), Alto (P1), Medio (P2), Bajo (P3).
   - Descripción del hallazgo, archivo y líneas afectadas, riesgo operativo y recomendación de solución.
6. **Plan de Acción y Recomendaciones Priorizadas:**
   - Fase Inmediata (Correcciones críticas de seguridad y estabilidad).
   - Fase Mediana (Refactorización, modularización y pruebas).
   - Fase Futura (Mejoras evolutivas y escalabilidad).

---

## 3. Anexo: Repositorios Kotlin, Android y Kotlin Multiplatform

Aplicar este anexo cuando el repositorio sea Kotlin/Android o use Kotlin Multiplatform (KMP).

### 3.1 Cartografía de módulos

1. Leer `settings.gradle.kts` y mapear módulos reales, no supuestos.
2. Revisar cada `build.gradle.kts` y el version catalog (`gradle/libs.versions.toml`): plugins, targets, `minSdk`, `targetSdk`, `compileSdk`, JDK.
3. Identificar source sets (`commonMain`, `androidMain`, `wasmJsMain`, `commonTest`) y qué archivos contiene cada uno.
4. Verificar el Gradle wrapper versionado y la versión de Gradle.

### 3.2 Reglas de dependencia entre capas

1. `domain/` o `commonMain/domain` no puede importar `android.*`, `androidx.*` de Android, `java.*` ni APIs del navegador.
2. `state/` o `presentation/` no puede depender de `ui/`.
3. Detectar imports cruzados prohibidos con búsqueda textual de `^import`.
4. Detectar símbolos importados que no existan en el archivo destino (imports fantasma).

### 3.3 Puertos de plataforma

1. Todo `expect` debe tener `actual` en cada target compilado.
2. Auditar fugas de plataforma en `commonMain`: Keystore, `Context`, `BuildConfig`, `HttpURLConnection`, WebView, Vosk, TTS nativo.
3. Verificar que las claves no estén en `BuildConfig` ni en el bundle web.

### 3.4 Pruebas y evidencia

1. Contar pruebas por source set y verificar que `commonTest` cubra dominio y presentación.
2. Ejecutar la matriz: `:shared:allTests`, `:androidApp:assembleDebug`, `:webApp:compileKotlinWasmJs`, `:server:test`.
3. No declarar un hallazgo sin comando ejecutado o evidencia de código.

### 3.5 Seguridad específica

1. Componentes exportados en `AndroidManifest.xml`.
2. Permisos declarados y su justificación.
3. `allowBackup`, cifrado en reposo y manejo de PIN.
4. CORS, CSP y cuotas si existe BFF.
5. Dependencias que arrastren Google Play Services.
