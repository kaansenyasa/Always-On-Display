package com.example.data

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Lightweight zero-dependency Open-Meteo client using Android SDK HttpURLConnection and org.json.
 * Requires no API key and adds 0 KB of networking/serialization libraries to the APK.
 */
class WeatherRepository(context: Context) {
  private val cachePrefs =
    context.applicationContext.getSharedPreferences(CACHE_PREFS_NAME, Context.MODE_PRIVATE)

  fun loadCachedWeather(): WeatherInfo? {
    if (!cachePrefs.contains(KEY_TEMP_C)) return null
    return WeatherInfo(
      temperatureC = cachePrefs.getFloat(KEY_TEMP_C, 0f).toDouble(),
      weatherCode = cachePrefs.getInt(KEY_WEATHER_CODE, 0),
      isDay = cachePrefs.getBoolean(KEY_IS_DAY, true),
      humidityPercent = cachePrefs.getInt(KEY_HUMIDITY, 0),
      cityLabel = cachePrefs.getString(KEY_CITY_LABEL, "") ?: "",
      updatedAtMillis = cachePrefs.getLong(KEY_UPDATED_AT, 0L),
    )
  }

  fun clearCache() {
    cachePrefs.edit().clear().apply()
  }

  suspend fun fetchWeather(
    latitude: Double,
    longitude: Double,
    cityLabel: String,
  ): Result<WeatherInfo> =
    withContext(Dispatchers.IO) {
      runCatching {
        val urlString =
          String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,relative_humidity_2m,is_day,weather_code&timezone=auto",
            latitude,
            longitude,
          )
        val body = httpGet(urlString)
        val root = JSONObject(body)
        val current = root.getJSONObject("current")
        val info =
          WeatherInfo(
            temperatureC = current.getDouble("temperature_2m"),
            weatherCode = current.optInt("weather_code", 0),
            isDay = current.optInt("is_day", 1) == 1,
            humidityPercent = current.optInt("relative_humidity_2m", 0),
            cityLabel = cityLabel,
            updatedAtMillis = System.currentTimeMillis(),
          )
        saveCache(info)
        info
      }
    }

  suspend fun searchCities(query: String): Result<List<CitySearchResult>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@runCatching emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val lang = Locale.getDefault().language.ifBlank { "en" }
        val urlString =
          "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=$lang&format=json"
        val body = httpGet(urlString)
        val root = JSONObject(body)
        val results = root.optJSONArray("results") ?: return@runCatching emptyList()
        buildList {
          for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val name = item.optString("name").takeIf { it.isNotBlank() } ?: continue
            val lat = item.optDouble("latitude", Double.NaN)
            val lon = item.optDouble("longitude", Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            add(
              CitySearchResult(
                name = name,
                adminRegion = item.optString("admin1").takeIf { it.isNotBlank() },
                country = item.optString("country").takeIf { it.isNotBlank() },
                latitude = lat,
                longitude = lon,
              )
            )
          }
        }
      }
    }

  private fun httpGet(urlString: String): String {
    val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
      requestMethod = "GET"
      connectTimeout = 8_000
      readTimeout = 8_000
      setRequestProperty("Accept", "application/json")
      setRequestProperty("User-Agent", "GeceSaat/1.0")
    }
    try {
      val code = connection.responseCode
      if (code !in 200..299) {
        throw IllegalStateException("HTTP $code")
      }
      BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
        return reader.readText()
      }
    } finally {
      connection.disconnect()
    }
  }

  private fun saveCache(info: WeatherInfo) {
    cachePrefs.edit()
      .putFloat(KEY_TEMP_C, info.temperatureC.toFloat())
      .putInt(KEY_WEATHER_CODE, info.weatherCode)
      .putBoolean(KEY_IS_DAY, info.isDay)
      .putInt(KEY_HUMIDITY, info.humidityPercent)
      .putString(KEY_CITY_LABEL, info.cityLabel)
      .putLong(KEY_UPDATED_AT, info.updatedAtMillis)
      .apply()
  }

  companion object {
    private const val CACHE_PREFS_NAME = "gece_saat_weather_cache"
    private const val KEY_TEMP_C = "temp_c"
    private const val KEY_WEATHER_CODE = "weather_code"
    private const val KEY_IS_DAY = "is_day"
    private const val KEY_HUMIDITY = "humidity"
    private const val KEY_CITY_LABEL = "city_label"
    private const val KEY_UPDATED_AT = "updated_at"
  }
}
