---
name: web-platform
description: Metodología para construir y validar el target web de Haru Math sobre Compose Multiplatform/Wasm: APIs del navegador, PWA, accesibilidad, rendimiento, compatibilidad y seguridad del cliente.
---

# Metodología Web — Haru Math

## 1. Principios

1. La web es un target de primera clase, no un port tardío.
2. El navegador nunca conoce claves de API; todo pasa por el BFF.
3. La experiencia debe funcionar con teclado, ratón y pantalla táctil.
4. El rendimiento se mide con presupuesto, no con impresiones.

## 2. APIs del Navegador

| Necesidad | API | Fallback |
| --- | --- | --- |
| Voz de salida | `speechSynthesis` | Silencio con texto en pantalla |
| Voz de entrada | `SpeechRecognition` | Entrada por teclado o botones |
| Cifrado/PIN | WebCrypto (`subtle.digest`, PBKDF2) | Sesión efímera sin persistencia |
| Progreso | IndexedDB | Memoria de sesión |
| Assets | `fetch` + CDN | Cache del service worker |
| Avatar Live2D | Cubism Web SDK | Rig PNG / Canvas procedural |

## 3. PWA

- `manifest.webmanifest` con nombre, iconos, tema y modo `standalone`.
- Service worker solo para assets estáticos versionados.
- Prohibido cachear respuestas del BFF, audio o datos del menor.
- Estrategia de actualización: aviso al usuario, sin romper la sesión.

## 4. Rendimiento

- Presupuesto de primera carga: definir bundle inicial y assets críticos.
- Avatar: carga diferida, WebP/AVIF, tamaños responsivos.
- Wasm: compresión Brotli, cache inmutable por hash.
- Medir con Lighthouse y con la pestaña Network/Performance del navegador.

## 5. Accesibilidad

- Navegación completa por teclado y foco visible.
- Contraste mínimo AA y texto escalable.
- Etiquetas ARIA en controles no textuales.
- Sin dependencia exclusiva del color para indicar estado.

## 6. Seguridad del Cliente

- CSP estricta, sin `unsafe-eval` ni scripts de terceros.
- Sin claves, tokens de proveedores ni datos del menor en `localStorage`.
- CORS restringido por el BFF.
- Sanitizar cualquier contenido que provenga de red.

## 7. Compatibilidad y QA

- Navegadores: Chrome, Edge, Firefox y Safari estables.
- Recorrido N1-N50, voz, pizarra y persistencia.
- Revisar consola sin errores y sin advertencias de seguridad.
- Documentar limitaciones por navegador.

## 8. Verificación

```bash
./gradlew :webApp:compileKotlinWasmJs
# Servir y validar en navegador
```

Criterios: 50 niveles jugables, sin claves en el bundle, accesibilidad y rendimiento dentro del presupuesto.
