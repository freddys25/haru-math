---
name: api-gateway
description: Metodologia para el BFF en Ktor de Haru Math: custodia de claves de Gemini y ElevenLabs, cuotas por IP/sesion, CORS estricto, validacion de esquemas y observabilidad sin PII.
---

# Metodologia del BFF — Haru Math

## 1. Principios

1. Las claves de terceros solo viven en variables de entorno del servidor.
2. El BFF no calcula matematicas ni pedagogia: transporta, valida y protege.
3. Todo request se valida en esquema y tamano, se limita por IP/sesion y usa timeouts explicitos.
4. No se registran datos del menor ni prompts completos en logs.
5. Nunca cerrar `sharedHttpClient` dentro de rutas o handlers individuales.

## 2. Endpoints

| Metodo | Ruta | Funcion |
| --- | --- | --- |
| `POST` | `/tutor` | Proxy a Gemini con cabecera `x-goog-api-key` y respuesta normalizada `{emotion, text}` |
| `POST` | `/tts` | Proxy a ElevenLabs (`eleven_flash_v2_5` por defecto), devuelve `audio/mpeg` |
| `GET` | `/health` | Estado del servicio |

## 3. Reglas de Seguridad

- Enviar clave a Gemini por cabecera `x-goog-api-key`, nunca en query string.
- Verificar `response.status.isSuccess()` antes de reenviar respuestas al cliente.
- CORS por lista blanca exacta (`CORS_ALLOWED_ORIGINS`) sin `*` ni `http` forzado sobre dominios `https`.
- Cuotas por `X-Haru-Session` o IP (`RateLimit` con `requestKey`).

## 4. Verificacion y Entregable

```bash
./gradlew :server:test --no-daemon --console=plain
```

Al finalizar cualquier orden usando esta skill, emite el **Informe de conocimiento** obligatorio definido en `.antigravity/skills.md` seccion 5, sin emojis.
