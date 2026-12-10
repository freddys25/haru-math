package com.haru.math

import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import androidx.core.content.ContextCompat
import com.haru.math.debug.DebugTestReceiver
import com.haru.math.state.AppContainer
import com.haru.math.ui.HaruMathApp
import com.haru.math.ui.theme.HaruTheme

class MainActivity : ComponentActivity() {

    private lateinit var container: AppContainer
    private var debugReceiver: DebugTestReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = AppContainer(this, this::lifecycleScope)
        registerDebugReceiver()
        setContent {
            HaruTheme {
                HaruMathApp(container)
            }
        }
    }

    private fun registerDebugReceiver() {
        if (!BuildConfig.DEBUG) return
        val receiver = DebugTestReceiver()
        val filter = IntentFilter().apply {
            addAction(DebugTestReceiver.ACTION_OPEN_LEVEL)
            addAction(DebugTestReceiver.ACTION_SOLVE_CURRENT)
            addAction(DebugTestReceiver.ACTION_TEST_AVATAR_VOICE)
        }
        ContextCompat.registerReceiver(
            this,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        debugReceiver = receiver
    }

    override fun onDestroy() {
        debugReceiver?.let { unregisterReceiver(it) }
        debugReceiver = null
        container.close()
        super.onDestroy()
    }
}
