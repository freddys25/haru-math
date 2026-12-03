package com.haru.math.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag

/**
 * Etiqueta estable para el QA físico por ADB: el orquestador localiza los nodos
 * con `uiautomator dump` y dibuja sobre la pizarra con gestos reales.
 *
 * `testTag` y `contentDescription` apuntan al mismo nombre para que el nodo sea
 * visible tanto a Compose Test como a la jerarquía de accesibilidad de Android.
 */
fun Modifier.qaTag(name: String): Modifier = semantics {
    testTag = name
    contentDescription = name
}
