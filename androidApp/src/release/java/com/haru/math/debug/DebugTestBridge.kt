package com.haru.math.debug

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** Comandos QA compartidos con la variante debug; en release nadie los emite. */
sealed interface DebugCommand {
    data class OpenLevel(val level: Int) : DebugCommand
    data object SolveCurrent : DebugCommand
    data class TestAvatarVoice(val speech: String) : DebugCommand
}

/** Stub no-op de release: mantiene la API publica que consume HaruMathApp. */
object DebugTestBridge {
    val commands: SharedFlow<DebugCommand> = MutableSharedFlow()

    @Suppress("UNUSED_PARAMETER")
    fun emit(command: DebugCommand) = Unit
}
