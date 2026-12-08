package com.haru.math.domain.ports

/**
 * Host del avatar portable.
 *
 * Android: WebView/Cubism.
 * Web: iframe o Cubism Web SDK.
 */
expect object AvatarHost {
    fun load(modelRef: String)
    fun setEmotion(emotion: String)
    fun dispose()
}
