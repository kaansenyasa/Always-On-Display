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
 * Lightweight foreground service that exists ONLY while the phone is plugged in AND the user
 * enabled Auto-AOD mode. The moment power is disconnected (or the user taps "Duraklat"), this
 * service stops itself immediately so zero RAM is consumed while unplugged.
 *
 * Uses a combined WakeLock + direct activity launch (when SYSTEM_ALERT_WINDOW is granted) +
 * high-priority Full-Screen Intent notification fallback so StandBy Display opens reliably
 * whether the screen is ON or OFF when plugged in, and re-opens if the power button is pressed
 * while charging.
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
    triggerClockLaunch(this)
  }

  private val screenAndPowerReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
      when (intent.action) {
        Intent.ACTION_POWER_DISCONNECTED -> {
          handler.removeCallbacks(relaunchRunnable)
          sendCloseClockBroadcast(context)
          cancelWakeNotification(context)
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
          handler.removeCallbacks(relaunchRunnable)
          handler.postDelayed(relaunchRunnable, SCREEN_OFF_RELAUNCH_DELAY_MS)
        }
      }
    }
  }

  override fun onCreate() {
    super.onCreate()
    createNotificationChannels(this)
    registerDynamicReceiver()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_PAUSE -> {
        pausedByUser = true
        handler.removeCallbacks(relaunchRunnable)
        cancelWakeNotification(this)
        releaseWakeLock()
        stopSelf()
        return START_NOT_STICKY
      }
      ACTION_STOP -> {
        handler.removeCallbacks(relaunchRunnable)
        cancelWakeNotification(this)
        releaseWakeLock()
        stopSelf()
        return START_NOT_STICKY
      }
    }

    pausedByUser = false
    val notification = buildServiceNotification()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      startForeground(
        SERVICE_NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(SERVICE_NOTIFICATION_ID, notification)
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
    cancelWakeNotification(this)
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

  private fun releaseWakeLock() {
    runCatching {
      if (wakeLock?.isHeld == true) wakeLock?.release()
    }
    wakeLock = null
  }

  private fun triggerClockLaunch(context: Context) {
    releaseWakeLock()
    wakeLock = acquireBriefWakeLock(context)
    launchClockOrFullScreenIntent(context)
  }

  private fun buildServiceNotification(): Notification {
    val openPending = buildOpenPendingIntent(this, requestCode = 10)
    val pauseIntent = Intent(this, ChargingAodService::class.java).apply {
      action = ACTION_PAUSE
    }
    val pausePending = PendingIntent.getService(
      this,
      11,
      pauseIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    return NotificationCompat.Builder(this, SERVICE_CHANNEL_ID)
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
    private const val SERVICE_CHANNEL_ID = "standby_display_charging_service"
    private const val WAKE_CHANNEL_ID = "standby_display_charging_wake"
    private const val SERVICE_NOTIFICATION_ID = 4077
    private const val WAKE_NOTIFICATION_ID = 4078
    private const val SCREEN_OFF_RELAUNCH_DELAY_MS = 450L

    const val ACTION_CLOSE_CLOCK_UI = "com.example.action.CLOSE_CLOCK_UI"
    private const val ACTION_START = "com.example.action.START_CHARGING_AOD"
    private const val ACTION_PAUSE = "com.example.action.PAUSE_CHARGING_AOD"
    private const val ACTION_STOP = "com.example.action.STOP_CHARGING_AOD"
    private const val EXTRA_SHOW_CLOCK_NOW = "extra_show_clock_now"

    fun sendCloseClockBroadcast(context: Context) {
      val app = context.applicationContext
      runCatching {
        app.sendBroadcast(
          Intent(ACTION_CLOSE_CLOCK_UI).setPackage(app.packageName)
        )
      }
    }

    fun wakeAndLaunchNow(context: Context) {
      val app = context.applicationContext
      createNotificationChannels(app)
      acquireBriefWakeLock(app)
      launchClockOrFullScreenIntent(app)
    }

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
      cancelWakeNotification(context)
      runCatching {
        context.applicationContext.stopService(
          Intent(context.applicationContext, ChargingAodService::class.java)
        )
      }
    }

    fun cancelWakeNotification(context: Context) {
      runCatching {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.cancel(WAKE_NOTIFICATION_ID)
      }
    }

    @Suppress("DEPRECATION")
    private fun acquireBriefWakeLock(context: Context): PowerManager.WakeLock? =
      runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
        val lock = pm.newWakeLock(
          PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
            PowerManager.ACQUIRE_CAUSES_WAKEUP or
            PowerManager.ON_AFTER_RELEASE,
          "standbydisplay:charging_aod_wake",
        )
        lock.setReferenceCounted(false)
        lock.acquire(4_000L)
        lock
      }.getOrNull()

    private fun buildOpenPendingIntent(context: Context, requestCode: Int): PendingIntent {
      val launchIntent = Intent(context, MainActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_NO_ANIMATION or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
        )
        putExtra(MainActivity.EXTRA_FROM_CHARGING_AOD, true)
      }
      return PendingIntent.getActivity(
        context,
        requestCode,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    }

    private fun launchClockOrFullScreenIntent(context: Context) {
      val launchIntent = Intent(context, MainActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_NO_ANIMATION or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT,
        )
        putExtra(MainActivity.EXTRA_FROM_CHARGING_AOD, true)
      }

      // Path 1: Direct start when overlay permission is granted (works whether screen is ON or OFF)
      val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
      if (canOverlay) {
        runCatching { context.startActivity(launchIntent) }
      }

      // Path 2: High-priority Full-Screen Intent notification (reliably pierces lock screen on wake)
      runCatching {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
          ?: return
        val fullScreenPending = buildOpenPendingIntent(context, requestCode = 12)
        val wakeNotification = NotificationCompat.Builder(context, WAKE_CHANNEL_ID)
          .setSmallIcon(R.mipmap.ic_launcher)
          .setContentTitle(context.getString(R.string.app_name))
          .setContentText(context.getString(R.string.aod_wake_notif_text))
          .setPriority(NotificationCompat.PRIORITY_MAX)
          .setCategory(NotificationCompat.CATEGORY_ALARM)
          .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
          .setAutoCancel(true)
          .setSilent(true)
          .setTimeoutAfter(6_000L)
          .setContentIntent(fullScreenPending)
          .setFullScreenIntent(fullScreenPending, true)
          .build()
        manager.notify(WAKE_NOTIFICATION_ID, wakeNotification)
      }
    }

    private fun createNotificationChannels(context: Context) {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
      val manager = context.getSystemService(NotificationManager::class.java) ?: return
      val serviceChannel = NotificationChannel(
        SERVICE_CHANNEL_ID,
        context.getString(R.string.aod_notif_channel_name),
        NotificationManager.IMPORTANCE_MIN,
      ).apply {
        description = context.getString(R.string.aod_notif_channel_desc)
        setShowBadge(false)
        enableLights(false)
        enableVibration(false)
        setSound(null, null)
      }
      val wakeChannel = NotificationChannel(
        WAKE_CHANNEL_ID,
        context.getString(R.string.aod_wake_channel_name),
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = context.getString(R.string.aod_wake_channel_desc)
        setShowBadge(false)
        enableLights(false)
        enableVibration(false)
        setSound(null, null)
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
      }
      manager.createNotificationChannel(serviceChannel)
      manager.createNotificationChannel(wakeChannel)
    }
  }
}
