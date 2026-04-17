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
package com.example.healthconnect.codelab.presentation.screen.vitals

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
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import com.example.healthconnect.codelab.R
import com.example.healthconnect.codelab.data.dateTimeWithOffsetOrDefault
import com.example.healthconnect.codelab.presentation.screen.sleepsession.DateTimePicker
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
fun <T : Record> VitalsScreen(
    permissions: Set<String>,
    permissionsGranted: Boolean,
    vitalsList: List<T>,
    uiState: VitalsViewModel.UiState,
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
        if (uiState is VitalsViewModel.UiState.Uninitialized) {
            onPermissionsResult(startDateTime, endDateTime)
        }
        if (uiState is VitalsViewModel.UiState.Error && errorId.value != uiState.uuid) {
            onError(uiState.exception)
            errorId.value = uiState.uuid
        }
    }

    if (uiState != VitalsViewModel.UiState.Uninitialized) {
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
                    VitalsSummary(vitalsList)
                }

                item {
                    Text(
                        text = "Latest 5 Entries",
                        style = MaterialTheme.typography.h6,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                items(vitalsList.take(5)) { record ->
                    VitalsRow(record)
                    Divider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
fun <T : Record> VitalsSummary(records: List<T>) {
    val latest = records.firstOrNull()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Latest Entry Summary",
            style = MaterialTheme.typography.h6,
            fontWeight = FontWeight.Bold
        )
        if (latest != null) {
            VitalsRow(latest)
        } else {
            Text(text = "No records found in range")
        }
        Divider(modifier = Modifier.padding(top = 16.dp))
    }
}

@Composable
fun <T : Record> VitalsRow(record: T) {
    val context = LocalContext.current
    val packageManager = context.packageManager
    val formatter = DateTimeFormatter.ofPattern("MMM d, HH:mm:ss")

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        val (time, details) = when (record) {
            is RestingHeartRateRecord -> {
                val start = dateTimeWithOffsetOrDefault(record.time, record.zoneOffset)
                Pair(formatter.format(start), "Beats Per Minute: ${record.beatsPerMinute}")
            }
            is HeartRateRecord -> {
                val start = dateTimeWithOffsetOrDefault(record.startTime, record.startZoneOffset)
                val avg = if (record.samples.isNotEmpty()) record.samples.map { it.beatsPerMinute }.average().toInt() else 0
                Pair(formatter.format(start), "Series Avg: $avg bpm (${record.samples.size} samples)")
            }
            is RespiratoryRateRecord -> {
                val start = dateTimeWithOffsetOrDefault(record.time, record.zoneOffset)
                Pair(formatter.format(start), "Rate: ${record.rate} breaths/min")
            }
            is HeartRateVariabilityRmssdRecord -> {
                val start = dateTimeWithOffsetOrDefault(record.time, record.zoneOffset)
                Pair(formatter.format(start), "Heart Rate Variability (RMSSD): ${record.heartRateVariabilityMillis} ms")
            }
            else -> Pair("Unknown", "Unknown Record Type")
        }

        Text(text = time, style = MaterialTheme.typography.body1, fontWeight = FontWeight.Bold)
        Text(text = details, style = MaterialTheme.typography.body2)

        val packageName = record.metadata.dataOrigin.packageName
        val appName = try {
            packageManager.getApplicationLabel(
                packageManager.getApplicationInfo(packageName, 0)
            ).toString()
        } catch (e: Exception) {
            packageName
        }
        Text(
            text = "Source: $appName",
            style = MaterialTheme.typography.caption
        )
    }
}
