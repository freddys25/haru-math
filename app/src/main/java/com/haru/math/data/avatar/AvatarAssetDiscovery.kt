package com.haru.math.data.avatar

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

data class AvatarInventory(
    /** Ruta relativa a assets/ del primer .model3.json encontrado, si existe. */
    val modelPath: String?,
    /** Todas las rutas de modelos encontradas (para diagnóstico). */
    val modelCandidates: List<String>,
    /** true cuando hay piezas PNG del rig en assets/avatar/piezas_rig/. */
    val hasRig: Boolean,
    /** Mapa de nombre de archivo (sin extensión) -> ruta relativa a assets/. */
    val parts: Map<String, String>,
)

/** Descubre en tiempo de ejecución qué avatar hay disponible dentro del APK. */
class AvatarAssetDiscovery(context: Context) {

    private val assets = context.applicationContext.assets

    fun scan(): AvatarInventory {
        val files = listAssets("avatar")
        val models = files.filter { it.endsWith(".model3.json", ignoreCase = true) }.sorted()
        val parts = files
            .filter { it.endsWith(".png", ignoreCase = true) }
            .associate { path ->
                val name = path.substringAfterLast('/').substringBeforeLast('.')
                name to path
            }
        return AvatarInventory(
            modelPath = models.firstOrNull(),
            modelCandidates = models,
            hasRig = files.any { it.startsWith("avatar/piezas_rig/") && it.endsWith(".png") },
            parts = parts,
        )
    }

    private fun listAssets(folder: String): List<String> {
        val result = mutableListOf<String>()
        val entries = runCatching { assets.list(folder) }.getOrNull() ?: return result
        entries.forEach { entry ->
            val path = "$folder/$entry"
            val children = runCatching { assets.list(path) }.getOrNull()
            if (children.isNullOrEmpty()) {
                result.add(path)
            } else {
                result.addAll(listAssets(path))
            }
        }
        return result
    }
}

/** Carga diferida de las piezas PNG del rig; las mantiene en memoria durante la sesión. */
class AvatarAssetRepository(context: Context) {

    private val assets = context.applicationContext.assets
    private val cache = mutableMapOf<String, ImageBitmap?>()

    fun bitmap(assetPath: String): ImageBitmap? = cache.getOrPut(assetPath) {
        runCatching {
            assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
    }
}
