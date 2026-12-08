---
name: web-platform
description: Metodologia para construir y validar el target web de Haru Math sobre Compose Multiplatform/Wasm: APIs del navegador, interop asincrona, PWA, accesibilidad, rendimiento y seguridad del cliente.
---

# Metodologia Web — Haru Math

## 1. Principios

1. La web es un target de primera clase sobre Compose Multiplatform (`wasmJs`).
2. El navegador nunca conoce claves de API; toda llamada a Gemini o ElevenLabs pasa por el BFF.
3. Toda llamada JS `async` en `wasmJs` debe adaptarse con `Promise` + `suspendCancellableCoroutine`, nunca con retornos externos sincronos.
4. La experiencia debe funcionar con teclado, raton y pantalla tactil.

## 2. APIs del Navegador

| Necesidad | API | Fallback |
| --- | --- | --- |
| Voz de salida | `speechSynthesis` | Silencio con texto en pantalla |
| Voz de entrada | `SpeechRecognition` | Entrada por teclado o botones |
| Cifrado/PIN | WebCrypto (`AES-GCM` / PBKDF2) | Sesion efimera sin persistencia |
| Progreso | IndexedDB | Memoria de sesion |
| Assets | `fetch` + CDN | Cache estatica del service worker |
| Avatar Live2D | Cubism Web SDK | Rig PNG / Canvas procedural |

## 3. Seguridad y PWA

- `manifest.webmanifest` y service worker solo para assets estaticos versionados (prohibido cachear respuestas del BFF, audio o datos del menor).
- CSP estricta sin `unsafe-eval` ni scripts de terceros.
- Sin claves en `localStorage`, cookies ni bundle Wasm.

## 4. Verificacion y Entregable

```bash
./gradlew :webApp:compileKotlinWasmJs :shared:wasmJsTest --no-daemon --console=plain
```

Al finalizar cualquier orden usando esta skill, emite el **Informe de conocimiento** obligatorio definido en `.antigravity/skills.md` seccion 5, sin emojis.
