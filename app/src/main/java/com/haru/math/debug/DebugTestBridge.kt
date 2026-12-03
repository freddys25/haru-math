package com.haru.math.debug

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Comandos QA que viajan del BroadcastReceiver al composable que duele la navegación. */
sealed interface DebugCommand {
    data class OpenLevel(val level: Int) : DebugCommand
    data object SolveCurrent : DebugCommand
    data class TestAvatarVoice(val speech: String) : DebugCommand
}

/**
 * Puente en memoria, sin persistencia. El receiver solo existe en DEBUG, pero el
 * buffer permite que un comando emitido justo al arrancar no se pierda.
 */
object DebugTestBridge {
    private val _commands = MutableSharedFlow<DebugCommand>(extraBufferCapacity = 16)
    val commands: SharedFlow<DebugCommand> = _commands.asSharedFlow()

    fun emit(command: DebugCommand) {
        _commands.tryEmit(command)
    }
}
