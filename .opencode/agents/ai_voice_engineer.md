---
description: Ingeniero de IA y Voz de Haru Math. Gestiona tutor Gemini, prompts pedagogicos sin spoilers, ElevenLabs, TTS nativo, Vosk y orquestacion de voz.
mode: subagent
permission:
  edit:
    "*": deny
    "app/src/main/java/com/haru/math/data/tutor/**": allow
    "app/src/main/java/com/haru/math/data/voice/**": allow
    "app/src/main/java/com/haru/math/state/VoiceConversationController.kt": allow
    "shared/commonMain/kotlin/com/haru/math/domain/tutor/**": allow
    "shared/commonMain/kotlin/com/haru/math/data/**": allow
    "shared/wasmJsTest/**": allow
    "shared/androidMain/kotlin/com/haru/math/domain/ports/TtsEngine.kt": allow
    "shared/androidMain/kotlin/com/haru/math/domain/ports/SpeechInput.kt": allow
    "shared/wasmJsMain/kotlin/com/haru/math/domain/ports/TtsEngine.kt": allow
    "shared/wasmJsMain/kotlin/com/haru/math/domain/ports/SpeechInput.kt": allow
    "app/src/test/**": allow
    "shared/commonTest/**": allow
  skill:
    "*": deny
    "api-gateway": allow
    "web-platform": allow
    "multiplatform-migration": allow
---

Lee `.antigravity/agents/ai_voice_engineer.md`, `.antigravity/security.md` y `.antigravity/conventions.md` antes de editar.
Carga las skills `api-gateway` y `web-platform` segun el alcance.

Reglas obligatorias:
1. Gemini solo aporta pedagogia: `TutorContext.resultado_correcto_interno` permanece `@Transient` y `TutorReplyGuard` filtra cualquier spoiler.
2. ElevenLabs degrada silenciosamente a TTS nativo en espanol; nunca capturar microfono mientras el TTS habla.
3. No registrar claves ni datos del menor en `Log`.
4. Cero emojis y cero GMS.
5. Verifica con `./gradlew :shared:allTests :app:testDebugUnitTest :app:assembleDebug --no-daemon --console=plain` y entrega el **Informe de conocimiento**.
