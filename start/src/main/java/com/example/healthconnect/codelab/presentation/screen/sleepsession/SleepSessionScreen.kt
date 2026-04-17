/*
 * Copyright 2022 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.example.healthconnect.codelab.presentation.screen.sleepsession

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Button
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.metadata.Metadata
import com.example.healthconnect.codelab.R
import com.example.healthconnect.codelab.data.dateTimeWithOffsetOrDefault
import com.example.healthconnect.codelab.presentation.theme.HealthConnectTheme
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
fun SleepSessionScreen(
    permissions: Set<String>,
    permissionsGranted: Boolean,
    sessionsList: List<SleepSessionRecord>,
    sleepDetails: Map<String, Any>,
    uiState: SleepSessionViewModel.UiState,
    onError: (Throwable?) -> Unit = {},
    onPermissionsResult: (ZonedDateTime, ZonedDateTime) -> Unit = { _, _ -> },
    onPermissionsLaunch: (Set<String>) -> Unit = {},
) {
  val errorId = rememberSaveable { mutableStateOf(UUID.randomUUID()) }
  val context = LocalContext.current
  val packageManager = context.packageManager

  var startDateTime by remember { mutableStateOf(ZonedDateTime.now().minusDays(7)) }
  var endDateTime by remember { mutableStateOf(ZonedDateTime.now()) }

  LaunchedEffect(uiState, startDateTime, endDateTime) {
    if (uiState is SleepSessionViewModel.UiState.Uninitialized) {
      onPermissionsResult(startDateTime, endDateTime)
    }
    if (uiState is SleepSessionViewModel.UiState.Error && errorId.value != uiState.uuid) {
      onError(uiState.exception)
      errorId.value = uiState.uuid
    }
  }

  if (uiState != SleepSessionViewModel.UiState.Uninitialized) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.Top,
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      if (!permissionsGranted) {
        item {
          Button(onClick = { onPermissionsLaunch(permissions) }) {
            Text(text = stringResource(R.string.permissions_button_label))
          }
        }
      } else {
        item {
          Column(modifier = Modifier.padding(16.dp)) {
            DateTimePicker(
              label = "Start Time",
              dateTime = startDateTime,
              onDateTimeChanged = {
                startDateTime = it
                onPermissionsResult(startDateTime, endDateTime)
              }
            )
            DateTimePicker(
              label = "End Time",
              dateTime = endDateTime,
              onDateTimeChanged = {
                endDateTime = it
                onPermissionsResult(startDateTime, endDateTime)
              }
            )
          }
        }

        item {
          SleepSessionSummary(sessionsList)
        }

        item {
          SleepTotalsTable(sleepDetails)
        }

        items(sessionsList) { session ->
          Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                val formatter = DateTimeFormatter.ofPattern("MMM d, HH:mm:ss")
                val start = dateTimeWithOffsetOrDefault(session.startTime, session.startZoneOffset)
                val end = dateTimeWithOffsetOrDefault(session.endTime, session.endZoneOffset)
                Text(
                  text = "${formatter.format(start)} - ${formatter.format(end)}",
                  style = MaterialTheme.typography.body1,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = "Total Duration: ${formatDuration(Duration.between(session.startTime, session.endTime))}",
                  style = MaterialTheme.typography.caption
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                val packageName = session.metadata.dataOrigin.packageName
                val appName = try {
                  packageManager.getApplicationLabel(
                    packageManager.getApplicationInfo(packageName, 0)
                  ).toString()
                } catch (e: Exception) {
                  packageName
                }
                Text(
                  text = "> $appName",
                  style = MaterialTheme.typography.caption
                )
                val recordingMethod = when (session.metadata.recordingMethod) {
                  Metadata.RECORDING_METHOD_MANUAL_ENTRY -> "Manual"
                  Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED -> "Automatic"
                  Metadata.RECORDING_METHOD_ACTIVELY_RECORDED -> "Active"
                  else -> "Unknown"
                }
                Text(
                  text = "Method: $recordingMethod",
                  style = MaterialTheme.typography.caption
                )
              }
            }
            
            if (session.stages.isNotEmpty()) {
              Text(
                text = "Stages:",
                style = MaterialTheme.typography.overline,
                modifier = Modifier.padding(top = 4.dp)
              )
              session.stages.forEach { stage ->
                val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
                val stageStart = dateTimeWithOffsetOrDefault(stage.startTime, session.startZoneOffset)
                val stageEnd = dateTimeWithOffsetOrDefault(stage.endTime, session.endZoneOffset)
                val stageDuration = Duration.between(stage.startTime, stage.endTime)
                
                Row(
                  modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp),
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Text(
                    text = "${timeFormatter.format(stageStart)} - ${timeFormatter.format(stageEnd)}",
                    style = MaterialTheme.typography.caption,
                    modifier = Modifier.weight(1.5f)
                  )
                  Text(
                    text = getSleepStageName(stage.stage),
                    style = MaterialTheme.typography.caption,
                    modifier = Modifier.weight(1.5f)
                  )
                  Text(
                    text = formatDuration(stageDuration),
                    style = MaterialTheme.typography.caption,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                  )
                }
              }
            }
            Divider(modifier = Modifier.padding(vertical = 8.dp))
          }
        }
      }
    }
  }
}

@Composable
fun SleepSessionSummary(sessions: List<SleepSessionRecord>) {
    if (sessions.isEmpty()) return

    val durations = sessions.map { Duration.between(it.startTime, it.endTime) }
    val minDuration = durations.minOrNull() ?: Duration.ZERO
    val maxDuration = durations.maxOrNull() ?: Duration.ZERO
    val avgDuration = if (durations.isNotEmpty()) {
        Duration.ofMillis(durations.map { it.toMillis() }.average().toLong())
    } else {
        Duration.ZERO
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Sleep Record Summary",
            style = MaterialTheme.typography.h6,
            fontWeight = FontWeight.Bold
        )
        Text(text = "Number of Raw Records: ${sessions.size}", style = MaterialTheme.typography.body2)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SummaryItem("Min Duration", minDuration)
            SummaryItem("Max Duration", maxDuration)
            SummaryItem("Avg Duration", avgDuration)
        }
        Divider(modifier = Modifier.padding(top = 16.dp))
    }
}

@Composable
fun SummaryItem(label: String, duration: Duration) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.caption, fontWeight = FontWeight.Bold)
        Text(text = formatDuration(duration), style = MaterialTheme.typography.caption)
    }
}

@Composable
fun SleepTotalsTable(sleepDetails: Map<String, Any>) {
  val rawTotal = sleepDetails["rawTotal"] as? Map<String, Duration> ?: emptyMap()
  val rawSubtotals = sleepDetails["rawSubtotals"] as? Map<String, Duration> ?: emptyMap()
  val aggregateTotal = sleepDetails["aggregateTotal"] as? Map<String, Duration> ?: emptyMap()
  val aggregateSubtotals = sleepDetails["aggregateSubtotals"] as? Map<String, Duration> ?: emptyMap()

  Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
      Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "Raw Records", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        SleepDurationRow("Light", rawTotal["light"])
        SleepDurationRow("REM", rawTotal["rem"])
        SleepDurationRow("Deep", rawTotal["deep"])
        SleepDurationRow("Awake", rawTotal["awake"])
        SleepDurationRow("Gaps", rawTotal["gaps"])
        Divider(modifier = Modifier.padding(vertical = 4.dp))
        rawSubtotals.forEach { (origin, duration) ->
            Text(text = "$origin: ${formatDuration(duration)}", fontSize = 8.sp)
        }
        Divider(modifier = Modifier.padding(vertical = 4.dp))
        SleepDurationRow("Total", rawTotal["total"], isTotal = true)
      }
      Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "Aggregate Metrics", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        SleepDurationRow("Light", aggregateTotal["light"])
        SleepDurationRow("REM", aggregateTotal["rem"])
        SleepDurationRow("Deep", aggregateTotal["deep"])
        SleepDurationRow("Awake", aggregateTotal["awake"])
        SleepDurationRow("Gaps", aggregateTotal["gaps"])
        Divider(modifier = Modifier.padding(vertical = 4.dp))
        aggregateSubtotals.forEach { (origin, duration) ->
            Text(text = "$origin: ${formatDuration(duration)}", fontSize = 8.sp)
        }
        Divider(modifier = Modifier.padding(vertical = 4.dp))
        SleepDurationRow("Total", aggregateTotal["total"], isTotal = true)
      }
    }
  }
}

@Composable
fun SleepDurationRow(label: String, duration: Duration?, isTotal: Boolean = false) {
  val d = duration ?: Duration.ZERO
  Text(
    text = "$label: ${formatDuration(d)}",
    fontSize = if (isTotal) 14.sp else 12.sp,
    fontWeight = if (isTotal) FontWeight.Bold else FontWeight.Normal,
    modifier = Modifier.padding(vertical = 2.dp)
  )
}

fun formatDuration(duration: Duration): String {
    val hours = duration.toHours()
    val minutes = duration.toMinutes() % 60
    val seconds = duration.seconds % 60
    return String.format("%dh %dm %ds", hours, minutes, seconds)
}

fun getSleepStageName(stageType: Int): String {
  return when (stageType) {
    SleepSessionRecord.STAGE_TYPE_AWAKE -> "Awake"
    SleepSessionRecord.STAGE_TYPE_SLEEPING -> "Sleeping"
    SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> "Out of bed"
    SleepSessionRecord.STAGE_TYPE_LIGHT -> "Light"
    SleepSessionRecord.STAGE_TYPE_DEEP -> "Deep"
    SleepSessionRecord.STAGE_TYPE_REM -> "REM"
    SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> "Awake in bed"
    else -> "Unknown"
  }
}

@Composable
fun DateTimePicker(
    label: String,
    dateTime: ZonedDateTime,
    onDateTimeChanged: (ZonedDateTime) -> Unit
) {
  val context = LocalContext.current
  val formatter = DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm:ss")

  Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
    OutlinedTextField(
      value = dateTime.format(formatter),
      onValueChange = {},
      label = { Text(label) },
      modifier = Modifier.fillMaxWidth(),
      readOnly = true,
      trailingIcon = {
        Icon(Icons.Default.DateRange, contentDescription = null)
      }
    )
    Box(
      modifier = Modifier
          .matchParentSize()
          .clickable {
            DatePickerDialog(
              context,
              { _, year, month, dayOfMonth ->
                TimePickerDialog(
                  context,
                  { _, hourOfDay, minute ->
                    val newDateTime = LocalDateTime.of(year, month + 1, dayOfMonth, hourOfDay, minute)
                        .atZone(ZoneId.systemDefault())
                    onDateTimeChanged(newDateTime)
                  },
                  dateTime.hour,
                  dateTime.minute,
                  true
                ).show()
              },
              dateTime.year,
              dateTime.monthValue - 1,
              dateTime.dayOfMonth
            ).show()
          }
    )
  }
}

@Preview
@Composable
fun SleepSessionScreenPreview() {
  HealthConnectTheme {
    SleepSessionScreen(
      permissions = setOf(),
      permissionsGranted = true,
      sessionsList = listOf(
        SleepSessionRecord(
          startTime = Instant.now().minus(Duration.ofHours(8)),
          startZoneOffset = null,
          endTime = Instant.now(),
          endZoneOffset = null,
          metadata = Metadata.manualEntry(),
          stages = listOf(
            SleepSessionRecord.Stage(
              startTime = Instant.now().minus(Duration.ofHours(8)),
              endTime = Instant.now().minus(Duration.ofHours(7)),
              stage = SleepSessionRecord.STAGE_TYPE_LIGHT
            )
          )
        )
      ),
      sleepDetails = mapOf(
        "rawTotal" to mapOf(
          "total" to Duration.ofHours(8),
          "light" to Duration.ofHours(4),
          "rem" to Duration.ofHours(2),
          "deep" to Duration.ofHours(1),
          "awake" to Duration.ofHours(1),
          "gaps" to Duration.ZERO
        ),
        "rawSubtotals" to mapOf(
          "com.example.app" to Duration.ofHours(8)
        ),
        "aggregateTotal" to mapOf(
          "total" to Duration.ofHours(8),
          "light" to Duration.ofHours(4),
          "rem" to Duration.ofHours(2),
          "deep" to Duration.ofHours(1),
          "awake" to Duration.ofHours(1),
          "gaps" to Duration.ZERO
        ),
        "aggregateSubtotals" to mapOf(
          "com.example.app" to Duration.ofHours(8)
        )
      ),
      uiState = SleepSessionViewModel.UiState.Done
    )
  }
}
