package com.example.service

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.example.data.SettingsRepository

/**
 * Disabled in the manifest by default so the app never wakes up or consumes RAM when the user
 * does not opt into Auto-AOD on charge.
 */
class PowerConnectionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    when (intent.action) {
      Intent.ACTION_POWER_CONNECTED -> {
        val enabled = SettingsRepository(context).settings.value.autoAodOnCharge
        if (enabled) {
          ChargingAodService.start(context, showClockNow = true)
        }
      }
      Intent.ACTION_POWER_DISCONNECTED -> {
        ChargingAodService.stop(context)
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
