# ADR-0001: Migración a Kotlin Multiplatform con Compose Multiplatform y BFF en Ktor

- Fecha: 2026-12-03
- Estado: aprobado
- Decisores: propietario del proyecto, `@orquestador`

## Contexto

Haru Math nació como app Android nativa (Kotlin + Jetpack Compose) en un módulo único `:app`. El propietario requiere una versión web sin duplicar la lógica matemática ni la experiencia de usuario. El dominio ya es casi puro (13 de 14 archivos sin Android), pero la capa de estado, los clientes de red y los servicios de voz y almacenamiento dependen de APIs de Android. Además, el navegador no puede custodiar las claves de Gemini ni de ElevenLabs.

## Decisión

1. Adoptar **Kotlin Multiplatform (KMP)** con **Compose Multiplatform (CMP)** para compartir dominio, estado y UI entre Android y Web (target `wasmJs`).
2. Mantener **Kotlin** como único lenguaje de producto, incluido el servidor.
3. Construir un **BFF en Ktor** que custodie las claves de Gemini y ElevenLabs, aplique cuotas y CORS, y exponga `POST /tutor` y `POST /tts`.
4. Reorganizar el repositorio en módulos `:shared`, `:androidApp`, `:webApp` y `:server`.
5. Aislar toda API de plataforma detrás de puertos `expect/actual` en `:shared`.

## Alternativas consideradas

| Alternativa | Motivo de descarte |
| --- | --- |
| KMP solo para dominio + web en React/TypeScript | Duplica la UI, el estado y el sistema visual; dos equipos y dos ciclos de prueba |
| Web independiente reescrita | Divergencia funcional y doble mantenimiento del motor matemático |
| Claves de API directamente en el cliente web | Inaceptable: cualquier usuario puede extraerlas del bundle o de la pestaña Red |
| Firebase u otro backend gestionado | Introduce dependencia externa y no resuelve por sí solo la custodia de claves de terceros |

## Consecuencias

### Positivas

- Una sola implementación del currículo, la generación y la evaluación.
- Paridad visual y funcional entre Android y web.
- Las claves nunca salen del servidor.
- Pruebas de dominio compartidas en `commonTest`.

### Negativas y riesgos

- Compose Multiplatform para Web (Wasm) exige actualizar Kotlin, AGP y CMP; hay que validar Canvas, audio y assets.
- El BFF añade un componente operativo y un costo de infraestructura.
- El tamaño del bundle Wasm y de los assets del avatar requiere presupuesto de carga.
- El PIN en navegador no dispone de Android Keystore; se mitiga con WebCrypto y sesión efímera.

## Plan de implementación

Fases F0 a F8 descritas en `.antigravity/multiplataforma.md`.

## Verificación

- `:shared` compila para `androidTarget` y `wasmJs` sin imports de plataforma en `commonMain`.
- La app Android conserva paridad funcional.
- La web permite recorrer los 50 niveles.
- El bundle web no contiene claves.
- El BFF aplica cuotas y CORS.
- La matriz de CI (Android, Wasm, servidor) está en verde.
