package com.example

import android.Manifest
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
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
import com.example.ui.AutoAodPermissions
import com.example.ui.ClockScreen
import com.example.ui.ClockViewModel
import com.example.ui.SettingsSheet
import com.example.ui.theme.GeceSaatTheme

class MainActivity : ComponentActivity() {
  private val viewModel: ClockViewModel by viewModels()
  private var openedByCharger = false
  private var isSettingsOpen = false
  private val permissionsState = mutableStateOf(
    AutoAodPermissions(
      hasOverlay = true,
      hasFullScreenIntent = true,
      ignoringBatteryOptimizations = true,
      hasNotifications = true,
    )
  )

  private val batteryAndCloseReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
      when (intent.action) {
        Intent.ACTION_BATTERY_CHANGED -> {
          viewModel.onBatteryIntent(intent)
        }
        Intent.ACTION_POWER_DISCONNECTED,
        ChargingAodService.ACTION_CLOSE_CLOCK_UI -> {
          val autoMode = viewModel.settings.value.autoAodOnCharge
          if (openedByCharger || (autoMode && !isSettingsOpen)) {
            closeAppCompletely()
          }
        }
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    openedByCharger = intent?.getBooleanExtra(EXTRA_FROM_CHARGING_AOD, false) == true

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

    refreshPermissionsState()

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
        val permissions by permissionsState

        var settingsOpen by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(settingsOpen) {
          isSettingsOpen = settingsOpen
        }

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
          refreshPermissionsState()
        }

        LaunchedEffect(settings.keepScreenOn) {
          if (settings.keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
          } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
          }
        }

        LaunchedEffect(settings.brightnessLevel) {
          val params = window.attributes
          params.screenBrightness = settings.brightnessLevel.coerceIn(0.05f, 1.0f)
          window.attributes = params
        }

        LaunchedEffect(settings.orientation) {
          requestedOrientation = when (settings.orientation) {
            ClockOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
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
            refreshPermissionsState()
            settingsOpen = true
          },
          onTestBurnIn = { viewModel.triggerManualBurnInStep() },
          onRefreshWeather = { viewModel.refreshWeather() },
        )

        if (settingsOpen) {
          SettingsSheet(
            settings = settings,
            weatherState = weatherState,
            permissions = permissions,
            onDismiss = {
              settingsOpen = false
              hideSystemBars()
            },
            onAutoAodOnChargeChange = { enabled ->
              viewModel.updateAutoAodOnCharge(enabled)
              refreshPermissionsState()
              if (enabled) {
                if (
                  Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                  !hasNotificationsPermission()
                ) {
                  notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else if (!canDrawOverlays()) {
                  openOverlayPermissionSettings()
                }
              }
            },
            onGrantOverlayPermission = { openOverlayPermissionSettings() },
            onGrantFullScreenIntent = { openFullScreenIntentSettings() },
            onGrantBatteryOptimization = { openBatteryOptimizationSettings() },
            onGrantNotifications = {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (hasNotificationsPermission()) {
                  openAppNotificationSettings()
                } else {
                  notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
              } else {
                openAppNotificationSettings()
              }
            },
            onTestBurnInNow = { viewModel.triggerManualBurnInStep() },
            onBurnInModeChange = { viewModel.updateBurnInMode(it) },
            onShiftIntervalChange = { viewModel.updateShiftInterval(it) },
            onCheckerPixelSizeChange = { viewModel.updateCheckerboardPixelSize(it) },
            onBrightnessChange = { viewModel.updateBrightness(it) },
            onClockSizeChange = { viewModel.updateClockSize(it) },
            onInfoSizeScaleChange = { viewModel.updateInfoSizeScale(it) },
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

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.getBooleanExtra(EXTRA_FROM_CHARGING_AOD, false)) {
      openedByCharger = true
    }
  }

  override fun onStart() {
    super.onStart()
    val filter = IntentFilter().apply {
      addAction(Intent.ACTION_BATTERY_CHANGED)
      addAction(Intent.ACTION_POWER_DISCONNECTED)
      addAction(ChargingAodService.ACTION_CLOSE_CLOCK_UI)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      registerReceiver(batteryAndCloseReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
    } else {
      registerReceiver(batteryAndCloseReceiver, filter)
    }
    viewModel.refreshTelemetry()
  }

  override fun onResume() {
    super.onResume()
    ChargingAodService.cancelWakeNotification(this)
    refreshPermissionsState()
    ChargingAodService.startIfChargingAndEnabled(this, showClockNow = false)
  }

  override fun onStop() {
    runCatching { unregisterReceiver(batteryAndCloseReceiver) }
    super.onStop()
  }

  private fun closeAppCompletely() {
    ChargingAodService.cancelWakeNotification(this)
    ChargingAodService.stop(this)
    finishAndRemoveTask()
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) hideSystemBars()
  }

  private fun refreshPermissionsState() {
    permissionsState.value = AutoAodPermissions(
      hasOverlay = canDrawOverlays(),
      hasFullScreenIntent = canUseFullScreenIntent(),
      ignoringBatteryOptimizations = isIgnoringBatteryOptimizations(),
      hasNotifications = hasNotificationsPermission(),
    )
  }

  private fun canDrawOverlays(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)

  private fun canUseFullScreenIntent(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      val manager = getSystemService(NotificationManager::class.java)
      manager?.canUseFullScreenIntent() ?: true
    } else {
      true
    }

  private fun isIgnoringBatteryOptimizations(): Boolean {
    val pm = getSystemService(PowerManager::class.java) ?: return true
    return pm.isIgnoringBatteryOptimizations(packageName)
  }

  private fun hasNotificationsPermission(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }

  private fun hideSystemBars() {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
  }

  private fun openOverlayPermissionSettings() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
    launchSettingsIntent(
      Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
    )
  }

  private fun openFullScreenIntentSettings() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      launchSettingsIntent(
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName"))
      )
    } else {
      openAppNotificationSettings()
    }
  }

  private fun openBatteryOptimizationSettings() {
    launchSettingsIntent(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
  }

  private fun openAppNotificationSettings() {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
      }
    } else {
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
    }
    launchSettingsIntent(intent)
  }

  private fun launchSettingsIntent(intent: Intent) {
    val opened = runCatching { startActivity(intent) }.isSuccess
    if (!opened) {
      val fallback = runCatching {
        startActivity(
          Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        )
      }.isSuccess
      if (!fallback) {
        Toast.makeText(
          this,
          getString(R.string.overlay_settings_unavailable),
          Toast.LENGTH_SHORT,
        ).show()
      }
    }
  }

  companion object {
    const val EXTRA_FROM_CHARGING_AOD = "extra_from_charging_aod"
  }
}
