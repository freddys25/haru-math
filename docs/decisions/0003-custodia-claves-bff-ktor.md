# ADR-0003: Custodia de claves de API en el BFF Ktor

- Fecha: 2026-12-08
- Estado: aprobado
- Decisores: propietario del proyecto, `@orquestador`, `@security_engineer`, `@backend_bff_engineer`

## Contexto

Haru Math utiliza dos servicios externos que requieren claves de API:

1. **Gemini (Google AI Studio)**: Para el tutor conversacional pedagógico.
2. **ElevenLabs**: Para síntesis de voz neuronal.

El cliente web (target Wasm) y la app Android comparten el mismo dominio matemático y estado, pero ninguna plataforma puede custodiar estas claves. La extracción de claves del bundle web o del APK Android es una práctica común en aplicaciones maliciosas y no es aceptable para una aplicación enfocada en privacidad de datos de menores.

## Decisión

Implementar un **Backend para Frontend (BFF) en Ktor** que:

1. **Custodie las claves de API** en variables de entorno del servidor (`GEMINI_API_KEY`, `ELEVENLABS_API_KEY`, `ELEVENLABS_VOICE_ID`).
2. **Exponha endpoints HTTP** que el cliente invoque mediante `POST`:
   - `POST /tutor`: Proxy para la API de Gemini. El prompt se construye en el cliente con `HaruPromptBuilder` y se envía al BFF, que lo adjunta con la clave.
   - `POST /tts`: Proxy para la API de ElevenLabs. El texto del tutor se envía al BFF, que lo convierte a audio y devuelve el stream.
3. **Aplique cuotas** por IP y por sesión anónima para prevenir el abuso.
4. **Valide CORS** permitiendo solo los dominios de la aplicación (actual y prestador de hosting).
5. **No registre PII** ni datos del menor en los logs del servidor.

## Alternativas Consideradas

| Alternativa | Motivo de descarte |
| --- | --- |
| Claves en el cliente web (bundle Wasm) | Inaceptable: cualquier usuario puede extraerlas del bundle o de la pestaña Red. |
| Claves en el APK Android | Violación del principio de privacidad y exposición a reverse engineering. |
| Firebase Functions como intermediario | Introduce dependencia externa adicional y requiere migración de credenciales. |
| Servidor estático sin BFF | No resuelve el problema de custodia de claves. |

## Consecuencias

### Positivas

- **Seguridad de credenciales:** Las claves nunca salen del servidor.
- **Paridad funcional:** Android y Web consumen el mismo contrato HTTP.
- **Control de costos:** Las cuotas por IP limitan el abuso de los servicios de pago.
- **Auditoría simplificada:** Los logs del servidor pueden ser revisados sin exponer PII.

### Riesgos

- **Dependencia de infraestructura:** El BFF requiere un servidor o servicio cloud. Mitigado con despliegue en un entorno gestionado (por ejemplo, Fly.io o Heroku con plan gratuito).
- **Latencia adicional:** El proxy añade un salto de red. Mitigado con respuesta fallback a TTS local en Android y pedagogía local cuando el BFF falha.

## Implementación en F2

El módulo `:server` se creó como proyecto Gradle independiente con:

- Ktor 3.0.3 como framework web.
- Ktor Client 3.0.3 para proxy hacia Gemini y ElevenLabs.
- Endpoints de prueba unitarios (`HealthEndpointTest`, `TutorTtsRoutingTest`).
- Configuración CORS restringida.
- Límite de tamaño de request de 4KB.

## Verificación requerida

- `./gradlew :server:test` en verde (5 tests).
- Endpoints accesibles desde clientes autorizados.
- Claves no expuestas en logs ni en respuesta del servidor.
- Dictamen positivo de `@security_engineer`.