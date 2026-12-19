package com.example

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ClockOrientation
import com.example.data.DeviceTelemetry
import com.example.service.ChargingAodService
import com.example.ui.ClockScreen
import com.example.ui.ClockViewModel
import com.example.ui.SettingsSheet
import com.example.ui.theme.GeceSaatTheme

class MainActivity : ComponentActivity() {
  private val viewModel: ClockViewModel by viewModels()
  private val hasOverlayPermissionState = mutableStateOf(true)

  private val batteryReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
      viewModel.onBatteryIntent(intent)
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Allow showing over lock screen when used as a charging bedside clock / Auto-AOD
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    } else {
      @Suppress("DEPRECATION")
      window.addFlags(
        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
          WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
      )
    }

    hasOverlayPermissionState.value = canDrawOverlays()

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
    )
    hideSystemBars()

    setContent {
      GeceSaatTheme {
        val settings by viewModel.settings.collectAsStateWithLifecycle()
        val currentTimeMillis by viewModel.currentTimeMillis.collectAsStateWithLifecycle()
        val batteryInfo by viewModel.batteryInfo.collectAsStateWithLifecycle()
        val nextAlarm by viewModel.nextAlarm.collectAsStateWithLifecycle()
        val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
        val burnInState by viewModel.burnInState.collectAsStateWithLifecycle()
        val hasOverlayPermission by hasOverlayPermissionState

        var settingsOpen by rememberSaveable { mutableStateOf(false) }

        val locationPermissionLauncher = rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
          if (granted) {
            viewModel.useDeviceCoarseLocation()
          } else {
            viewModel.onLocationPermissionDenied()
          }
        }

        val notificationPermissionLauncher = rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestPermission(),
        ) { _ ->
          // Charging AOD service continues to work cleanly regardless of notification display
        }

        // Apply keep-screen-on dynamically without extra permissions
        LaunchedEffect(settings.keepScreenOn) {
          if (settings.keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
          } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
          }
        }

        // Dim hardware backlight softly alongside OLED pixel dimming
        LaunchedEffect(settings.brightnessLevel) {
          val params = window.attributes
          params.screenBrightness = settings.brightnessLevel.coerceIn(0.05f, 1.0f)
          window.attributes = params
        }

        // Apply user orientation preference
        LaunchedEffect(settings.orientation) {
          requestedOrientation = when (settings.orientation) {
            ClockOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            ClockOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            ClockOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
          }
        }

        ClockScreen(
          settings = settings,
          currentTimeMillis = currentTimeMillis,
          batteryInfo = batteryInfo,
          nextAlarm = nextAlarm,
          weatherState = weatherState,
          burnInState = burnInState,
          onOpenSettings = {
            hasOverlayPermissionState.value = canDrawOverlays()
            settingsOpen = true
          },
          onTestBurnIn = { viewModel.triggerManualBurnInStep() },
          onRefreshWeather = { viewModel.refreshWeather() },
        )

        if (settingsOpen) {
          SettingsSheet(
            settings = settings,
            weatherState = weatherState,
            hasOverlayPermission = hasOverlayPermission,
            onDismiss = {
              settingsOpen = false
              hideSystemBars()
            },
            onAutoAodOnChargeChange = { enabled ->
              viewModel.updateAutoAodOnCharge(enabled)
              if (enabled) {
                if (
                  Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                  ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.POST_NOTIFICATIONS,
                  ) != PackageManager.PERMISSION_GRANTED
                ) {
                  notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (!canDrawOverlays()) {
                  openOverlayPermissionSettings()
                }
              }
            },
            onGrantOverlayPermission = { openOverlayPermissionSettings() },
            onOpenDreamSettings = { openDreamSettings() },
            onTestBurnInNow = { viewModel.triggerManualBurnInStep() },
            onBurnInModeChange = { viewModel.updateBurnInMode(it) },
            onShiftIntervalChange = { viewModel.updateShiftInterval(it) },
            onCheckerPixelSizeChange = { viewModel.updateCheckerboardPixelSize(it) },
            onBrightnessChange = { viewModel.updateBrightness(it) },
            onClockSizeChange = { viewModel.updateClockSize(it) },
            onOrientationChange = { viewModel.updateOrientation(it) },
            onUse24HourChange = { viewModel.updateUse24Hour(it) },
            onShowSecondsChange = { viewModel.updateShowSeconds(it) },
            onShowDateChange = { viewModel.updateShowDate(it) },
            onShowBatteryDetailsChange = { viewModel.updateShowBatteryDetails(it) },
            onShowNextAlarmChange = { viewModel.updateShowNextAlarm(it) },
            onShowWeatherChange = { viewModel.updateShowWeather(it) },
            onKeepScreenOnChange = { viewModel.updateKeepScreenOn(it) },
            onUseFahrenheitChange = { viewModel.updateUseFahrenheit(it) },
            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
            onSearchCities = { viewModel.searchCities() },
            onSelectCity = { viewModel.selectCity(it) },
            onUseDeviceLocation = {
              if (DeviceTelemetry.hasCoarseLocationPermission(this@MainActivity)) {
                viewModel.useDeviceCoarseLocation()
              } else {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
              }
            },
            onRefreshWeather = { viewModel.refreshWeather() },
            onClearLocation = { viewModel.clearLocation() },
          )
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    viewModel.refreshTelemetry()
  }

  override fun onResume() {
    super.onResume()
    hasOverlayPermissionState.value = canDrawOverlays()
    // Ensure ChargingAodService is armed immediately if the device is already charging
    ChargingAodService.startIfChargingAndEnabled(this, showClockNow = false)
  }

  override fun onStop() {
    runCatching { unregisterReceiver(batteryReceiver) }
    super.onStop()
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) hideSystemBars()
  }

  private fun canDrawOverlays(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)

  private fun hideSystemBars() {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }

  private fun openOverlayPermissionSettings() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
    val opened = runCatching {
      startActivity(
        Intent(
          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
          Uri.parse("package:$packageName"),
        )
      )
    }.isSuccess
    if (!opened) {
      Toast.makeText(
        this,
        getString(R.string.overlay_settings_unavailable),
        Toast.LENGTH_SHORT,
      ).show()
    }
  }

  private fun openDreamSettings() {
    val opened = runCatching {
      startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
    }.isSuccess
    if (!opened) {
      val fallback = runCatching {
        startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
      }.isSuccess
      if (!fallback) {
        Toast.makeText(
          this,
          getString(R.string.dream_settings_unavailable),
          Toast.LENGTH_SHORT,
        ).show()
      }
    }
  }

  companion object {
    const val EXTRA_FROM_CHARGING_AOD = "extra_from_charging_aod"
  }
}
