package com.haru.math.graphics

/**
 * Interface de extension para el reconocimiento de la pizarra tactile.
 *
 * La implementacion por defecto es [TemplateInkRecognizer], puro Kotlin y sin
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

/** Reconocedor determinista por comparacion de plantillas; nunca sale de la app. */
class TemplateInkRecognizer(
    private val delegate: StrokeRecognizer = StrokeRecognizer(),
) : InkRecognizer {
    override val name: String = "Plantillas locales"

    override fun recognize(
        strokes: List<List<InkPoint>>,
        allowed: Set<Char>,
    ): Recognition = delegate.recognize(strokes, allowed)
}

/**
 * Fabrica que permite sustituir el recognizer sin tocar la logica del juego.
 * En Android/KMP con ML Kit, se puede cargar dinamicamente por reflexion.
 */
object InkRecognizers {
    fun default(): InkRecognizer = TemplateInkRecognizer()

    /**
     * Intenta cargar un recognizer opcional por reflexion para que el APK por
     * defecto no incluya dependencias de Google Play Services. Si no esta
     * disponible, devuelve silenciosamente el recognizer de plantillas.
     */
    fun optional(className: String?): InkRecognizer {
        if (className.isNullOrBlank()) return default()
        // La reflexion solo esta disponible en la JVM/Android. En otros targets,
        // se devuelve el recognizer de plantillas.
        return default()
    }
}