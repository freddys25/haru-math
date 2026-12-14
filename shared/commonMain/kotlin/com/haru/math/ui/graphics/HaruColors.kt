package com.haru.math.ui.graphics

import androidx.compose.ui.graphics.Color

// Paleta canonica (ver .antigravity/conventions.md seccion 3.1).
val HaruGreen = Color(0xFF58CC02)
val HaruGreenShadow = Color(0xFF46A302)
val HaruBlue = Color(0xFF1CB0F6)
val HaruBlueShadow = Color(0xFF1899D6)
val HaruOrange = Color(0xFFFF9600)
val HaruOrangeShadow = Color(0xFFCC7800)
val HaruYellow = Color(0xFFFFC800)
val HaruYellowShadow = Color(0xFFE5B400)
val HaruCoral = Color(0xFFFF4B4B)
val HaruCoralShadow = Color(0xFFEA2B2B)
val HaruPurple = Color(0xFFCE82FF)
val HaruPurpleShadow = Color(0xFFA568CC)
val HaruDeepBlue = Color(0xFF2B70C9)
val HaruBackground = Color(0xFFF7F9FA)
val HaruCard = Color(0xFFFFFFFF)

/** Texto canonico de la interfaz. */
val HaruInk = Color(0xFF3C3C3C)

/** Texto secundario legible sobre fondo claro. */
val HaruTextMuted = Color(0xFF777777)

/** Nodo bloqueado, pista de progreso y bordes neutros. */
val HaruLocked = Color(0xFFE5E5E5)

/**
 * Alias historico de [HaruLocked]. Se conserva porque el mapa y el boton
 * deshabilitado ya lo usan como gris neutro.
 */
val HaruMuted = HaruLocked

/** Fondo suave para tarjetas de informacion. */
val HaruBlueSoft = Color(0xFFEAF6FF)

/** Fondo suave para aciertos. */
val HaruGreenSoft = Color(0xFFE8F6D8)

/** Fondo suave para avisos y errores amables. */
val HaruWarmSoft = Color(0xFFFFF1D6)
