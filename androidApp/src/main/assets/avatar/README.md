# Assets del avatar

La app funciona **sin ningún archivo aquí**: `HaruAvatarWidget.kt` dibuja un avatar
2.5D procedural con Canvas (torso, cabeza, ojos, cejas, boca) y lo anima a 60 FPS.

## Modelo Live2D / Spine opcional

Coloca aquí, manualmente:

- `model3.json` y las texturas/Cubism `.moc3` de tu modelo, o
- los archivos `.skel` / `.atlas` / texturas de Spine.

`avatar_engine.js` define el contrato de parámetros que recibe el adaptador WebView:

| Parámetro | Significado |
| --- | --- |
| `ParamBreath` | respiración continua (-1..1) |
| `ParamEyeBallX`, `ParamEyeBallY` | seguimiento ocular hacia el dedo (-1..1) |
| `ParamMouthOpenY` | lip-sync por amplitud (0..1) |
| `ParamBodyAngleX`, `ParamAngleY` | micro-balanceo y cabeceo |
| `emociones` | `euforia`, `animo_curioso`, `empatia_suave`, `explicando` |

## Vosk

Coloca el modelo en `avatar/vosk/vosk-model-small-es-0.42/` y añade la dependencia
de Vosk al proyecto. Sin modelo, `VoskSpeechInput` devuelve una nota amable y Haru
sigue dando pistas locales.

## TFLite

Si más adelante se activa un recognizer TFLite, implementa la misma interfaz
`StrokeRecognizer`-like que consume `TracingCanvas`.
