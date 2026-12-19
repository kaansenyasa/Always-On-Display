package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.DeviceTelemetry
import com.example.data.SettingsRepository

/**
 * Ultra-lightweight foreground service that exists ONLY while the phone is plugged in AND the
 * user explicitly enabled Auto-AOD mode. The moment power is disconnected (or the user taps
 * "Duraklat"), this service stops itself immediately so zero RAM is consumed while unplugged.
 */
class ChargingAodService : Service() {
  private val handler = Handler(Looper.getMainLooper())
  private var receiverRegistered = false
  private var pausedByUser = false
  private var wakeLock: PowerManager.WakeLock? = null

  private val relaunchRunnable = Runnable {
    if (pausedByUser) return@Runnable
    val stillCharging = DeviceTelemetry.readBatteryInfo(this).isCharging
    val stillEnabled = SettingsRepository(this).settings.value.autoAodOnCharge
    if (!stillCharging || !stillEnabled) {
      stopSelf()
      return@Runnable
    }
    launchClockActivity()
  }

  private val screenAndPowerReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
      when (intent.action) {
        Intent.ACTION_POWER_DISCONNECTED -> {
          handler.removeCallbacks(relaunchRunnable)
          releaseWakeLock()
          stopSelf()
        }
        Intent.ACTION_SCREEN_OFF -> {
          if (pausedByUser) return
          val stillCharging = DeviceTelemetry.readBatteryInfo(context).isCharging
          val stillEnabled = SettingsRepository(context).settings.value.autoAodOnCharge
          if (!stillCharging || !stillEnabled) {
            stopSelf()
            return
          }
          // Brief delay so Android finishes its screen-off/lock transition cleanly
          handler.removeCallbacks(relaunchRunnable)
          handler.postDelayed(relaunchRunnable, SCREEN_OFF_RELAUNCH_DELAY_MS)
        }
      }
    }
  }

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
    registerDynamicReceiver()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_PAUSE -> {
        pausedByUser = true
        handler.removeCallbacks(relaunchRunnable)
        releaseWakeLock()
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_STOP -> {
        handler.removeCallbacks(relaunchRunnable)
        releaseWakeLock()
        stopSelf()
        return START_NOT_STICKY
      }
    }

    pausedByUser = false
    val notification = buildNotification()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }

    val isCharging = DeviceTelemetry.readBatteryInfo(this).isCharging
    val enabled = SettingsRepository(this).settings.value.autoAodOnCharge
    if (!isCharging || !enabled) {
      stopSelf()
      return START_NOT_STICKY
    }

    val showNow = intent?.getBooleanExtra(EXTRA_SHOW_CLOCK_NOW, false) == true
    if (showNow) {
      handler.removeCallbacks(relaunchRunnable)
      handler.post(relaunchRunnable)
    }

    return START_STICKY
  }

  override fun onDestroy() {
    handler.removeCallbacks(relaunchRunnable)
    releaseWakeLock()
    if (receiverRegistered) {
      runCatching { unregisterReceiver(screenAndPowerReceiver) }
      receiverRegistered = false
    }
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun registerDynamicReceiver() {
    if (receiverRegistered) return
    val filter = IntentFilter().apply {
      addAction(Intent.ACTION_SCREEN_OFF)
      addAction(Intent.ACTION_POWER_DISCONNECTED)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      registerReceiver(screenAndPowerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
    } else {
      registerReceiver(screenAndPowerReceiver, filter)
    }
    receiverRegistered = true
  }

  @Suppress("DEPRECATION")
  private fun wakeScreenBriefly() {
    runCatching {
      val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
      releaseWakeLock()
      val lock = pm.newWakeLock(
        PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
          PowerManager.ACQUIRE_CAUSES_WAKEUP or
          PowerManager.ON_AFTER_RELEASE,
        "standbydisplay:charging_aod_wake",
      )
      lock.setReferenceCounted(false)
      lock.acquire(2_500L)
      wakeLock = lock
    }
  }

  private fun releaseWakeLock() {
    runCatching {
      if (wakeLock?.isHeld == true) {
        wakeLock?.release()
      }
    }
    wakeLock = null
  }

  private fun launchClockActivity() {
    // Requires SYSTEM_ALERT_WINDOW on Android 10+ for reliable background launch after screen-off
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
      return
    }
    wakeScreenBriefly()
    val launchIntent = Intent(this, MainActivity::class.java).apply {
      addFlags(
        Intent.FLAG_ACTIVITY_NEW_TASK or
          Intent.FLAG_ACTIVITY_SINGLE_TOP or
          Intent.FLAG_ACTIVITY_CLEAR_TOP or
          Intent.FLAG_ACTIVITY_NO_ANIMATION,
      )
      putExtra(MainActivity.EXTRA_FROM_CHARGING_AOD, true)
    }
    runCatching { startActivity(launchIntent) }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java) ?: return
      val channel = NotificationChannel(
        CHANNEL_ID,
        getString(R.string.aod_notif_channel_name),
        NotificationManager.IMPORTANCE_MIN,
      ).apply {
        description = getString(R.string.aod_notif_channel_desc)
        setShowBadge(false)
        enableLights(false)
        enableVibration(false)
        setSound(null, null)
      }
      manager.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(): Notification {
    val openIntent = Intent(this, MainActivity::class.java).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
    val openPending = PendingIntent.getActivity(
      this,
      0,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val pauseIntent = Intent(this, ChargingAodService::class.java).apply {
      action = ACTION_PAUSE
    }
    val pausePending = PendingIntent.getService(
      this,
      1,
      pauseIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(getString(R.string.aod_notif_title))
      .setContentText(getString(R.string.aod_notif_text))
      .setOngoing(true)
      .setSilent(true)
      .setPriority(NotificationCompat.PRIORITY_MIN)
      .setCategory(NotificationCompat.CATEGORY_SERVICE)
      .setContentIntent(openPending)
      .addAction(0, getString(R.string.action_pause_aod), pausePending)
      .build()
  }

  companion object {
    private const val CHANNEL_ID = "noctis_charging_aod"
    private const val NOTIFICATION_ID = 4077
    private const val SCREEN_OFF_RELAUNCH_DELAY_MS = 450L

    private const val ACTION_START = "com.example.action.START_CHARGING_AOD"
    private const val ACTION_PAUSE = "com.example.action.PAUSE_CHARGING_AOD"
    private const val ACTION_STOP = "com.example.action.STOP_CHARGING_AOD"
    private const val EXTRA_SHOW_CLOCK_NOW = "extra_show_clock_now"

    fun start(context: Context, showClockNow: Boolean = false) {
      val intent = Intent(context.applicationContext, ChargingAodService::class.java).apply {
        action = ACTION_START
        putExtra(EXTRA_SHOW_CLOCK_NOW, showClockNow)
      }
      runCatching {
        ContextCompat.startForegroundService(context.applicationContext, intent)
      }
    }

    fun startIfChargingAndEnabled(context: Context, showClockNow: Boolean = false) {
      val enabled = SettingsRepository(context).settings.value.autoAodOnCharge
      val charging = DeviceTelemetry.readBatteryInfo(context).isCharging
      if (enabled && charging) {
        start(context, showClockNow = showClockNow)
      }
    }

    fun stop(context: Context) {
      runCatching {
        context.applicationContext.stopService(
          Intent(context.applicationContext, ChargingAodService::class.java)
        )
      }
    }
  }
}
