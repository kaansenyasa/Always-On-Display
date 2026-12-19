package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class PlugType {
  NONE,
  AC,
  USB,
  WIRELESS,
}

data class BatteryInfo(
  val levelPercent: Int = 0,
  val isCharging: Boolean = false,
  val isFull: Boolean = false,
  val plugType: PlugType = PlugType.NONE,
  val temperatureC: Double? = null,
)

object DeviceTelemetry {

  fun readBatteryInfo(context: Context, intent: Intent? = null): BatteryInfo {
    val batteryIntent =
      intent ?: context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    if (batteryIntent == null) return BatteryInfo()

    val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    val percent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0

    val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val isFull = status == BatteryManager.BATTERY_STATUS_FULL
    val plugged = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
    val isCharging =
      status == BatteryManager.BATTERY_STATUS_CHARGING || isFull || plugged != 0

    val plugType =
      when (plugged) {
        BatteryManager.BATTERY_PLUGGED_AC -> PlugType.AC
        BatteryManager.BATTERY_PLUGGED_USB -> PlugType.USB
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> PlugType.WIRELESS
        else -> PlugType.NONE
      }

    val tempTenths = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
    val tempC = if (tempTenths != Int.MIN_VALUE && tempTenths > -500 && tempTenths < 1200) {
      tempTenths / 10.0
    } else {
      null
    }

    return BatteryInfo(
      levelPercent = percent,
      isCharging = isCharging,
      isFull = isFull,
      plugType = plugType,
      temperatureC = tempC,
    )
  }

  fun readNextAlarmTime(context: Context, use24Hour: Boolean): String? {
    return runCatching {
      val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
      val info = alarmManager.nextAlarmClock ?: return null
      val pattern = if (use24Hour) "HH:mm" else "h:mm a"
      val locale = Locale.forLanguageTag("tr-TR")
      SimpleDateFormat(pattern, locale).format(Date(info.triggerTime))
    }.getOrNull()
  }

  fun hasCoarseLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED

  @SuppressLint("MissingPermission")
  suspend fun getCoarseLocation(context: Context): Pair<Double, Double>? =
    withContext(Dispatchers.IO) {
      if (!hasCoarseLocationPermission(context)) return@withContext null
      runCatching {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
          ?: return@runCatching null
        val providers = listOf(
          LocationManager.NETWORK_PROVIDER,
          LocationManager.PASSIVE_PROVIDER,
          LocationManager.GPS_PROVIDER,
        )
        var best: Location? = null
        for (provider in providers) {
          val enabled = runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
          if (!enabled && provider != LocationManager.PASSIVE_PROVIDER) continue
          val loc = runCatching { manager.getLastKnownLocation(provider) }.getOrNull() ?: continue
          if (best == null || loc.time > best.time) {
            best = loc
          }
        }
        best?.let { it.latitude to it.longitude }
      }.getOrNull()
    }

  @Suppress("DEPRECATION")
  suspend fun resolveCityName(context: Context, latitude: Double, longitude: Double): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        if (!Geocoder.isPresent()) return@runCatching null
        val geocoder = Geocoder(context, Locale.forLanguageTag("tr-TR"))
        val addresses =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Keep synchronous fallback safely inside IO using legacy helper only if available
            geocoder.getFromLocation(latitude, longitude, 1)
          } else {
            geocoder.getFromLocation(latitude, longitude, 1)
          }
        val first = addresses?.firstOrNull() ?: return@runCatching null
        first.locality ?: first.subAdminArea ?: first.adminArea
      }.getOrNull()
    }
}
