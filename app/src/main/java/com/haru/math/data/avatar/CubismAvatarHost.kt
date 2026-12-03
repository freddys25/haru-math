package com.haru.math.data.avatar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import com.haru.math.graphics.avatar.AvatarFrame
import org.json.JSONArray
import org.json.JSONObject

/**
 * Huésped WebView para un modelo Cubism (Live2D) ubicado en assets/avatar/.
 * Si no hay runtime o el modelo falla, avisa al Compose para que use el rig PNG
 * o, en último caso, el avatar procedural.
 */
@SuppressLint("SetJavaScriptEnabled")
class CubismAvatarHost(
    context: Context,
    private val candidates: List<String>,
    private val onResult: (Boolean, String) -> Unit,
) : WebView(context) {

    private var finished = false

    init {
        setBackgroundColor(Color.TRANSPARENT)
        settings.javaScriptEnabled = true
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        settings.domStorageEnabled = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true

        addJavascriptInterface(object {
            @JavascriptInterface
            fun onModelResult(success: Boolean, path: String) {
                post { onResult(success, path) }
            }

            @JavascriptInterface
            fun ready() {
                post { tryDetect() }
            }

            @JavascriptInterface
            fun postMessage(@Suppress("UNUSED_PARAMETER") message: String) {
                // Canal reservado para el bridge inverso JS -> nativo.
            }
        }, "Android")

        webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                finished = true
                tryDetect()
            }
        }
        loadUrl("file:///android_asset/avatar/avatar_host.html")
    }

    private fun tryDetect() {
        if (!finished) return
        // Las rutas del AssetManager son relativas a assets/. El HTML vive en assets/avatar/,
        // así que se entregan como URLs absolutas para que el runtime resuelva bien las texturas.
        val urls = candidates.map { "file:///android_asset/$it" }
        val list = JSONArray(urls).toString()
        evaluateJavascript("window.HaruModelCandidates=$list;HaruAvatarBridge.detectModel($list)", null)
    }

    fun bind(frame: AvatarFrame) {
        val json = JSONObject()
            .put("breath", frame.breath.toDouble())
            .put("eyeX", frame.eyeX.toDouble())
            .put("eyeY", frame.eyeY.toDouble())
            .put("mouthOpen", frame.mouthOpen.toDouble())
            .put("sway", frame.sway.toDouble())
            .put("headTilt", frame.headTilt.toDouble())
            .put("emotion", frame.emotion.tag)
            .toString()
        evaluateJavascript("HaruAvatarBridge.apply($json)", null)
    }
}
