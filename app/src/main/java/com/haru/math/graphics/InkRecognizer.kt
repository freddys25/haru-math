package com.haru.math.graphics

/**
 * Punto de extensión para el reconocimiento de la pizarra táctil.
 *
 * La implementación por defecto es [TemplateInkRecognizer], puro Kotlin y sin
 * Google Play Services. Las variantes opcionales (ML Kit Digital Ink o TFLite)
 * se activan solo mediante flags de Gradle y respetan esta misma interfaz.
 */
interface InkRecognizer {
    val name: String
    fun recognize(
        strokes: List<List<InkPoint>>,
        allowed: Set<Char> = ('0'..'9').toSet(),
    ): Recognition
}

/** Reconocedor determinista por comparación de plantillas; nunca sale de la app. */
class TemplateInkRecognizer(
    private val delegate: StrokeRecognizer = StrokeRecognizer(),
) : InkRecognizer {
    override val name: String = "Plantillas locales"

    override fun recognize(
        strokes: List<List<InkPoint>>,
        allowed: Set<Char>,
    ): Recognition = delegate.recognize(strokes, allowed)
}

/** Fábrica que permite sustituir el recognizer sin tocar la lógica del juego. */
object InkRecognizers {
    fun default(): InkRecognizer = TemplateInkRecognizer()

    /**
     * Intenta cargar un recognizer opcional por reflexión para que el APK por
     * defecto no incluya dependencias de Google Play Services. Si no está
     * disponible, devuelve silenciosamente el recognisor de plantillas.
     */
    fun optional(className: String?): InkRecognizer {
        if (className.isNullOrBlank()) return default()
        return runCatching {
            val type = Class.forName(className)
            val instance = type.getDeclaredConstructor().newInstance()
            instance as? InkRecognizer ?: default()
        }.getOrDefault(default())
    }
}
