package com.haru.math.server

interface BffSecrets {
    fun geminiApiKey(): String?
    fun geminiModel(): String
    fun elevenLabsApiKey(): String?
    fun elevenLabsVoiceId(): String?
    fun elevenLabsModelId(): String
}

object Secrets : BffSecrets {
    override fun geminiApiKey(): String? = System.getenv("GEMINI_API_KEY")?.trim()?.takeIf { it.isNotEmpty() }
    override fun geminiModel(): String =
        System.getenv("GEMINI_MODEL")?.trim()?.takeIf { it.isNotEmpty() } ?: "gemini-flash-lite-latest"
    override fun elevenLabsApiKey(): String? = System.getenv("ELEVENLABS_API_KEY")?.trim()?.takeIf { it.isNotEmpty() }
    override fun elevenLabsVoiceId(): String? = System.getenv("ELEVENLABS_VOICE_ID")?.trim()?.takeIf { it.isNotEmpty() }
    override fun elevenLabsModelId(): String =
        System.getenv("ELEVENLABS_MODEL_ID")?.trim()?.takeIf { it.isNotEmpty() } ?: "eleven_flash_v2_5"
}
