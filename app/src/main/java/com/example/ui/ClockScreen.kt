package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BatteryInfo
import com.example.data.BurnInMode
import com.example.data.ClockSettings
import com.example.data.PlugType
import com.example.ui.components.AlarmGlyph
import com.example.ui.components.BatteryGlyph
import com.example.ui.components.ChargingBoltGlyph
import com.example.ui.components.CheckerboardOverlay
import com.example.ui.components.DriftGlyph
import com.example.ui.components.WeatherGlyph
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledHairline
import com.example.ui.theme.OledSurfaceElevated
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClockScreen(
  settings: ClockSettings,
  currentTimeMillis: Long,
  batteryInfo: BatteryInfo,
  nextAlarm: String?,
  weatherState: WeatherUiState,
  burnInState: BurnInState,
  onOpenSettings: () -> Unit,
  onTestBurnIn: () -> Unit,
  onRefreshWeather: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var controlsVisible by remember { mutableStateOf(false) }

  // Auto-hide controls after 4.5s so the screen returns to pure distraction-free OLED black
  LaunchedEffect(controlsVisible) {
    if (controlsVisible) {
      delay(4500L)
      controlsVisible = false
    }
  }

  val locale = Locale.getDefault()
  val dateObj = remember(currentTimeMillis) { Date(currentTimeMillis) }
  val timePattern = if (settings.use24Hour) "HH:mm" else "h:mm"
  val hourMinuteText = remember(currentTimeMillis / 1000L, settings.use24Hour) {
    SimpleDateFormat(timePattern, locale).format(dateObj)
  }
  val secondsText = remember(currentTimeMillis / 1000L, settings.showSeconds) {
    if (settings.showSeconds) SimpleDateFormat("ss", locale).format(dateObj) else null
  }
  val amPmText = remember(currentTimeMillis / 60000L, settings.use24Hour) {
    if (!settings.use24Hour) {
      SimpleDateFormat("a", Locale.US).format(dateObj)
    } else {
      null
    }
  }
  val dateText = remember(currentTimeMillis / 60000L, settings.showDate) {
    if (settings.showDate) {
      SimpleDateFormat("EEE, d MMM", locale).format(dateObj)
    } else {
      null
    }
  }

  // Dim white pixels directly on AMOLED rather than overlaying translucent sheets
  val primaryWhite = Color.White.copy(alpha = settings.brightnessLevel.coerceIn(0.14f, 1.0f))
  val secondaryWhite = Color.White.copy(alpha = (settings.brightnessLevel * 0.68f).coerceIn(0.12f, 0.78f))
  val subtleWhite = Color.White.copy(alpha = (settings.brightnessLevel * 0.45f).coerceIn(0.10f, 0.56f))

  val driftEnabled =
    settings.burnInMode == BurnInMode.DRIFT || settings.burnInMode == BurnInMode.HYBRID
  val checkerboardEnabled =
    settings.burnInMode == BurnInMode.CHECKERBOARD || settings.burnInMode == BurnInMode.HYBRID

  val clockSurfaceCd = stringResource(R.string.cd_clock_surface)

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(OledBlack)
      .semantics { contentDescription = clockSurfaceCd }
      .testTag("clock_surface")
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
      ) {
        controlsVisible = !controlsVisible
      },
  ) {
    val safeWidth = maxWidth
    val safeHeight = maxHeight
    val isLandscape = safeWidth > safeHeight

    val baseClockSp = if (isLandscape) {
      (min(safeHeight * 0.54f, safeWidth * 0.24f)).value
    } else {
      (min(safeWidth * 0.27f, safeHeight * 0.16f)).value
    }
    val clockFontSp = (baseClockSp * settings.clockSize.scaleFactor).coerceIn(48f, 210f).sp
    val secondsFontSp = (clockFontSp.value * 0.34f).coerceIn(18f, 54f).sp
    val baseMetaSp = if (isLandscape) 16f else 15f
    val infoScale = settings.infoSizeScale.coerceIn(0.75f, 1.85f)
    val metaFontSp = (baseMetaSp * infoScale).coerceIn(11f, 32f).sp
    val subMetaFontSp = ((baseMetaSp - 1.5f) * infoScale).coerceIn(10f, 28f).sp
    val alarmMetaFontSp = ((baseMetaSp - 0.5f) * infoScale).coerceIn(10.5f, 30f).sp
    val iconScale = (metaFontSp.value / baseMetaSp)
    val spacingScale = infoScale.coerceIn(0.85f, 1.35f)
    val metaClusterGap = (16f * spacingScale).dp
    val metaLineGap = (8f * spacingScale).dp
    val metaItemGap = (6f * spacingScale).dp

    // Safe orbital drift bounds that keep all text comfortably inside visible margins
    val maxDriftX = if (isLandscape) (safeWidth * 0.14f) else (safeWidth * 0.08f)
    val maxDriftY = if (isLandscape) (safeHeight * 0.12f) else (safeHeight * 0.18f)

    val (normX, normY) = remember(burnInState.step, driftEnabled) {
      if (driftEnabled) BurnInMath.normalizedOffset(burnInState.step) else 0f to 0f
    }

    val animDuration = if (burnInState.isTestingPulse) 450 else 1600
    val animEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
    val offsetX by animateDpAsState(
      targetValue = maxDriftX * normX,
      animationSpec = tween(durationMillis = animDuration, easing = animEasing),
      label = "burn_in_offset_x",
    )
    val offsetY by animateDpAsState(
      targetValue = maxDriftY * normY,
      animationSpec = tween(durationMillis = animDuration, easing = animEasing),
      label = "burn_in_offset_y",
    )

    // Centered clock cluster with smooth OLED burn-in drift
    Box(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 24.dp, vertical = 20.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier
          .offset(x = offsetX, y = offsetY)
          .testTag("clock_cluster"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 10.dp else 14.dp),
      ) {
        // Pure giant monochrome white clock digits
        Row(
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.Center,
        ) {
          Text(
            text = hourMinuteText,
            style = TextStyle(
              fontFamily = OutfitFontFamily,
              fontWeight = FontWeight.Light,
              fontSize = clockFontSp,
              lineHeight = clockFontSp,
              letterSpacing = (-2).sp,
              fontFeatureSettings = "tnum",
              color = primaryWhite,
            ),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.testTag("clock_time_text"),
          )
          if (secondsText != null || amPmText != null) {
            Column(
              modifier = Modifier.padding(start = 8.dp, bottom = (clockFontSp.value * 0.14f).dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
              horizontalAlignment = Alignment.Start,
            ) {
              if (secondsText != null) {
                Text(
                  text = secondsText,
                  style = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Light,
                    fontSize = secondsFontSp,
                    lineHeight = secondsFontSp,
                    fontFeatureSettings = "tnum",
                    color = secondaryWhite,
                  ),
                  maxLines = 1,
                  modifier = Modifier.testTag("clock_seconds_text"),
                )
              }
              if (amPmText != null) {
                Text(
                  text = amPmText,
                  style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = (secondsFontSp.value * 0.48f).coerceIn(11f, 18f).sp,
                    letterSpacing = 1.sp,
                    color = subtleWhite,
                  ),
                  maxLines = 1,
                )
              }
            }
          }
        }

        // Single quiet horizontal metadata strip: date · battery · weather · next alarm
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(metaClusterGap, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(metaLineGap, Alignment.CenterVertically),
        ) {
          if (dateText != null) {
            Text(
              text = dateText,
              style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = metaFontSp,
                letterSpacing = 0.2.sp,
                color = secondaryWhite,
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("clock_date_text"),
            )
          }

          // Battery status chip (minimal inline glyph + percent + optional plug/temp)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(metaItemGap),
            modifier = Modifier.testTag("clock_battery_row"),
          ) {
            if (batteryInfo.isCharging && !batteryInfo.isFull) {
              ChargingBoltGlyph(
                tint = primaryWhite,
                modifier = Modifier.size((11f * iconScale).dp, (14f * iconScale).dp),
              )
            }
            BatteryGlyph(
              levelPercent = batteryInfo.levelPercent,
              isCharging = batteryInfo.isCharging,
              tint = secondaryWhite,
              contentDescription = stringResource(R.string.cd_battery_icon),
              modifier = Modifier.size((22f * iconScale).dp, (12f * iconScale).dp),
            )
            Text(
              text = "%${batteryInfo.levelPercent}",
              style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = metaFontSp,
                fontFeatureSettings = "tnum",
                color = secondaryWhite,
              ),
              maxLines = 1,
            )
            if (settings.showBatteryDetails) {
              val detailParts = buildList {
                if (batteryInfo.isFull) {
                  add(stringResource(R.string.battery_full))
                } else if (batteryInfo.isCharging) {
                  when (batteryInfo.plugType) {
                    PlugType.AC -> add(stringResource(R.string.charging_ac))
                    PlugType.USB -> add(stringResource(R.string.charging_usb))
                    PlugType.WIRELESS -> add(stringResource(R.string.charging_wireless))
                    PlugType.NONE -> {}
                  }
                }
                batteryInfo.temperatureC?.let { temp ->
                  val displayTemp = if (settings.useFahrenheit) (temp * 9.0 / 5.0) + 32.0 else temp
                  add("${Math.round(displayTemp)}°")
                }
              }
              if (detailParts.isNotEmpty()) {
                Text(
                  text = detailParts.joinToString(" · "),
                  style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = subMetaFontSp,
                    fontFeatureSettings = "tnum",
                    color = subtleWhite,
                  ),
                  maxLines = 1,
                )
              }
            }
          }

          // Weather inline readout (real Open-Meteo data only — never fake!)
          if (settings.showWeather) {
            val w = weatherState.weather
            if (w != null) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(metaItemGap),
                modifier = Modifier.testTag("clock_weather_row"),
              ) {
                WeatherGlyph(
                  condition = w.condition,
                  isDay = w.isDay,
                  tint = secondaryWhite,
                  contentDescription = stringResource(R.string.cd_weather_icon),
                  modifier = Modifier.size((18f * iconScale).dp),
                )
                Text(
                  text = w.formattedTemp(settings.useFahrenheit),
                  style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = metaFontSp,
                    fontFeatureSettings = "tnum",
                    color = secondaryWhite,
                  ),
                  maxLines = 1,
                )
                if (w.cityLabel.isNotBlank()) {
                  Text(
                    text = w.cityLabel,
                    style = TextStyle(
                      fontFamily = InterFontFamily,
                      fontWeight = FontWeight.Normal,
                      fontSize = subMetaFontSp,
                      color = subtleWhite,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            } else if (controlsVisible) {
              Text(
                text = stringResource(R.string.weather_empty_prompt),
                style = TextStyle(
                  fontFamily = InterFontFamily,
                  fontWeight = FontWeight.Normal,
                  fontSize = subMetaFontSp,
                  color = subtleWhite,
                ),
                modifier = Modifier
                  .clickable(onClick = onOpenSettings)
                  .padding(horizontal = 12.dp, vertical = 14.dp)
                  .testTag("weather_setup_prompt"),
              )
            }
          }

          // Next system alarm (zero permission AlarmManager readout)
          if (settings.showNextAlarm && nextAlarm != null) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(metaItemGap),
              modifier = Modifier.testTag("clock_alarm_row"),
            ) {
              AlarmGlyph(
                tint = subtleWhite,
                contentDescription = stringResource(R.string.cd_alarm_icon),
                modifier = Modifier.size((14f * iconScale).dp),
              )
              Text(
                text = nextAlarm,
                style = TextStyle(
                  fontFamily = InterFontFamily,
                  fontWeight = FontWeight.Normal,
                  fontSize = alarmMetaFontSp,
                  fontFeatureSettings = "tnum",
                  color = subtleWhite,
                ),
                maxLines = 1,
              )
            }
          }
        }
      }
    }

    // Genuine checkerboard AMOLED pixel alternation mask over the clock surface
    CheckerboardOverlay(
      enabled = checkerboardEnabled,
      phase = burnInState.checkerPhase,
      pixelSize = settings.checkerboardPixelSize,
      modifier = Modifier.fillMaxSize(),
    )

    // Whisper-quiet floating control pill revealed on tap, auto-hidden after 4.5s
    AnimatedVisibility(
      visible = controlsVisible,
      enter = fadeIn(animationSpec = tween(220)),
      exit = fadeOut(animationSpec = tween(260)),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(bottom = 24.dp, start = 16.dp, end = 16.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(32.dp),
        color = OledSurfaceElevated.copy(alpha = 0.94f),
        tonalElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, OledHairline),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          IconButton(
            onClick = {
              controlsVisible = false
              onOpenSettings()
            },
            modifier = Modifier.testTag("settings_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Settings,
              contentDescription = stringResource(R.string.cd_settings_button),
              tint = TextPrimary,
              modifier = Modifier.size(22.dp),
            )
          }

          if (settings.burnInMode != BurnInMode.OFF) {
            val testBurnInCd = stringResource(R.string.cd_test_burn_in)
            IconButton(
              onClick = {
                onTestBurnIn()
              },
              modifier = Modifier
                .semantics { contentDescription = testBurnInCd }
                .testTag("test_burn_in_button"),
            ) {
              DriftGlyph(
                tint = TextPrimary,
                modifier = Modifier.size(20.dp),
              )
            }
          }

          if (settings.hasLocation && settings.showWeather) {
            IconButton(
              onClick = {
                onRefreshWeather()
              },
              modifier = Modifier.testTag("refresh_weather_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = stringResource(R.string.cd_refresh_weather),
                tint = TextPrimary,
                modifier = Modifier.size(22.dp),
              )
            }
          }

          Spacer(modifier = Modifier.width(2.dp))

          Text(
            text = when (settings.burnInMode) {
              BurnInMode.HYBRID -> stringResource(R.string.burn_in_hybrid)
              BurnInMode.DRIFT -> stringResource(R.string.burn_in_drift)
              BurnInMode.CHECKERBOARD -> stringResource(R.string.burn_in_checkerboard)
              BurnInMode.OFF -> stringResource(R.string.burn_in_off)
            },
            style = TextStyle(
              fontFamily = InterFontFamily,
              fontWeight = FontWeight.Medium,
              fontSize = 12.sp,
              color = TextSecondary,
            ),
            modifier = Modifier.padding(end = 6.dp),
          )

          IconButton(
            onClick = { controlsVisible = false },
            modifier = Modifier.testTag("close_controls_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Close,
              contentDescription = stringResource(R.string.cd_close_controls),
              tint = TextSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}
