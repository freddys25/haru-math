package com.haru.math.domain.ports

/**
 * Contrato portable para abrir enlaces externos. La implementacion concreta
 * se invoca desde la UI con el contexto disponible en cada plataforma.
 */
expect fun openExternalLink(url: String, context: Any? = null)