package com.example.ui

import kotlin.math.cos
import kotlin.math.sin

object BurnInMath {
  /**
   * Computes a quasi-periodic Lissajous offset in [-1f, 1f] x [-1f, 1f] so the clock gradually
   * visits the full safe area without repeatedly hammering the same OLED subpixels.
   */
  fun normalizedOffset(step: Long): Pair<Float, Float> {
    if (step == 0L) return 0f to 0f
    val x = sin(step * 1.13).toFloat() * 0.85f + cos(step * 0.37).toFloat() * 0.15f
    val y = cos(step * 0.79).toFloat() * 0.85f + sin(step * 0.29).toFloat() * 0.15f
    return x.coerceIn(-1f, 1f) to y.coerceIn(-1f, 1f)
  }
}
