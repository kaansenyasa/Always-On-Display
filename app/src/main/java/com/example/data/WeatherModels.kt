package com.example.data

import com.example.R

enum class WeatherCondition(val labelRes: Int) {
  CLEAR(R.string.weather_clear),
  PARTLY_CLOUDY(R.string.weather_partly_cloudy),
  CLOUDY(R.string.weather_cloudy),
  FOG(R.string.weather_fog),
  DRIZZLE(R.string.weather_drizzle),
  RAIN(R.string.weather_rain),
  SNOW(R.string.weather_snow),
  THUNDER(R.string.weather_thunder);

  companion object {
    fun fromWmoCode(code: Int): WeatherCondition =
      when (code) {
        0, 1 -> CLEAR
        2 -> PARTLY_CLOUDY
        3 -> CLOUDY
        45, 48 -> FOG
        51, 53, 55, 56, 57 -> DRIZZLE
        61, 63, 65, 66, 67, 80, 81, 82 -> RAIN
        71, 73, 75, 77, 85, 86 -> SNOW
        95, 96, 99 -> THUNDER
        else -> CLOUDY
      }
  }
}

data class WeatherInfo(
  val temperatureC: Double,
  val weatherCode: Int,
  val isDay: Boolean,
  val humidityPercent: Int,
  val cityLabel: String,
  val updatedAtMillis: Long,
) {
  val condition: WeatherCondition
    get() = WeatherCondition.fromWmoCode(weatherCode)

  fun formattedTemp(useFahrenheit: Boolean): String {
    val value = if (useFahrenheit) (temperatureC * 9.0 / 5.0) + 32.0 else temperatureC
    return "${Math.round(value)}°"
  }
}

data class CitySearchResult(
  val name: String,
  val adminRegion: String?,
  val country: String?,
  val latitude: Double,
  val longitude: Double,
) {
  val displayLabel: String
    get() {
      val extras = listOfNotNull(adminRegion?.takeIf { it.isNotBlank() && it != name }, country?.takeIf { it.isNotBlank() })
      return if (extras.isEmpty()) name else "$name, ${extras.joinToString(", ")}"
    }
}
