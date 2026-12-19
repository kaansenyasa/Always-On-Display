package com.example.dream

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.service.dreams.DreamService
import android.view.View
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.BurnInMode
import com.example.data.ClockSettings
import com.example.data.DeviceTelemetry
import com.example.data.SettingsRepository
import com.example.data.WeatherRepository
import com.example.ui.BurnInMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Official zero-permission Android Screen Saver (DreamService) that launches automatically when
 * plugged into a charger. Uses a tiny native Canvas view for minimal RAM/APK footprint and
 * identical AMOLED burn-in protection (orbital drift + alternating checkerboard pixel mask).
 */
class ChargingDreamService : DreamService() {
  private var dreamView: ChargingClockDreamView? = null

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    isInteractive = false
    isFullscreen = true
    isScreenBright = false

    val view = ChargingClockDreamView(this)
    dreamView = view
    setContentView(view)
  }

  override fun onDreamingStarted() {
    super.onDreamingStarted()
    dreamView?.start()
  }

  override fun onDreamingStopped() {
    dreamView?.stop()
    super.onDreamingStopped()
  }

  override fun onDetachedFromWindow() {
    dreamView?.stop()
    dreamView = null
    super.onDetachedFromWindow()
  }
}

private class ChargingClockDreamView(context: Context) : View(context) {
  private val settingsRepo = SettingsRepository(context)
  private val weatherRepo = WeatherRepository(context)
  private val handler = Handler(Looper.getMainLooper())
  private val locale = Locale.forLanguageTag("tr-TR")

  private var settings: ClockSettings = settingsRepo.settings.value
  private var batteryInfo = DeviceTelemetry.readBatteryInfo(context)
  private var nextAlarm: String? = DeviceTelemetry.readNextAlarmTime(context, settings.use24Hour)
  private var cachedWeather = weatherRepo.loadCachedWeather()

  private var burnInStep = 0L
  private var checkerPhase = false
  private var lastShiftMillis = System.currentTimeMillis()
  private var running = false

  private val outfitTypeface: Typeface =
    ResourcesCompat.getFont(context, R.font.outfit) ?: Typeface.DEFAULT
  private val interTypeface: Typeface =
    ResourcesCompat.getFont(context, R.font.inter) ?: Typeface.DEFAULT

  private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    typeface = outfitTypeface
    textAlign = Paint.Align.CENTER
    fontFeatureSettings = "tnum"
  }

  private val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    typeface = interTypeface
    textAlign = Paint.Align.CENTER
    fontFeatureSettings = "tnum"
  }

  private var checkerPaintA: Paint? = null
  private var checkerPaintB: Paint? = null
  private var currentCheckerPixelSize = -1

  private val batteryReceiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
      batteryInfo = DeviceTelemetry.readBatteryInfo(ctx, intent)
      invalidate()
    }
  }

  private val tickRunnable = object : Runnable {
    override fun run() {
      if (!running) return
      val now = System.currentTimeMillis()
      settingsRepo.reload()
      settings = settingsRepo.settings.value
      nextAlarm = DeviceTelemetry.readNextAlarmTime(context, settings.use24Hour)
      cachedWeather = weatherRepo.loadCachedWeather()

      val intervalMs = settings.shiftIntervalSeconds.coerceIn(10, 300) * 1000L
      if (settings.burnInMode != BurnInMode.OFF && now - lastShiftMillis >= intervalMs) {
        lastShiftMillis = now
        if (settings.burnInMode == BurnInMode.DRIFT || settings.burnInMode == BurnInMode.HYBRID) {
          burnInStep += 1L
        }
        if (settings.burnInMode == BurnInMode.CHECKERBOARD || settings.burnInMode == BurnInMode.HYBRID) {
          checkerPhase = !checkerPhase
        }
      }

      invalidate()
      val nextDelay = if (settings.showSeconds) {
        1000L - (now % 1000L)
      } else {
        (60_000L - (now % 60_000L)).coerceIn(1000L, 15_000L)
      }
      handler.postDelayed(this, nextDelay)
    }
  }

  fun start() {
    if (running) return
    running = true
    settingsRepo.reload()
    settings = settingsRepo.settings.value
    batteryInfo = DeviceTelemetry.readBatteryInfo(context)
    cachedWeather = weatherRepo.loadCachedWeather()
    runCatching {
      context.registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }
    handler.removeCallbacks(tickRunnable)
    handler.post(tickRunnable)
  }

  fun stop() {
    if (!running) return
    running = false
    handler.removeCallbacks(tickRunnable)
    runCatching { context.unregisterReceiver(batteryReceiver) }
  }

  private fun ensureCheckerPaints(pixelSize: Int) {
    val tile = pixelSize.coerceIn(1, 2)
    if (tile == currentCheckerPixelSize && checkerPaintA != null && checkerPaintB != null) return
    currentCheckerPixelSize = tile
    val dim = tile * 2
    checkerPaintA = createCheckerPaint(dim, tile, phase = true)
    checkerPaintB = createCheckerPaint(dim, tile, phase = false)
  }

  private fun createCheckerPaint(dim: Int, tile: Int, phase: Boolean): Paint {
    val bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
    for (y in 0 until dim) {
      for (x in 0 until dim) {
        val isA = ((x / tile) + (y / tile)) % 2 == 0
        val mask = if (phase) isA else !isA
        bmp.setPixel(x, y, if (mask) Color.BLACK else Color.TRANSPARENT)
      }
    }
    return Paint().apply {
      isAntiAlias = false
      isFilterBitmap = false
      isDither = false
      shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    // Pure OLED pitch black
    canvas.drawColor(Color.BLACK)

    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f) return

    val isLandscape = w > h
    val brightnessAlpha = (settings.brightnessLevel.coerceIn(0.14f, 1.0f) * 255).toInt()
    val metaAlpha = (settings.brightnessLevel.coerceIn(0.14f, 1.0f) * 0.68f * 255).toInt()

    val basePx = if (isLandscape) minOf(h * 0.42f, w * 0.22f) else minOf(w * 0.26f, h * 0.14f)
    clockPaint.textSize = basePx * settings.clockSize.scaleFactor
    clockPaint.color = Color.argb(brightnessAlpha, 255, 255, 255)

    metaPaint.textSize = (if (isLandscape) h * 0.045f else w * 0.040f).coerceIn(28f, 48f)
    metaPaint.color = Color.argb(metaAlpha, 255, 255, 255)

    val driftEnabled =
      settings.burnInMode == BurnInMode.DRIFT || settings.burnInMode == BurnInMode.HYBRID
    val (normX, normY) = if (driftEnabled) BurnInMath.normalizedOffset(burnInStep) else 0f to 0f
    val maxDriftX = if (isLandscape) w * 0.14f else w * 0.08f
    val maxDriftY = if (isLandscape) h * 0.12f else h * 0.18f

    val centerX = (w / 2f) + (maxDriftX * normX)
    val centerY = (h / 2f) + (maxDriftY * normY)

    val now = Date(System.currentTimeMillis())
    val pattern = when {
      settings.use24Hour && settings.showSeconds -> "HH:mm:ss"
      settings.use24Hour -> "HH:mm"
      settings.showSeconds -> "h:mm:ss a"
      else -> "h:mm a"
    }
    val timeText = SimpleDateFormat(pattern, locale).format(now)
    val fm = clockPaint.fontMetrics
    val textBaseline = centerY - (fm.ascent + fm.descent) / 2f - (metaPaint.textSize * 0.65f)
    canvas.drawText(timeText, centerX, textBaseline, clockPaint)

    val parts = buildList {
      if (settings.showDate) {
        add(SimpleDateFormat("EEE, d MMM", locale).format(now))
      }
      val chargePrefix = if (batteryInfo.isCharging && !batteryInfo.isFull) "⚡ " else ""
      add("$chargePrefix%${batteryInfo.levelPercent}")
      if (settings.showWeather && settings.hasLocation) {
        cachedWeather?.let { weather ->
          add(weather.formattedTemp(settings.useFahrenheit))
        }
      }
      if (settings.showNextAlarm && nextAlarm != null) {
        add("⏰ $nextAlarm")
      }
    }
    val metaLine = parts.joinToString("   ·   ")
    canvas.drawText(metaLine, centerX, textBaseline + metaPaint.textSize * 1.9f, metaPaint)

    // Genuine checkerboard pixel alternation mask on AMOLED
    val checkerEnabled =
      settings.burnInMode == BurnInMode.CHECKERBOARD || settings.burnInMode == BurnInMode.HYBRID
    if (checkerEnabled) {
      ensureCheckerPaints(settings.checkerboardPixelSize)
      val mask = if (checkerPhase) checkerPaintA else checkerPaintB
      if (mask != null) {
        canvas.drawRect(0f, 0f, w, h, mask)
      }
    }
  }
}
