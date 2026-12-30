package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale

// Flat solid translucent glass fills (1 single GPU quad — zero gradient shader overhead!)
private val DarkGlassFill = Color(0x20FFFFFF)
private val DarkGlassElevatedFill = Color(0x2CFFFFFF)
private val DarkGlassRim = Color(0x36FFFFFF)
private val DarkGlassElevatedRim = Color(0x52FFFFFF)

private val LightGlassFill = Color(0xD8FFFFFF)
private val LightGlassElevatedFill = Color(0xF0FFFFFF)
private val LightGlassRim = Color(0x408B95AB)
private val LightGlassElevatedRim = Color(0x5C8B95AB)

/**
 * Single-texture-blit Liquid Glass aurora background.
 * Uses non-blocking cache lookup and bakes off the main thread so startup
 * SurfaceSyncGroup transactions commit immediately with zero UI stall.
 */
@Composable
fun LiquidGlassBackground(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val baseColor = if (isDarkTheme) Color(0xFF05070E) else Color(0xFFF6F3EE)
    val bgBitmap by produceState(
        initialValue = TextureEngine.getCachedBackground(isDarkTheme),
        key1 = isDarkTheme,
    ) {
        if (value == null) {
            value = withContext(Dispatchers.Default) {
                TextureEngine.getBackground(isDarkTheme)
            }
        }
    }
    val readyBitmap = bgBitmap
    if (readyBitmap != null) {
        Image(
            bitmap = readyBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Low,
            modifier = modifier.fillMaxSize(),
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(baseColor),
        )
    }
}

/**
 * Zero-shader single-pass translucent Liquid Glass card modifier.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    isDarkTheme: Boolean,
    elevated: Boolean = false,
    borderWidth: Dp = 1.dp,
): Modifier {
    val fill = when {
        isDarkTheme && elevated -> DarkGlassElevatedFill
        isDarkTheme -> DarkGlassFill
        elevated -> LightGlassElevatedFill
        else -> LightGlassFill
    }
    val rim = when {
        isDarkTheme && elevated -> DarkGlassElevatedRim
        isDarkTheme -> DarkGlassRim
        elevated -> LightGlassElevatedRim
        else -> LightGlassRim
    }
    return this
        .clip(shape)
        .background(fill)
        .border(width = borderWidth, color = rim, shape = shape)
}

/**
 * Fast cached Coil request used ONLY for external user-picked Photo Picker URIs.
 */
@Composable
fun rememberCrispImageRequest(
    context: Context,
    model: Any?,
    widthDp: Dp,
    heightDp: Dp,
): ImageRequest {
    val density = LocalDensity.current
    val widthPx = with(density) { widthDp.roundToPx().coerceAtLeast(120) }
    val heightPx = with(density) { heightDp.roundToPx().coerceAtLeast(120) }
    return remember(context, model, widthPx, heightPx) {
        ImageRequest.Builder(context)
            .data(model)
            .size(widthPx, heightPx)
            .scale(Scale.FILL)
            .precision(Precision.INEXACT)
            .allowRgb565(false)
            .allowHardware(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(false)
            .build()
    }
}
