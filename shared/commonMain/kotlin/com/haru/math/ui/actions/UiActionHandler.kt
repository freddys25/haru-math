package com.haru.math.ui.actions

import com.haru.math.domain.tutor.TutorUiAction

/**
 * Manejador de acciones de interfaz pedagógica emitidas por el tutor socrático.
 * Estas acciones se traducen en señales visuales para la UI (resaltar objetos,
 * mostrar recta numérica, descomponer número, habilitar siguiente).
 *
 * El contrato base `TutorUiAction` ya está definido en `TutorModels.kt` y viaja
 * como campo `accion_ui` dentro de `TutorResponseSocratic`.
 */
object UiActionHandler {

    /**
     * Evalúa la acción de la respuesta socrática y devuelve la acción de UI
     * adecuada, aplicando el andamiaje por intentos fallidos.
     *
     * @param accionUi Acción cruda recibida del tutor (puede ser `habilitar_siguiente`).
     * @param intentosFallidos Número de intentos fallidos previos en este ejercicio.
     * @return La acción de UI a aplicar.
     */
    fun handle(
        accionUi: TutorUiAction,
        intentosFallidos: Int,
    ): TutorUiAction {
        val level = (intentosFallidos + 1).coerceIn(1, 3)
        return when (accionUi) {
            TutorUiAction.HABILITAR_SIGUIENTE -> {
                // Si el tutor pide "siguiente", respetamos el andamiaje actual:
                // si ya hay pista nivel 3, mostramos resaltar objetos; si es nivel 1, nada.
                when (level) {
                    1 -> TutorUiAction.NINGUNA
                    2 -> TutorUiAction.RESALTAR_OBJETOS
                    else -> TutorUiAction.DESCOMPONER_NUMERO
                }
            }
            else -> accionUi
        }
    }
}
