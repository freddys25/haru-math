---
name: api-gateway
description: Metodología para el BFF en Ktor de Haru Math: custodia de claves de Gemini y ElevenLabs, cuotas, CORS, sesiones anónimas, validación y observabilidad sin datos personales.
---

# Metodología del BFF — Haru Math

## 1. Principios

1. Las claves de terceros solo viven en el servidor.
2. El BFF no calcula matemáticas ni pedagogía: transporta y protege.
3. Todo request se valida, se limita y se mide.
4. No se registran datos del menor ni contenido completo de conversaciones.

## 2. Endpoints

| Método | Ruta | Función |
| --- | --- | --- |
| `POST` | `/tutor` | Proxy a Gemini con contexto pedagógico |
| `POST` | `/tts` | Proxy a ElevenLabs, devuelve audio |
| `GET` | `/health` | Estado del servicio |

## 3. Configuración

- Claves por variables de entorno: `GEMINI_API_KEY`, `ELEVENLABS_API_KEY`, `ELEVENLABS_VOICE_ID`.
- Sin valores por defecto en el repositorio.
- Puerto y entorno por configuración, no hardcodeados.
- TLS obligatorio en producción.

## 4. Validación

- Esquema estricto de request (tipo, tamaño máximo, campos permitidos).
- Rechazo de campos extra y de payloads fuera de rango.
- Timeout y cancelación hacia el proveedor.
- Respuestas de error normalizadas, sin trazas internas.

## 5. Control de Abuso

- Cuota por IP y por sesión anónima.
- Límite de peticiones por minuto y por día.
- Límite de tamaño de texto y de audio.
- Circuit breaker ante fallos del proveedor.
- Registro de métricas agregadas, sin PII.

## 6. CORS y Sesión

- Lista blanca de dominios de la app.
- Métodos y cabeceras permitidos explícitos.
- Sesión anónima firmada para cuotas; sin cuentas ni datos personales.

## 7. Observabilidad

- Latencia, tasa de error y consumo por endpoint.
- Alertas por cuota agotada o error sostenido.
- Logs sin prompts completos, audio, nombre ni edad.

## 8. Pruebas

- Unitarias de validación y cuotas.
- Integración con mocks de Gemini y ElevenLabs.
- Prueba de rechazo de CORS y de payload malformado.

## 9. Verificación

```bash
./gradlew :server:test
```

Criterios: cliente web sin claves, cuotas activas, CORS restringido, sin PII en logs.
