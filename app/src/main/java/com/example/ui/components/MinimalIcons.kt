package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.data.WeatherCondition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ultra-lightweight pure Canvas icons drawn in monochrome white to match the AMOLED aesthetic
 * without bundling material-icons-extended (~10MB savings).
 */
@Composable
fun BatteryGlyph(
  levelPercent: Int,
  isCharging: Boolean,
  tint: Color,
  contentDescription: String?,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier =
      if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
      } else {
        modifier
      }
  ) {
    val stroke = size.height * 0.11f
    val capWidth = size.width * 0.08f
    val bodyWidth = size.width - capWidth - stroke
    val bodyHeight = size.height - stroke
    val corner = bodyHeight * 0.22f

    // Outer battery shell
    drawRoundRect(
      color = tint.copy(alpha = tint.alpha * 0.85f),
      topLeft = Offset(stroke / 2f, stroke / 2f),
      size = Size(bodyWidth, bodyHeight),
      cornerRadius = CornerRadius(corner, corner),
      style = Stroke(width = stroke),
    )

    // Positive terminal cap
    val capHeight = bodyHeight * 0.42f
    drawRoundRect(
      color = tint.copy(alpha = tint.alpha * 0.75f),
      topLeft = Offset(bodyWidth + stroke * 0.9f, (size.height - capHeight) / 2f),
      size = Size(capWidth * 0.8f, capHeight),
      cornerRadius = CornerRadius(capWidth * 0.4f, capWidth * 0.4f),
    )

    // Inner charge fill bar
    val innerPad = stroke * 1.45f
    val maxFillW = (bodyWidth - innerPad * 2f).coerceAtLeast(0f)
    val fillW = maxFillW * (levelPercent.coerceIn(0, 100) / 100f)
    val fillH = (bodyHeight - innerPad * 2f).coerceAtLeast(0f)
    if (fillW > 0.5f) {
      drawRoundRect(
        color = tint.copy(alpha = if (isCharging) tint.alpha else tint.alpha * 0.85f),
        topLeft = Offset(stroke / 2f + innerPad, stroke / 2f + innerPad),
        size = Size(fillW, fillH),
        cornerRadius = CornerRadius(corner * 0.45f, corner * 0.45f),
      )
    }
  }
}

@Composable
fun ChargingBoltGlyph(
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val path = Path().apply {
      moveTo(w * 0.58f, h * 0.06f)
      lineTo(w * 0.18f, h * 0.54f)
      lineTo(w * 0.48f, h * 0.54f)
      lineTo(w * 0.40f, h * 0.94f)
      lineTo(w * 0.82f, h * 0.44f)
      lineTo(w * 0.52f, h * 0.44f)
      close()
    }
    drawPath(path, color = tint)
  }
}

@Composable
fun AlarmGlyph(
  tint: Color,
  contentDescription: String?,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier =
      if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
      } else {
        modifier
      }
  ) {
    val w = size.width
    val h = size.height
    val stroke = (w.coerceAtMost(h) * 0.10f).coerceAtLeast(1.2f)
    val style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

    // Bell dome
    val path = Path().apply {
      moveTo(w * 0.20f, h * 0.72f)
      lineTo(w * 0.25f, h * 0.44f)
      cubicTo(w * 0.25f, h * 0.20f, w * 0.75f, h * 0.20f, w * 0.75f, h * 0.44f)
      lineTo(w * 0.80f, h * 0.72f)
      close()
    }
    drawPath(path, color = tint, style = style)
    // Clapper arc
    drawLine(
      color = tint,
      start = Offset(w * 0.42f, h * 0.86f),
      end = Offset(w * 0.58f, h * 0.86f),
      strokeWidth = stroke,
      cap = StrokeCap.Round,
    )
    // Top knob
    drawCircle(color = tint, radius = stroke * 0.7f, center = Offset(w * 0.50f, h * 0.16f))
  }
}

@Composable
fun WeatherGlyph(
  condition: WeatherCondition,
  isDay: Boolean,
  tint: Color,
  contentDescription: String?,
  modifier: Modifier = Modifier,
) {
  Canvas(
    modifier =
      if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
      } else {
        modifier
      }
  ) {
    val w = size.width
    val h = size.height
    val s = w.coerceAtMost(h)
    val strokeWidth = (s * 0.085f).coerceAtLeast(1.4f)
    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun drawCloud(offsetY: Float = 0f, scale: Float = 1f) {
      val cx = w * 0.5f
      val cy = h * (0.56f + offsetY)
      val r = s * 0.18f * scale
      val path = Path().apply {
        moveTo(cx - r * 1.4f, cy + r * 0.65f)
        lineTo(cx + r * 1.35f, cy + r * 0.65f)
        cubicTo(
          cx + r * 2.0f, cy + r * 0.65f,
          cx + r * 2.0f, cy - r * 0.25f,
          cx + r * 1.15f, cy - r * 0.30f,
        )
        cubicTo(
          cx + r * 1.05f, cy - r * 1.35f,
          cx - r * 0.55f, cy - r * 1.35f,
          cx - r * 0.75f, cy - r * 0.45f,
        )
        cubicTo(
          cx - r * 1.85f, cy - r * 0.45f,
          cx - r * 2.0f, cy + r * 0.65f,
          cx - r * 1.4f, cy + r * 0.65f,
        )
        close()
      }
      drawPath(path, color = tint, style = stroke)
    }

    fun drawSun(center: Offset, radius: Float, rayInner: Float, rayOuter: Float) {
      drawCircle(color = tint, radius = radius, center = center, style = stroke)
      for (i in 0 until 8) {
        val angle = (i * 45.0) * PI / 180.0
        val sx = center.x + cos(angle).toFloat() * rayInner
        val sy = center.y + sin(angle).toFloat() * rayInner
        val ex = center.x + cos(angle).toFloat() * rayOuter
        val ey = center.y + sin(angle).toFloat() * rayOuter
        drawLine(tint, Offset(sx, sy), Offset(ex, ey), strokeWidth = strokeWidth, cap = StrokeCap.Round)
      }
    }

    fun drawMoon() {
      val path = Path().apply {
        moveTo(w * 0.66f, h * 0.22f)
        cubicTo(w * 0.40f, h * 0.16f, w * 0.20f, h * 0.38f, w * 0.26f, h * 0.64f)
        cubicTo(w * 0.32f, h * 0.86f, w * 0.62f, h * 0.90f, w * 0.78f, h * 0.70f)
        cubicTo(w * 0.56f, h * 0.74f, w * 0.40f, h * 0.54f, w * 0.48f, h * 0.34f)
        cubicTo(w * 0.52f, h * 0.26f, w * 0.58f, h * 0.23f, w * 0.66f, h * 0.22f)
        close()
      }
      drawPath(path, color = tint, style = stroke)
    }

    when (condition) {
      WeatherCondition.CLEAR -> {
        if (isDay) {
          drawSun(Offset(w * 0.5f, h * 0.5f), s * 0.19f, s * 0.29f, s * 0.39f)
        } else {
          drawMoon()
        }
      }
      WeatherCondition.PARTLY_CLOUDY -> {
        if (isDay) {
          drawSun(Offset(w * 0.65f, h * 0.34f), s * 0.12f, s * 0.19f, s * 0.25f)
        }
        drawCloud(offsetY = 0.08f, scale = 0.9f)
      }
      WeatherCondition.CLOUDY -> {
        drawCloud(offsetY = 0.02f, scale = 1.0f)
      }
      WeatherCondition.FOG -> {
        drawCloud(offsetY = -0.10f, scale = 0.85f)
        drawLine(tint, Offset(w * 0.20f, h * 0.70f), Offset(w * 0.80f, h * 0.70f), strokeWidth, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.28f, h * 0.84f), Offset(w * 0.72f, h * 0.84f), strokeWidth, StrokeCap.Round)
      }
      WeatherCondition.DRIZZLE -> {
        drawCloud(offsetY = -0.12f, scale = 0.88f)
        drawCircle(tint, strokeWidth * 0.7f, Offset(w * 0.34f, h * 0.78f))
        drawCircle(tint, strokeWidth * 0.7f, Offset(w * 0.52f, h * 0.85f))
        drawCircle(tint, strokeWidth * 0.7f, Offset(w * 0.68f, h * 0.78f))
      }
      WeatherCondition.RAIN -> {
        drawCloud(offsetY = -0.12f, scale = 0.88f)
        drawLine(tint, Offset(w * 0.34f, h * 0.72f), Offset(w * 0.28f, h * 0.88f), strokeWidth, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.52f, h * 0.72f), Offset(w * 0.46f, h * 0.88f), strokeWidth, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.70f, h * 0.72f), Offset(w * 0.64f, h * 0.88f), strokeWidth, StrokeCap.Round)
      }
      WeatherCondition.SNOW -> {
        drawCloud(offsetY = -0.12f, scale = 0.88f)
        drawCircle(tint, strokeWidth * 0.95f, Offset(w * 0.33f, h * 0.78f))
        drawCircle(tint, strokeWidth * 0.95f, Offset(w * 0.52f, h * 0.86f))
        drawCircle(tint, strokeWidth * 0.95f, Offset(w * 0.69f, h * 0.78f))
      }
      WeatherCondition.THUNDER -> {
        drawCloud(offsetY = -0.14f, scale = 0.88f)
        val bolt = Path().apply {
          moveTo(w * 0.54f, h * 0.62f)
          lineTo(w * 0.40f, h * 0.78f)
          lineTo(w * 0.52f, h * 0.78f)
          lineTo(w * 0.46f, h * 0.94f)
        }
        drawPath(bolt, color = tint, style = stroke)
      }
    }
  }
}

@Composable
fun CheckerboardGlyph(
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val cells = 4
    val stepX = size.width / cells
    val stepY = size.height / cells
    for (r in 0 until cells) {
      for (c in 0 until cells) {
        if ((r + c) % 2 == 0) {
          drawRect(
            color = tint,
            topLeft = Offset(c * stepX, r * stepY),
            size = Size(stepX, stepY),
          )
        }
      }
    }
  }
}

@Composable
fun DriftGlyph(
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val stroke = (w * 0.09f).coerceAtLeast(1.4f)
    val style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawLine(tint, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.86f), stroke, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.14f, h * 0.5f), Offset(w * 0.86f, h * 0.5f), stroke, StrokeCap.Round)
    val top = Path().apply {
      moveTo(w * 0.36f, h * 0.28f)
      lineTo(w * 0.5f, h * 0.14f)
      lineTo(w * 0.64f, h * 0.28f)
    }
    val bottom = Path().apply {
      moveTo(w * 0.36f, h * 0.72f)
      lineTo(w * 0.5f, h * 0.86f)
      lineTo(w * 0.64f, h * 0.72f)
    }
    drawPath(top, tint, style = style)
    drawPath(bottom, tint, style = style)
  }
}
