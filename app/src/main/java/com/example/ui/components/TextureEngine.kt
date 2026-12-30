package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.R
import com.example.model.GradePreset
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * CapCut-style pre-baked GPU texture cache:
 * - Decodes bundled drawables with inScaled = false (never upscaled 3x by mdpi density rules)
 * - Uses RGB_565 for opaque photos (50% less GPU RAM & memory bandwidth, so higher resolution runs faster!)
 * - Pre-bakes ColorMatrix grades directly into cached RGB bitmaps (zero runtime saveLayer cost!)
 * - Pre-bakes crisp 540x1170 Dark & Light Liquid Glass aurora backgrounds into 1 single hardware blit
 */
object TextureEngine {

    private val thumbCache = ConcurrentHashMap<String, ImageBitmap>()
    private val rawCache = ConcurrentHashMap<Int, Bitmap>()
    private val bgCache = ConcurrentHashMap<Boolean, ImageBitmap>()
    private val bgLock = Any()
    private val thumbLock = Any()
    private val executor = Executors.newSingleThreadExecutor()

    private fun gradeKey(@DrawableRes resId: Int, grade: GradePreset, targetW: Int): String {
        return "${resId}_${grade.name}_$targetW"
    }

    /**
     * Pre-bakes all bundled backgrounds, avatar, Shorts, and Long Video textures off the main thread.
     * Delays briefly after first-frame background warm-up so SurfaceSyncGroup commits instantly.
     */
    fun warmUp(context: Context) {
        val appCtx = context.applicationContext
        executor.execute {
            getBackground(isDarkTheme = true)
            getBackground(isDarkTheme = false)
            // Yield so the Activity's initial SurfaceSyncGroup frame never contends with JPEG decoding
            try {
                Thread.sleep(250)
            } catch (_: InterruptedException) {
                return@execute
            }
            getThumbnail(appCtx, R.drawable.img_creator_avatar_1798554800249, GradePreset.NATURAL, 512)

            val thumbs = listOf(
                R.drawable.img_thumb_neon_city_1798554800357,
                R.drawable.img_thumb_coastal_sunset_1798554802081,
                R.drawable.img_thumb_studio_craft_1798554802510,
            )
            thumbs.forEach { resId ->
                GradePreset.entries.forEach { grade ->
                    getThumbnail(appCtx, resId, grade, 540)
                }
                getThumbnail(appCtx, resId, GradePreset.NATURAL, 720)
            }
        }
    }

    /**
     * Non-blocking lookup so the very first UI frame never waits on off-thread gradient baking.
     */
    fun getCachedBackground(isDarkTheme: Boolean): ImageBitmap? = bgCache[isDarkTheme]

    /**
     * Returns a single crisp 540x1170 pre-baked Liquid Glass aurora background texture.
     * Uses its own lock so it is never stalled by thumbnail JPEG decoding.
     */
    fun getBackground(isDarkTheme: Boolean): ImageBitmap {
        bgCache[isDarkTheme]?.let { return it }
        synchronized(bgLock) {
            bgCache[isDarkTheme]?.let { return it }
            val w = 540
            val h = 1170
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

            // Base smooth gradient
            paint.shader = if (isDarkTheme) {
                LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(0xFF05070E.toInt(), 0xFF090D18.toInt(), 0xFF0A0F1D.toInt(), 0xFF05070E.toInt()),
                    floatArrayOf(0f, 0.35f, 0.72f, 1f),
                    Shader.TileMode.CLAMP,
                )
            } else {
                LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(0xFFF6F3EE.toInt(), 0xFFEEECE7.toInt(), 0xFFE5EAF2.toInt(), 0xFFEDE8E2.toInt()),
                    floatArrayOf(0f, 0.35f, 0.72f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

            // Bake 4 velvety aurora orbs directly into the single background texture
            val orbs = if (isDarkTheme) {
                listOf(
                    Triple(w * 0.14f, h * 0.12f, 0x802B4380.toInt() to w * 0.90f),
                    Triple(w * 0.88f, h * 0.24f, 0x587D5C43.toInt() to w * 0.82f),
                    Triple(w * 0.20f, h * 0.62f, 0x5E4A316E.toInt() to w * 0.86f),
                    Triple(w * 0.82f, h * 0.84f, 0x583E6F8E.toInt() to w * 0.84f),
                )
            } else {
                listOf(
                    Triple(w * 0.14f, h * 0.12f, 0x999AC0EA.toInt() to w * 0.92f),
                    Triple(w * 0.88f, h * 0.24f, 0x9CE7C798.toInt() to w * 0.84f),
                    Triple(w * 0.20f, h * 0.62f, 0x7DC2B4E6.toInt() to w * 0.88f),
                    Triple(w * 0.82f, h * 0.84f, 0x6DEBC1CD.toInt() to w * 0.84f),
                )
            }
            orbs.forEach { (cx, cy, spec) ->
                paint.shader = RadialGradient(
                    cx, cy, spec.second,
                    spec.first, 0x00000000,
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            }

            bmp.prepareToDraw()
            val imageBitmap = bmp.asImageBitmap()
            bgCache[isDarkTheme] = imageBitmap
            return imageBitmap
        }
    }

    /**
     * Returns an instant, pre-graded RGB_565 ImageBitmap at crisp target width.
     * Halves GPU memory footprint vs ARGB_8888 and avoids all runtime ColorFilter saveLayers.
     */
    fun getThumbnail(
        context: Context,
        @DrawableRes resId: Int,
        grade: GradePreset,
        targetWidthPx: Int = 540,
    ): ImageBitmap {
        val key = gradeKey(resId, grade, targetWidthPx)
        thumbCache[key]?.let { return it }

        synchronized(thumbLock) {
            thumbCache[key]?.let { return it }

            val raw = rawCache[resId] ?: run {
                val opts = BitmapFactory.Options().apply {
                    inScaled = false // Critical: disable 3x mdpi auto-upscale!
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val decoded = BitmapFactory.decodeResource(context.resources, resId, opts)
                val maxW = 720
                val capped = if (decoded.width > maxW) {
                    val h = (decoded.height.toFloat() * maxW / decoded.width).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(decoded, maxW, h, true).also {
                        if (it !== decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }
                rawCache[resId] = capped
                capped
            }

            val sized = if (raw.width > targetWidthPx) {
                val h = (raw.height.toFloat() * targetWidthPx / raw.width).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(raw, targetWidthPx, h, true)
            } else {
                raw
            }

            val bakedBitmap = if (grade == GradePreset.NATURAL) {
                sized
            } else {
                val out = Bitmap.createBitmap(sized.width, sized.height, Bitmap.Config.RGB_565)
                val canvas = Canvas(out)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = ColorMatrixColorFilter(androidMatrixForGrade(grade))
                }
                canvas.drawBitmap(sized, 0f, 0f, paint)
                if (sized !== raw) sized.recycle()
                out
            }

            bakedBitmap.prepareToDraw()
            val imageBitmap = bakedBitmap.asImageBitmap()
            thumbCache[key] = imageBitmap
            return imageBitmap
        }
    }

    private fun androidMatrixForGrade(preset: GradePreset): ColorMatrix {
        return when (preset) {
            GradePreset.NATURAL -> ColorMatrix()
            GradePreset.NOIR -> ColorMatrix().apply { setSaturation(0f) }
            GradePreset.CINEMA_COOL -> ColorMatrix(
                floatArrayOf(
                    0.82f, 0f, 0f, 0f, -10f,
                    0f, 1.04f, 0f, 0f, 6f,
                    0f, 0f, 1.22f, 0f, 16f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            GradePreset.GOLDEN -> ColorMatrix(
                floatArrayOf(
                    1.14f, 0f, 0f, 0f, 12f,
                    0f, 1.02f, 0f, 0f, 4f,
                    0f, 0f, 0.80f, 0f, -10f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
        }
    }
}
