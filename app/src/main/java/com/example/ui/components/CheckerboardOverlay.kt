package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas

/**
 * Genuine AMOLED checkerboard pixel-alternation mask.
 *
 * Uses a tiny tiled [BitmapShader] (2x2 or 4x4 physical pixels) with nearest-neighbor sampling
 * (zero filtering blur, zero per-frame allocations) where half the pixels are solid #000000 (off
 * on AMOLED panels) and the other half are transparent. Every shift cycle swaps [phase] so every
 * OLED subpixel gets a 50% rest duty cycle.
 */
@Composable
fun CheckerboardOverlay(
  enabled: Boolean,
  phase: Boolean,
  pixelSize: Int,
  modifier: Modifier = Modifier,
) {
  if (!enabled) return

  val tile = pixelSize.coerceIn(1, 3)
  val paint = remember(phase, tile) {
    val dim = tile * 2
    val bitmap = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
    val black = AndroidColor.BLACK
    val clear = AndroidColor.TRANSPARENT
    for (y in 0 until dim) {
      for (x in 0 until dim) {
        val isCellA = ((x / tile) + (y / tile)) % 2 == 0
        val maskPixel = if (phase) isCellA else !isCellA
        bitmap.setPixel(x, y, if (maskPixel) black else clear)
      }
    }
    Paint().apply {
      isAntiAlias = false
      isFilterBitmap = false
      isDither = false
      shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
  }

  Canvas(modifier = modifier) {
    drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
  }
}
