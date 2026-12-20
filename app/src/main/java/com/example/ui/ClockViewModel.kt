package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BatteryInfo
import com.example.data.BurnInMode
import com.example.data.CitySearchResult
import com.example.data.ClockOrientation
import com.example.data.ClockSettings
import com.example.data.ClockSize
import com.example.data.DeviceTelemetry
import com.example.data.SettingsRepository
import com.example.data.WeatherInfo
import com.example.data.WeatherRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class WeatherUiState(
  val weather: WeatherInfo? = null,
  val isLoading: Boolean = false,
  val errorMessageRes: Int? = null,
  val searchQuery: String = "",
  val isSearching: Boolean = false,
  val searchResults: List<CitySearchResult> = emptyList(),
  val searchPerformed: Boolean = false,
  val statusMessageRes: Int? = null,
)

data class BurnInState(
  val step: Long = 0L,
  val checkerPhase: Boolean = false,
  val isTestingPulse: Boolean = false,
)

class ClockViewModel(application: Application) : AndroidViewModel(application) {
  private val settingsRepo = SettingsRepository(application)
  private val weatherRepo = WeatherRepository(application)

  val settings: StateFlow<ClockSettings> = settingsRepo.settings

  private val _currentTimeMillis = MutableStateFlow(System.currentTimeMillis())
  val currentTimeMillis: StateFlow<Long> = _currentTimeMillis.asStateFlow()

  private val _batteryInfo = MutableStateFlow(DeviceTelemetry.readBatteryInfo(application))
  val batteryInfo: StateFlow<BatteryInfo> = _batteryInfo.asStateFlow()

  private val _nextAlarm = MutableStateFlow(
    DeviceTelemetry.readNextAlarmTime(application, settings.value.use24Hour)
  )
  val nextAlarm: StateFlow<String?> = _nextAlarm.asStateFlow()

  private val _weatherState = MutableStateFlow(
    WeatherUiState(weather = weatherRepo.loadCachedWeather())
  )
  val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

  private val _burnInState = MutableStateFlow(BurnInState())
  val burnInState: StateFlow<BurnInState> = _burnInState.asStateFlow()

  init {
    startClockLoop()
    startBurnInLoop()
    startPeriodicWeatherLoop()
  }

  private fun startClockLoop() {
    viewModelScope.launch {
      settings.map { it.showSeconds }.distinctUntilChanged().collectLatest { showSeconds ->
        val app = getApplication<Application>()
        while (isActive) {
          val now = System.currentTimeMillis()
          _currentTimeMillis.value = now
          _nextAlarm.value = DeviceTelemetry.readNextAlarmTime(app, settings.value.use24Hour)
          val delayMs = if (showSeconds) {
            1000L - (now % 1000L)
          } else {
            val toNextMinute = 60_000L - (now % 60_000L)
            toNextMinute.coerceIn(500L, 60_000L)
          }
          delay(delayMs)
        }
      }
    }
  }

  private fun startBurnInLoop() {
    viewModelScope.launch {
      settings.map { it.shiftIntervalSeconds }.distinctUntilChanged().collectLatest { intervalSec ->
        val intervalMs = intervalSec.coerceIn(10, 300) * 1000L
        while (isActive) {
          delay(intervalMs)
          val mode = settings.value.burnInMode
          if (mode != BurnInMode.OFF) {
            _burnInState.update { current ->
              current.copy(
                step = if (mode == BurnInMode.DRIFT || mode == BurnInMode.HYBRID) {
                  current.step + 1L
                } else {
                  current.step
                },
                checkerPhase = if (mode == BurnInMode.CHECKERBOARD || mode == BurnInMode.HYBRID) {
                  !current.checkerPhase
                } else {
                  current.checkerPhase
                },
              )
            }
          }
        }
      }
    }
  }

  private fun startPeriodicWeatherLoop() {
    viewModelScope.launch {
      if (settings.value.hasLocation && settings.value.showWeather) {
        val cachedAge = System.currentTimeMillis() - (_weatherState.value.weather?.updatedAtMillis ?: 0L)
        if (_weatherState.value.weather == null || cachedAge > WEATHER_STALE_MS) {
          refreshWeather()
        }
      }
      while (isActive) {
        delay(WEATHER_REFRESH_INTERVAL_MS)
        if (settings.value.hasLocation && settings.value.showWeather) {
          refreshWeather()
        }
      }
    }
  }

  fun onBatteryIntent(intent: Intent?) {
    _batteryInfo.value = DeviceTelemetry.readBatteryInfo(getApplication(), intent)
  }

  fun refreshTelemetry() {
    val app = getApplication<Application>()
    _currentTimeMillis.value = System.currentTimeMillis()
    _batteryInfo.value = DeviceTelemetry.readBatteryInfo(app)
    _nextAlarm.value = DeviceTelemetry.readNextAlarmTime(app, settings.value.use24Hour)
  }

  fun triggerManualBurnInStep() {
    val mode = settings.value.burnInMode
    _burnInState.update { current ->
      current.copy(
        step = current.step + 3L,
        checkerPhase = !current.checkerPhase,
        isTestingPulse = mode != BurnInMode.OFF,
      )
    }
    viewModelScope.launch {
      delay(1200L)
      _burnInState.update { it.copy(isTestingPulse = false) }
    }
  }

  fun updateUse24Hour(value: Boolean) {
    settingsRepo.update { it.copy(use24Hour = value) }
    _nextAlarm.value = DeviceTelemetry.readNextAlarmTime(getApplication(), value)
  }

  fun updateShowSeconds(value: Boolean) {
    settingsRepo.update { it.copy(showSeconds = value) }
    _currentTimeMillis.value = System.currentTimeMillis()
  }

  fun updateShowDate(value: Boolean) {
    settingsRepo.update { it.copy(showDate = value) }
  }

  fun updateShowWeather(value: Boolean) {
    settingsRepo.update { it.copy(showWeather = value) }
    if (value && settings.value.hasLocation && _weatherState.value.weather == null) {
      refreshWeather()
    }
  }

  fun updateShowBatteryDetails(value: Boolean) {
    settingsRepo.update { it.copy(showBatteryDetails = value) }
  }

  fun updateShowNextAlarm(value: Boolean) {
    settingsRepo.update { it.copy(showNextAlarm = value) }
  }

  fun updateUseFahrenheit(value: Boolean) {
    settingsRepo.update { it.copy(useFahrenheit = value) }
  }

  fun updateKeepScreenOn(value: Boolean) {
    settingsRepo.update { it.copy(keepScreenOn = value) }
  }

  fun updateAutoAodOnCharge(enabled: Boolean) {
    val app = getApplication<Application>()
    settingsRepo.update { it.copy(autoAodOnCharge = enabled) }
    com.example.service.PowerConnectionReceiver.setEnabled(app, enabled)
    if (enabled) {
      com.example.service.ChargingAodService.startIfChargingAndEnabled(app, showClockNow = false)
    } else {
      com.example.service.ChargingAodService.stop(app)
    }
  }

  fun updateBrightness(value: Float) {
    settingsRepo.update { it.copy(brightnessLevel = value.coerceIn(0.12f, 1.0f)) }
  }

  fun updateBurnInMode(mode: BurnInMode) {
    settingsRepo.update { it.copy(burnInMode = mode) }
    if (mode != BurnInMode.OFF) {
      triggerManualBurnInStep()
    }
  }

  fun updateShiftInterval(seconds: Int) {
    settingsRepo.update { it.copy(shiftIntervalSeconds = seconds.coerceIn(10, 300)) }
  }

  fun updateCheckerboardPixelSize(size: Int) {
    settingsRepo.update { it.copy(checkerboardPixelSize = size.coerceIn(1, 2)) }
  }

  fun updateClockSize(size: ClockSize) {
    settingsRepo.update { it.copy(clockSize = size) }
  }

  fun updateInfoSizeScale(scale: Float) {
    settingsRepo.update { it.copy(infoSizeScale = scale.coerceIn(0.75f, 1.85f)) }
  }

  fun updateOrientation(orientation: ClockOrientation) {
    settingsRepo.update { it.copy(orientation = orientation) }
  }

  fun updateSearchQuery(query: String) {
    _weatherState.update {
      it.copy(searchQuery = query, statusMessageRes = null, errorMessageRes = null)
    }
  }

  fun searchCities() {
    val query = _weatherState.value.searchQuery.trim()
    if (query.length < 2) return
    viewModelScope.launch {
      _weatherState.update {
        it.copy(isSearching = true, searchPerformed = false, statusMessageRes = null, errorMessageRes = null)
      }
      weatherRepo.searchCities(query).fold(
        onSuccess = { list ->
          _weatherState.update {
            it.copy(isSearching = false, searchResults = list, searchPerformed = true)
          }
        },
        onFailure = {
          _weatherState.update {
            it.copy(
              isSearching = false,
              searchResults = emptyList(),
              searchPerformed = true,
              errorMessageRes = com.example.R.string.weather_error,
            )
          }
        },
      )
    }
  }

  fun selectCity(city: CitySearchResult) {
    val label = city.name
    settingsRepo.update {
      it.copy(
        cityName = label,
        latitude = city.latitude,
        longitude = city.longitude,
        showWeather = true,
      )
    }
    _weatherState.update {
      it.copy(
        searchQuery = "",
        searchResults = emptyList(),
        searchPerformed = false,
        statusMessageRes = null,
        errorMessageRes = null,
      )
    }
    refreshWeather()
  }

  fun clearLocation() {
    settingsRepo.update { it.copy(cityName = null, latitude = null, longitude = null) }
    weatherRepo.clearCache()
    _weatherState.update {
      it.copy(weather = null, errorMessageRes = null, statusMessageRes = null)
    }
  }

  fun useDeviceCoarseLocation() {
    viewModelScope.launch {
      val app = getApplication<Application>()
      val coords = DeviceTelemetry.getCoarseLocation(app)
      if (coords == null) {
        _weatherState.update {
          it.copy(statusMessageRes = com.example.R.string.location_unavailable)
        }
        return@launch
      }
      val (lat, lon) = coords
      val resolvedCity = DeviceTelemetry.resolveCityName(app, lat, lon)
        ?: app.getString(com.example.R.string.location_my_location)
      settingsRepo.update {
        it.copy(
          cityName = resolvedCity,
          latitude = lat,
          longitude = lon,
          showWeather = true,
        )
      }
      _weatherState.update { it.copy(statusMessageRes = null, errorMessageRes = null) }
      refreshWeather()
    }
  }

  fun onLocationPermissionDenied() {
    _weatherState.update {
      it.copy(statusMessageRes = com.example.R.string.location_permission_denied)
    }
  }

  fun refreshWeather() {
    val s = settings.value
    val lat = s.latitude ?: return
    val lon = s.longitude ?: return
    val cityLabel = s.cityName.orEmpty()
    viewModelScope.launch {
      _weatherState.update { it.copy(isLoading = true, errorMessageRes = null) }
      weatherRepo.fetchWeather(lat, lon, cityLabel).fold(
        onSuccess = { info ->
          _weatherState.update {
            it.copy(weather = info, isLoading = false, errorMessageRes = null)
          }
        },
        onFailure = {
          _weatherState.update {
            it.copy(isLoading = false, errorMessageRes = com.example.R.string.weather_error)
          }
        },
      )
    }
  }

  companion object {
    private const val WEATHER_REFRESH_INTERVAL_MS = 30L * 60L * 1000L
    private const val WEATHER_STALE_MS = 20L * 60L * 1000L
  }
}
