package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BurnInMode(val storageKey: String) {
  HYBRID("hybrid"),
  DRIFT("drift"),
  CHECKERBOARD("checkerboard"),
  OFF("off");

  companion object {
    fun fromKey(key: String?): BurnInMode = entries.firstOrNull { it.storageKey == key } ?: HYBRID
  }
}

enum class ClockSize(val storageKey: String, val scaleFactor: Float) {
  COMPACT("compact", 0.80f),
  NORMAL("normal", 1.0f),
  LARGE("large", 1.18f);

  companion object {
    fun fromKey(key: String?): ClockSize = entries.firstOrNull { it.storageKey == key } ?: NORMAL
  }
}

enum class ClockOrientation(val storageKey: String) {
  AUTO("auto"),
  LANDSCAPE("landscape"),
  PORTRAIT("portrait");

  companion object {
    fun fromKey(key: String?): ClockOrientation =
      entries.firstOrNull { it.storageKey == key } ?: AUTO
  }
}

data class ClockSettings(
  val use24Hour: Boolean = true,
  val showSeconds: Boolean = false,
  val showDate: Boolean = true,
  val showWeather: Boolean = true,
  val showBatteryDetails: Boolean = true,
  val showNextAlarm: Boolean = true,
  val useFahrenheit: Boolean = false,
  val keepScreenOn: Boolean = true,
  val autoAodOnCharge: Boolean = false,
  val brightnessLevel: Float = 0.72f, // 0.12f .. 1.0f (controls both text dim & window brightness)
  val burnInMode: BurnInMode = BurnInMode.HYBRID,
  val shiftIntervalSeconds: Int = 60, // 15, 30, 60, 120
  val checkerboardPixelSize: Int = 1, // 1 or 2 physical pixels
  val clockSize: ClockSize = ClockSize.NORMAL,
  val infoSizeScale: Float = 1.0f, // 0.75f .. 1.85f (independent scale for bottom info strip)
  val orientation: ClockOrientation = ClockOrientation.AUTO,
  val cityName: String? = null,
  val latitude: Double? = null,
  val longitude: Double? = null,
) {
  val hasLocation: Boolean
    get() = latitude != null && longitude != null
}

class SettingsRepository(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _settings = MutableStateFlow(load())
  val settings: StateFlow<ClockSettings> = _settings.asStateFlow()

  fun update(transform: (ClockSettings) -> ClockSettings) {
    val updated = transform(_settings.value)
    _settings.value = updated
    persist(updated)
  }

  fun reload() {
    _settings.value = load()
  }

  private fun load(): ClockSettings {
    val hasLat = prefs.contains(KEY_LAT)
    val hasLon = prefs.contains(KEY_LON)
    val lat = if (hasLat) prefs.getFloat(KEY_LAT, 0f).toDouble() else null
    val lon = if (hasLon) prefs.getFloat(KEY_LON, 0f).toDouble() else null
    return ClockSettings(
      use24Hour = prefs.getBoolean(KEY_USE_24H, true),
      showSeconds = prefs.getBoolean(KEY_SHOW_SECONDS, false),
      showDate = prefs.getBoolean(KEY_SHOW_DATE, true),
      showWeather = prefs.getBoolean(KEY_SHOW_WEATHER, true),
      showBatteryDetails = prefs.getBoolean(KEY_SHOW_BATTERY_DETAILS, true),
      showNextAlarm = prefs.getBoolean(KEY_SHOW_NEXT_ALARM, true),
      useFahrenheit = prefs.getBoolean(KEY_USE_FAHRENHEIT, false),
      keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
      autoAodOnCharge = prefs.getBoolean(KEY_AUTO_AOD_ON_CHARGE, false),
      brightnessLevel = prefs.getFloat(KEY_BRIGHTNESS, 0.72f).coerceIn(0.12f, 1.0f),
      burnInMode = BurnInMode.fromKey(prefs.getString(KEY_BURN_IN_MODE, null)),
      shiftIntervalSeconds = prefs.getInt(KEY_SHIFT_INTERVAL, 60).coerceIn(10, 300),
      checkerboardPixelSize = prefs.getInt(KEY_CHECKER_SIZE, 1).coerceIn(1, 3),
      clockSize = ClockSize.fromKey(prefs.getString(KEY_CLOCK_SIZE, null)),
      infoSizeScale = prefs.getFloat(KEY_INFO_SIZE_SCALE, 1.0f).coerceIn(0.75f, 1.85f),
      orientation = ClockOrientation.fromKey(prefs.getString(KEY_ORIENTATION, null)),
      cityName = prefs.getString(KEY_CITY_NAME, null),
      latitude = lat,
      longitude = lon,
    )
  }

  private fun persist(s: ClockSettings) {
    val editor = prefs.edit()
      .putBoolean(KEY_USE_24H, s.use24Hour)
      .putBoolean(KEY_SHOW_SECONDS, s.showSeconds)
      .putBoolean(KEY_SHOW_DATE, s.showDate)
      .putBoolean(KEY_SHOW_WEATHER, s.showWeather)
      .putBoolean(KEY_SHOW_BATTERY_DETAILS, s.showBatteryDetails)
      .putBoolean(KEY_SHOW_NEXT_ALARM, s.showNextAlarm)
      .putBoolean(KEY_USE_FAHRENHEIT, s.useFahrenheit)
      .putBoolean(KEY_KEEP_SCREEN_ON, s.keepScreenOn)
      .putBoolean(KEY_AUTO_AOD_ON_CHARGE, s.autoAodOnCharge)
      .putFloat(KEY_BRIGHTNESS, s.brightnessLevel.coerceIn(0.12f, 1.0f))
      .putString(KEY_BURN_IN_MODE, s.burnInMode.storageKey)
      .putInt(KEY_SHIFT_INTERVAL, s.shiftIntervalSeconds)
      .putInt(KEY_CHECKER_SIZE, s.checkerboardPixelSize)
      .putString(KEY_CLOCK_SIZE, s.clockSize.storageKey)
      .putFloat(KEY_INFO_SIZE_SCALE, s.infoSizeScale.coerceIn(0.75f, 1.85f))
      .putString(KEY_ORIENTATION, s.orientation.storageKey)

    if (s.cityName != null) {
      editor.putString(KEY_CITY_NAME, s.cityName)
    } else {
      editor.remove(KEY_CITY_NAME)
    }
    if (s.latitude != null && s.longitude != null) {
      editor.putFloat(KEY_LAT, s.latitude.toFloat())
      editor.putFloat(KEY_LON, s.longitude.toFloat())
    } else {
      editor.remove(KEY_LAT)
      editor.remove(KEY_LON)
    }
    editor.apply()
  }

  companion object {
    private const val PREFS_NAME = "gece_saat_prefs"
    private const val KEY_USE_24H = "use_24h"
    private const val KEY_SHOW_SECONDS = "show_seconds"
    private const val KEY_SHOW_DATE = "show_date"
    private const val KEY_SHOW_WEATHER = "show_weather"
    private const val KEY_SHOW_BATTERY_DETAILS = "show_battery_details"
    private const val KEY_SHOW_NEXT_ALARM = "show_next_alarm"
    private const val KEY_USE_FAHRENHEIT = "use_fahrenheit"
    private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    private const val KEY_AUTO_AOD_ON_CHARGE = "auto_aod_on_charge"
    private const val KEY_BRIGHTNESS = "brightness"
    private const val KEY_BURN_IN_MODE = "burn_in_mode"
    private const val KEY_SHIFT_INTERVAL = "shift_interval_sec"
    private const val KEY_CHECKER_SIZE = "checker_pixel_size"
    private const val KEY_CLOCK_SIZE = "clock_size"
    private const val KEY_INFO_SIZE_SCALE = "info_size_scale"
    private const val KEY_ORIENTATION = "orientation"
    private const val KEY_CITY_NAME = "city_name"
    private const val KEY_LAT = "latitude"
    private const val KEY_LON = "longitude"
  }
}
