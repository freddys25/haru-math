package com.haru.math.data.voice

/** Valores por defecto del proveedor neuronal. El Voice ID y el modelo son conceptos distintos. */
object ElevenLabsDefaults {
    /** El Voice ID se lee de BuildConfig/EncryptedSharedPreferences; nunca se hardcodea aquí. */

    /** Modelo Flash v2.5: rápido y con soporte para español. */
    const val MODEL_ID = "eleven_flash_v2_5"

    /** Valor que se usaba por error como Voice ID en versiones anteriores. */
    const val LEGACY_MODEL_ID_AS_VOICE_ID = "eleven_flash_v2_5"
}
