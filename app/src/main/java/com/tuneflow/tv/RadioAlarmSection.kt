package com.tuneflow.tv

import android.Manifest
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.tuneflow.core.design.LocalCompactScreen
import com.tuneflow.core.design.TuneFlowSpacing
import com.tuneflow.core.design.tr
import com.tuneflow.core.network.radio.RadioStation

private const val DEFAULT_ALARM_HOUR = 7

/**
 * The radio alarm of a phone. With a [station], it can be set to wake up with it; without one, only
 * an alarm already set is shown.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
@Suppress("CyclomaticComplexMethod")
internal fun RadioAlarmSection(
    station: RadioStation?,
    music: Boolean = false,
) {
    if (!LocalCompactScreen.current) return
    val context = LocalContext.current
    val scheduler = remember(context) { RadioAlarmScheduler(context) }
    var alarm by remember { mutableStateOf(scheduler.load()) }
    var refused by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // A single alarm is gone once it rang.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { alarm = scheduler.load() }
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    if (station == null && alarm == null && !music) return

    fun plan(wanted: RadioAlarm) {
        val planned = scheduler.schedule(wanted)
        refused = planned == null
        if (planned == null) {
            openAlarmPermission(context)
        } else {
            alarm = planned
            // The notification is where the alarm is stopped from.
            if (needsNotificationPermission(context)) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun chooseTime(from: RadioAlarm) {
        if (!scheduler.isAllowed()) {
            refused = true
            openAlarmPermission(context)
            return
        }
        TimePickerDialog(
            context,
            { _, hour, minute -> plan(from.copy(hour = hour, minute = minute)) },
            from.hour,
            from.minute,
            DateFormat.is24HourFormat(context),
        ).show()
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs)) {
        val set = alarm
        Text(
            text =
                when {
                    set == null -> tr(if (music) "Alarm" else "Radio alarm")
                    set.isMusic -> tr("Alarm at {0} · {1}", set.time, tr("Music"))
                    else -> tr("Alarm at {0} · {1}", set.time, set.stationName)
                },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs, Alignment.CenterHorizontally),
            // Rows that wrap must not touch.
            verticalArrangement = Arrangement.spacedBy(TuneFlowSpacing.xs),
        ) {
            if (set == null && station != null) {
                RadioButtonLabel(
                    label = tr("Wake me with this radio"),
                    maxLines = 2,
                    onClick = { chooseTime(alarmFor(station, DEFAULT_ALARM_HOUR, 0, daily = false)) },
                )
            }
            if (music && (set == null || !set.isMusic)) {
                RadioButtonLabel(
                    label = tr("Wake me with my music"),
                    maxLines = 2,
                    onClick = { chooseTime(musicAlarm(set?.hour ?: DEFAULT_ALARM_HOUR, set?.minute ?: 0, set?.daily ?: false)) },
                )
            }
            if (set != null) {
                RadioButtonLabel(label = tr("Change time"), onClick = { chooseTime(set) })
                RadioButtonLabel(label = tr("Every day"), onClick = { plan(set.copy(daily = !set.daily)) }, selected = set.daily)
                if (station != null && station.stream.url != set.streamUrl) {
                    RadioButtonLabel(
                        label = tr("Wake me with this radio"),
                        maxLines = 2,
                        onClick = { plan(alarmFor(station, set.hour, set.minute, set.daily)) },
                    )
                }
                RadioButtonLabel(
                    label = tr("Turn off the alarm"),
                    onClick = {
                        scheduler.cancel()
                        alarm = null
                    },
                )
            }
        }
        if (refused) {
            Text(
                text = tr("Allow alarms and reminders for TuneFlowX, then set the alarm again."),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun musicAlarm(
    hour: Int,
    minute: Int,
    daily: Boolean,
) = RadioAlarm(hour, minute, daily, stationName = "", streamUrl = MUSIC_ALARM_URL)

private fun alarmFor(
    station: RadioStation,
    hour: Int,
    minute: Int,
    daily: Boolean,
) = RadioAlarm(hour, minute, daily, station.name, station.stream.url, station.logoUrl)

private fun needsNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

private fun openAlarmPermission(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    try {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
        )
    } catch (_: ActivityNotFoundException) {
        // The message on screen says what to allow.
        return
    }
}
