package com.m7md.wallrotator.engine

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.graphics.Typeface
import android.os.Build
import com.m7md.wallrotator.core.model.ClockFontStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Variable-font typefaces: Typeface.Builder + setFontVariationSettings("'wght' W, 'wdth' D").
 * Fonts missing from the APK fall back to a system family.
 */
@Singleton
class ClockFontProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private data class CacheKey(val style: ClockFontStyle, val weight: Int, val width: Int)

    private val lock = Any()
    private val resolvedFiles = HashMap<String, File?>()
    private val typefaces = LinkedHashMap<CacheKey, Typeface>()

    fun prewarm() {
        ClockFontStyle.entries.map { it.fontResName }.distinct().forEach { fontFile(it) }
    }

    fun isBundled(style: ClockFontStyle): Boolean = fontFile(style.fontResName) != null

    fun typeface(style: ClockFontStyle, weight: Int, widthAxis: Float): Typeface {
        val key = CacheKey(
            style = style,
            weight = quantizeWeight(weight.coerceIn(style.minWeight, style.maxWeight)),
            width = widthAxis.roundToInt().coerceIn(MIN_WIDTH_AXIS, MAX_WIDTH_AXIS),
        )
        val cached = synchronized(lock) { typefaces[key] }
        if (cached != null) return cached
        val built = build(key)
        synchronized(lock) {
            if (typefaces.size >= MAX_CACHED_TYPEFACES) {
                val oldest = typefaces.keys.firstOrNull()
                if (oldest != null) typefaces.remove(oldest)
            }
            typefaces[key] = built
        }
        return built
    }

    private fun build(key: CacheKey): Typeface {
        val file = fontFile(key.style.fontResName)
        if (file != null) {
            val variable = runCatching {
                Typeface.Builder(file)
                    .setFontVariationSettings("'wght' ${key.weight}, 'wdth' ${key.width}")
                    .setFallback(key.style.fallbackFamily)
                    .build()
            }.getOrNull()
            if (variable != null) return variable
        }
        return systemFallback(key.style, key.weight)
    }

    private fun systemFallback(style: ClockFontStyle, weight: Int): Typeface {
        val base = Typeface.create(style.fallbackFamily, Typeface.NORMAL)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(base, weight.coerceIn(1, 1000), false)
        } else {
            base
        }
    }

    private fun fontFile(resName: String): File? {
        synchronized(lock) {
            if (resolvedFiles.containsKey(resName)) return resolvedFiles[resName]
            val file = extract(resName)
            resolvedFiles[resName] = file
            return file
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun extract(resName: String): File? {
        val id = context.resources.getIdentifier(resName, "font", context.packageName)
        if (id == 0) return null
        val dir = File(context.noBackupFilesDir, FONT_DIR).apply { mkdirs() }
        val target = File(dir, "$resName-${installStamp()}.ttf")
        if (target.length() > 0L) return target
        dir.listFiles()?.filter { it.name.startsWith("$resName-") }?.forEach { it.delete() }
        val partial = File(dir, "$resName.part")
        return try {
            context.resources.openRawResource(id).use { input ->
                partial.outputStream().use { output -> input.copyTo(output) }
            }
            if (partial.renameTo(target)) target else null
        } catch (_: IOException) {
            partial.delete()
            null
        } catch (_: Resources.NotFoundException) {
            partial.delete()
            null
        }
    }

    private fun installStamp(): Long = runCatching {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
    }.getOrDefault(0L)

    private fun quantizeWeight(weight: Int): Int = (weight / WEIGHT_STEP) * WEIGHT_STEP

    companion object {
        const val DEFAULT_WIDTH_AXIS: Float = 100f
        const val MIN_WIDTH_AXIS: Int = 25
        const val MAX_WIDTH_AXIS: Int = 151
        private const val WEIGHT_STEP = 10
        private const val MAX_CACHED_TYPEFACES = 48
        private const val FONT_DIR = "clock_fonts"
    }
}
