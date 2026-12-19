package com.example.service

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.example.data.DeviceTelemetry
import com.example.data.SettingsRepository

/**
 * Disabled in the manifest by default so the app never wakes up or consumes RAM when the user
 * does not opt into Auto-AOD on charge.
 */
class PowerConnectionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val enabled = SettingsRepository(context).settings.value.autoAodOnCharge
    when (intent.action) {
      Intent.ACTION_POWER_CONNECTED -> {
        if (enabled) {
          ChargingAodService.wakeAndLaunchNow(context)
          ChargingAodService.start(context, showClockNow = true)
        }
      }
      Intent.ACTION_POWER_DISCONNECTED -> {
        ChargingAodService.sendCloseClockBroadcast(context)
        ChargingAodService.stop(context)
      }
      Intent.ACTION_BOOT_COMPLETED -> {
        if (enabled && DeviceTelemetry.readBatteryInfo(context).isCharging) {
          ChargingAodService.start(context, showClockNow = true)
        }
      }
    }
  }

  companion object {
    fun setEnabled(context: Context, enabled: Boolean) {
      val component = ComponentName(context.applicationContext, PowerConnectionReceiver::class.java)
      val state = if (enabled) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
      } else {
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
      }
      context.applicationContext.packageManager.setComponentEnabledSetting(
        component,
        state,
        PackageManager.DONT_KILL_APP,
      )
    }
  }
}
