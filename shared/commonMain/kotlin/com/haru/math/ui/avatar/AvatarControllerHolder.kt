package com.haru.math.ui.avatar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** Recuerda un controlador 2.5D real por composición. */
@Composable
fun rememberAvatarController(): AIAvatarController = remember { AIAvatarController() }
