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
package com.example.healthconnect.codelab.presentation.screen.stepssession

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Button
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Metadata
import com.example.healthconnect.codelab.R
import com.example.healthconnect.codelab.data.dateTimeWithOffsetOrDefault
import com.example.healthconnect.codelab.presentation.screen.sleepsession.DateTimePicker
import java.text.NumberFormat
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

@Composable
fun StepsScreen(
    permissions: Set<String>,
    permissionsGranted: Boolean,
    sessionsList: List<StepsRecord>,
    stepsDetails: Map<String, Any>,
    uiState: StepsViewModel.UiState,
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
    if (uiState is StepsViewModel.UiState.Uninitialized) {
      onPermissionsResult(startDateTime, endDateTime)
    }
    if (uiState is StepsViewModel.UiState.Error && errorId.value != uiState.uuid) {
      onError(uiState.exception)
      errorId.value = uiState.uuid
    }
  }

  if (uiState != StepsViewModel.UiState.Uninitialized) {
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
          StepsSummary(sessionsList)
        }

        item {
          StepsTotalsTable(stepsDetails)
        }

        items(sessionsList) { record ->
          Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                val formatter = DateTimeFormatter.ofPattern("MMM d, HH:mm:ss")
                val start = dateTimeWithOffsetOrDefault(record.startTime, record.startZoneOffset)
                val end = dateTimeWithOffsetOrDefault(record.endTime, record.endZoneOffset)
                val numberFormat = NumberFormat.getNumberInstance(Locale.getDefault())
                Text(
                  text = "${formatter.format(start)} - ${formatter.format(end)}",
                  style = MaterialTheme.typography.body1,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = "Count: ${numberFormat.format(record.count)}",
                  style = MaterialTheme.typography.body2
                )
                Text(
                  text = "Duration: ${formatDuration(Duration.between(record.startTime, record.endTime))}",
                  style = MaterialTheme.typography.caption
                )
              }
              Column(horizontalAlignment = Alignment.End) {
                val packageName = record.metadata.dataOrigin.packageName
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
                val recordingMethod = when (record.metadata.recordingMethod) {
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
            Divider(modifier = Modifier.padding(vertical = 8.dp))
          }
        }
      }
    }
  }
}

@Composable
fun StepsSummary(records: List<StepsRecord>) {
    if (records.isEmpty()) return

    val durations = records.map { Duration.between(it.startTime, it.endTime) }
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
            text = "Steps Record Summary",
            style = MaterialTheme.typography.h6,
            fontWeight = FontWeight.Bold
        )
        Text(text = "Number of Raw Records: ${records.size}", style = MaterialTheme.typography.body2)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SummaryStepDurationItem("Min Duration", minDuration)
            SummaryStepDurationItem("Max Duration", maxDuration)
            SummaryStepDurationItem("Avg Duration", avgDuration)
        }
        Divider(modifier = Modifier.padding(top = 16.dp))
    }
}

@Composable
fun SummaryStepDurationItem(label: String, duration: Duration) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.caption, fontWeight = FontWeight.Bold)
        Text(text = formatDuration(duration), style = MaterialTheme.typography.caption)
    }
}

@Composable
fun StepsTotalsTable(stepsDetails: Map<String, Any>) {
  val rawTotal = stepsDetails["rawTotal"] as? Long ?: 0L
  val aggregateTotal = stepsDetails["aggregateTotal"] as? Long ?: 0L
  val rawSubtotals = stepsDetails["rawSubtotals"] as? Map<String, Long> ?: emptyMap()
  val aggregateSubtotals = stepsDetails["aggregateSubtotals"] as? Map<String, Long> ?: emptyMap()
  val numberFormat = NumberFormat.getNumberInstance(Locale.getDefault())

  Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
      Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "Raw Records", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        rawSubtotals.forEach { (origin, count) ->
            Text(text = "$origin: ${numberFormat.format(count)}", fontSize = 8.sp)
        }
        Divider(modifier = Modifier.padding(vertical = 4.dp))
        Text(text = "Total: ${numberFormat.format(rawTotal)}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
      }
      Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "Aggregate Metrics", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        aggregateSubtotals.forEach { (origin, count) ->
            Text(text = "$origin: ${numberFormat.format(count)}", fontSize = 8.sp)
        }
        Divider(modifier = Modifier.padding(vertical = 4.dp))
        Text(text = "Total: ${numberFormat.format(aggregateTotal)}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
      }
    }
    Divider(modifier = Modifier.padding(vertical = 8.dp))
  }
}

fun formatDuration(duration: Duration): String {
    val hours = duration.toHours()
    val minutes = duration.toMinutes() % 60
    val seconds = duration.seconds % 60
    return String.format("%dh %dm %ds", hours, minutes, seconds)
}
