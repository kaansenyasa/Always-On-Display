package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BurnInMode
import com.example.data.CitySearchResult
import com.example.data.ClockOrientation
import com.example.data.ClockSettings
import com.example.data.ClockSize
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledHairline
import com.example.ui.theme.OledSurface
import com.example.ui.theme.OledSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

data class AutoAodPermissions(
  val hasOverlay: Boolean,
  val hasFullScreenIntent: Boolean,
  val ignoringBatteryOptimizations: Boolean,
  val hasNotifications: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
  settings: ClockSettings,
  weatherState: WeatherUiState,
  permissions: AutoAodPermissions,
  onDismiss: () -> Unit,
  onAutoAodOnChargeChange: (Boolean) -> Unit,
  onGrantOverlayPermission: () -> Unit,
  onGrantFullScreenIntent: () -> Unit,
  onGrantBatteryOptimization: () -> Unit,
  onGrantNotifications: () -> Unit,
  onTestBurnInNow: () -> Unit,
  onBurnInModeChange: (BurnInMode) -> Unit,
  onShiftIntervalChange: (Int) -> Unit,
  onCheckerPixelSizeChange: (Int) -> Unit,
  onBrightnessChange: (Float) -> Unit,
  onClockSizeChange: (ClockSize) -> Unit,
  onInfoSizeScaleChange: (Float) -> Unit,
  onOrientationChange: (ClockOrientation) -> Unit,
  onUse24HourChange: (Boolean) -> Unit,
  onShowSecondsChange: (Boolean) -> Unit,
  onShowDateChange: (Boolean) -> Unit,
  onShowBatteryDetailsChange: (Boolean) -> Unit,
  onShowNextAlarmChange: (Boolean) -> Unit,
  onShowWeatherChange: (Boolean) -> Unit,
  onKeepScreenOnChange: (Boolean) -> Unit,
  onUseFahrenheitChange: (Boolean) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSearchCities: () -> Unit,
  onSelectCity: (CitySearchResult) -> Unit,
  onUseDeviceLocation: () -> Unit,
  onRefreshWeather: () -> Unit,
  onClearLocation: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = OledSurface,
    contentColor = TextPrimary,
    scrimColor = Color.Black.copy(alpha = 0.72f),
    dragHandle = {
      Surface(
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
        color = OledHairline,
        shape = RoundedCornerShape(2.dp),
      ) {
        Spacer(modifier = Modifier.size(width = 36.dp, height = 4.dp))
      }
    },
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      // Sheet header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.settings_title),
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
        )
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("close_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.cd_close_settings),
            tint = TextSecondary,
          )
        }
      }

      // Section 1: Charging Auto-Launch (optional, 0 RAM when unplugged, live permission checklist)
      SettingsSection(title = stringResource(R.string.section_auto_start)) {
        ToggleRow(
          label = stringResource(R.string.toggle_auto_aod),
          checked = settings.autoAodOnCharge,
          onCheckedChange = onAutoAodOnChargeChange,
          tag = "toggle_auto_aod",
        )
        Text(
          text = stringResource(R.string.auto_aod_description),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        if (settings.autoAodOnCharge) {
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.auto_aod_checklist_hint),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = TextTertiary,
          )
          PermissionCheckRow(
            label = stringResource(R.string.action_grant_overlay),
            granted = permissions.hasOverlay,
            onClick = onGrantOverlayPermission,
            tag = "grant_overlay_permission_button",
          )
          PermissionCheckRow(
            label = stringResource(R.string.action_grant_fullscreen),
            granted = permissions.hasFullScreenIntent,
            onClick = onGrantFullScreenIntent,
            tag = "grant_fullscreen_permission_button",
          )
          PermissionCheckRow(
            label = stringResource(R.string.action_grant_battery),
            granted = permissions.ignoringBatteryOptimizations,
            onClick = onGrantBatteryOptimization,
            tag = "grant_battery_optimization_button",
          )
          PermissionCheckRow(
            label = stringResource(R.string.action_grant_notifications),
            granted = permissions.hasNotifications,
            onClick = onGrantNotifications,
            tag = "grant_notifications_button",
          )
        }
      }

      HorizontalDivider(color = OledHairline)

      // Section 2: AMOLED Burn-In Protection
      SettingsSection(title = stringResource(R.string.section_burn_in)) {
        Text(
          text = stringResource(R.string.burn_in_mode_label),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val modes = listOf(
            BurnInMode.HYBRID to R.string.burn_in_hybrid,
            BurnInMode.DRIFT to R.string.burn_in_drift,
            BurnInMode.CHECKERBOARD to R.string.burn_in_checkerboard,
            BurnInMode.OFF to R.string.burn_in_off,
          )
          modes.forEach { (mode, labelRes) ->
            MinimalChip(
              label = stringResource(labelRes),
              selected = settings.burnInMode == mode,
              onClick = { onBurnInModeChange(mode) },
              modifier = Modifier.testTag("burn_in_chip_${mode.storageKey}"),
            )
          }
        }

        if (settings.burnInMode != BurnInMode.OFF) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.burn_in_interval_label),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(
              15 to R.string.interval_15s,
              30 to R.string.interval_30s,
              60 to R.string.interval_60s,
              120 to R.string.interval_2m,
            ).forEach { (sec, labelRes) ->
              MinimalChip(
                label = stringResource(labelRes),
                selected = settings.shiftIntervalSeconds == sec,
                onClick = { onShiftIntervalChange(sec) },
                modifier = Modifier.testTag("interval_chip_$sec"),
              )
            }
          }
        }

        if (settings.burnInMode == BurnInMode.CHECKERBOARD || settings.burnInMode == BurnInMode.HYBRID) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.checkerboard_scale_label),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MinimalChip(
              label = stringResource(R.string.checkerboard_1px),
              selected = settings.checkerboardPixelSize == 1,
              onClick = { onCheckerPixelSizeChange(1) },
              modifier = Modifier.testTag("checker_1px_chip"),
            )
            MinimalChip(
              label = stringResource(R.string.checkerboard_2px),
              selected = settings.checkerboardPixelSize == 2,
              onClick = { onCheckerPixelSizeChange(2) },
              modifier = Modifier.testTag("checker_2px_chip"),
            )
          }
        }

        Text(
          text = stringResource(R.string.burn_in_hint),
          style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
          color = TextTertiary,
        )

        if (settings.burnInMode != BurnInMode.OFF) {
          OutlinedButton(
            onClick = {
              onTestBurnInNow()
              onDismiss()
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("test_shift_now_button"),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, OledHairline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
          ) {
            Text(text = stringResource(R.string.action_test_shift_now))
          }
        }
      }

      HorizontalDivider(color = OledHairline)

      // Section 3: Display & Readability
      SettingsSection(title = stringResource(R.string.section_display)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.brightness_label),
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
          )
          Text(
            text = "%${(settings.brightnessLevel * 100).toInt()}",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
          )
        }
        Slider(
          value = settings.brightnessLevel,
          onValueChange = onBrightnessChange,
          valueRange = 0.14f..1.0f,
          colors = SliderDefaults.colors(
            thumbColor = TextPrimary,
            activeTrackColor = TextPrimary,
            inactiveTrackColor = OledHairline,
          ),
          modifier = Modifier.testTag("brightness_slider"),
        )

        Text(
          text = stringResource(R.string.clock_size_label),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          val sizes = listOf(
            ClockSize.COMPACT to R.string.size_compact,
            ClockSize.NORMAL to R.string.size_normal,
            ClockSize.LARGE to R.string.size_large,
          )
          sizes.forEach { (size, labelRes) ->
            MinimalChip(
              label = stringResource(labelRes),
              selected = settings.clockSize == size,
              onClick = { onClockSizeChange(size) },
              modifier = Modifier.testTag("size_chip_${size.storageKey}"),
            )
          }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.info_size_label),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
          Text(
            text = "%${Math.round(settings.infoSizeScale * 100)}",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
          )
        }
        Slider(
          value = settings.infoSizeScale,
          onValueChange = onInfoSizeScaleChange,
          valueRange = 0.75f..1.85f,
          steps = 21,
          colors = SliderDefaults.colors(
            thumbColor = TextPrimary,
            activeTrackColor = TextPrimary,
            inactiveTrackColor = OledHairline,
          ),
          modifier = Modifier.testTag("info_size_slider"),
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = stringResource(R.string.orientation_label),
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          val orientations = listOf(
            ClockOrientation.AUTO to R.string.orientation_auto,
            ClockOrientation.LANDSCAPE to R.string.orientation_landscape,
            ClockOrientation.PORTRAIT to R.string.orientation_portrait,
          )
          orientations.forEach { (orientation, labelRes) ->
            MinimalChip(
              label = stringResource(labelRes),
              selected = settings.orientation == orientation,
              onClick = { onOrientationChange(orientation) },
              modifier = Modifier.testTag("orientation_chip_${orientation.storageKey}"),
            )
          }
        }

        Spacer(modifier = Modifier.height(4.dp))
        ToggleRow(
          label = stringResource(R.string.toggle_24h),
          checked = settings.use24Hour,
          onCheckedChange = onUse24HourChange,
          tag = "toggle_24h",
        )
        ToggleRow(
          label = stringResource(R.string.toggle_seconds),
          checked = settings.showSeconds,
          onCheckedChange = onShowSecondsChange,
          tag = "toggle_seconds",
        )
        ToggleRow(
          label = stringResource(R.string.toggle_date),
          checked = settings.showDate,
          onCheckedChange = onShowDateChange,
          tag = "toggle_date",
        )
        ToggleRow(
          label = stringResource(R.string.toggle_battery_details),
          checked = settings.showBatteryDetails,
          onCheckedChange = onShowBatteryDetailsChange,
          tag = "toggle_battery_details",
        )
        ToggleRow(
          label = stringResource(R.string.toggle_next_alarm),
          checked = settings.showNextAlarm,
          onCheckedChange = onShowNextAlarmChange,
          tag = "toggle_next_alarm",
        )
        ToggleRow(
          label = stringResource(R.string.toggle_weather),
          checked = settings.showWeather,
          onCheckedChange = onShowWeatherChange,
          tag = "toggle_weather",
        )
        ToggleRow(
          label = stringResource(R.string.toggle_fahrenheit),
          checked = settings.useFahrenheit,
          onCheckedChange = onUseFahrenheitChange,
          tag = "toggle_fahrenheit",
        )
        ToggleRow(
          label = stringResource(R.string.toggle_keep_screen_on),
          checked = settings.keepScreenOn,
          onCheckedChange = onKeepScreenOnChange,
          tag = "toggle_keep_screen_on",
        )
      }

      HorizontalDivider(color = OledHairline)

      // Section 4: Weather & Location (Open-Meteo zero-key real data)
      SettingsSection(title = stringResource(R.string.section_weather)) {
        // Active location readout
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = OledSurfaceElevated,
          border = BorderStroke(1.dp, OledHairline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = settings.cityName ?: stringResource(R.string.location_not_set),
                style = MaterialTheme.typography.titleMedium,
                color = if (settings.cityName != null) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val w = weatherState.weather
              if (weatherState.isLoading) {
                Text(
                  text = stringResource(R.string.weather_loading),
                  style = MaterialTheme.typography.bodyMedium,
                  color = TextTertiary,
                )
              } else if (w != null && settings.hasLocation) {
                Text(
                  text = "${w.formattedTemp(settings.useFahrenheit)} · ${stringResource(w.condition.labelRes)}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = TextSecondary,
                )
              }
            }
            if (settings.hasLocation) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = onRefreshWeather,
                  modifier = Modifier.testTag("sheet_refresh_weather_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.cd_refresh_weather),
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp),
                  )
                }
                TextButton(
                  onClick = onClearLocation,
                  modifier = Modifier.testTag("clear_location_button"),
                ) {
                  Text(
                    text = stringResource(R.string.action_clear_location),
                    color = TextSecondary,
                  )
                }
              }
            }
          }
        }

        // City search input
        OutlinedTextField(
          value = weatherState.searchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = {
            Text(
              text = stringResource(R.string.city_search_hint),
              color = TextTertiary,
            )
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("city_search_input"),
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = TextPrimary,
            unfocusedBorderColor = OledHairline,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            cursorColor = TextPrimary,
            focusedContainerColor = OledBlack,
            unfocusedContainerColor = OledBlack,
          ),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { onSearchCities() }),
          trailingIcon = {
            if (weatherState.isSearching) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = TextPrimary,
              )
            } else {
              IconButton(
                onClick = onSearchCities,
                modifier = Modifier.testTag("city_search_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Search,
                  contentDescription = stringResource(R.string.action_search_city),
                  tint = TextPrimary,
                )
              }
            }
          },
        )

        // Search results list
        if (weatherState.searchResults.isNotEmpty()) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = OledSurfaceElevated,
            border = BorderStroke(1.dp, OledHairline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column {
              weatherState.searchResults.forEachIndexed { index, city ->
                if (index > 0) HorizontalDivider(color = OledHairline)
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectCity(city) }
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("city_result_$index"),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = city.displayLabel,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        } else if (weatherState.searchPerformed && !weatherState.isSearching && weatherState.errorMessageRes == null) {
          Text(
            text = stringResource(R.string.weather_no_results),
            style = MaterialTheme.typography.bodyMedium,
            color = TextTertiary,
          )
        }

        // One-tap optional coarse location button
        OutlinedButton(
          onClick = onUseDeviceLocation,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("use_device_location_button"),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, OledHairline),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
        ) {
          Icon(
            imageVector = Icons.Filled.LocationOn,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(text = stringResource(R.string.action_use_location))
        }

        val messageRes = weatherState.statusMessageRes ?: weatherState.errorMessageRes
        if (messageRes != null) {
          Text(
            text = stringResource(messageRes),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
      }
    }
  }
}

@Composable
private fun SettingsSection(
  title: String,
  content: @Composable () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = title.uppercase(),
      style = MaterialTheme.typography.titleSmall,
      color = TextTertiary,
    )
    content()
  }
}

@Composable
private fun MinimalChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    modifier = modifier,
    label = {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
      )
    },
    shape = RoundedCornerShape(10.dp),
    colors = FilterChipDefaults.filterChipColors(
      containerColor = OledBlack,
      labelColor = TextSecondary,
      selectedContainerColor = TextPrimary,
      selectedLabelColor = OledBlack,
    ),
    border = FilterChipDefaults.filterChipBorder(
      enabled = true,
      selected = selected,
      borderColor = OledHairline,
      selectedBorderColor = TextPrimary,
      borderWidth = 1.dp,
      selectedBorderWidth = 1.dp,
    ),
  )
}

@Composable
private fun ToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  tag: String,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onCheckedChange(!checked) }
      .padding(vertical = 4.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      color = TextPrimary,
      modifier = Modifier
        .weight(1f)
        .padding(end = 12.dp),
    )
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = OledBlack,
        checkedTrackColor = TextPrimary,
        uncheckedThumbColor = TextSecondary,
        uncheckedTrackColor = OledBlack,
        uncheckedBorderColor = OledHairline,
      ),
    )
  }
}

@Composable
private fun PermissionCheckRow(
  label: String,
  granted: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (granted) OledSurfaceElevated else OledBlack,
    border = BorderStroke(1.dp, if (granted) OledHairline else TextSecondary),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag(tag),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        color = TextPrimary,
        modifier = Modifier
          .weight(1f)
          .padding(end = 12.dp),
      )
      Text(
        text = stringResource(if (granted) R.string.perm_status_ok else R.string.perm_status_missing),
        style = MaterialTheme.typography.labelLarge.copy(
          fontWeight = if (granted) FontWeight.Normal else FontWeight.SemiBold,
        ),
        color = if (granted) TextSecondary else TextPrimary,
      )
    }
  }
}
