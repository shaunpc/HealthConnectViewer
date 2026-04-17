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

package com.example.healthconnect.codelab.data

import android.content.Context
import android.os.Build
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.mutableStateOf
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectClient.Companion.SDK_AVAILABLE
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.healthconnect.codelab.workers.ReadStepWorker
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

// The minimum android level that can use Health Connect
const val MIN_SUPPORTED_SDK = Build.VERSION_CODES.O_MR1

/**
 * Represents the possible status of Health Connect availability.
 */
enum class HealthConnectAvailability {
  INSTALLED,
  NOT_INSTALLED,
  NOT_SUPPORTED
}

/**
 * Demonstrates reading and writing from Health Connect.
 */
class HealthConnectManager(private val context: Context) {
  private val healthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

  var availability = mutableStateOf(HealthConnectAvailability.NOT_SUPPORTED)
    private set

  init {
    checkAvailability()
  }

  fun checkAvailability() {
    availability.value = when {
      HealthConnectClient.getSdkStatus(context) == SDK_AVAILABLE -> HealthConnectAvailability.INSTALLED
      isSupported() -> HealthConnectAvailability.NOT_INSTALLED
      else -> HealthConnectAvailability.NOT_SUPPORTED
    }
  }

  fun isFeatureAvailable(feature: Int): Boolean {
    return healthConnectClient
      .features
      .getFeatureStatus(feature) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
  }

  /**
   * Enqueues a [ReadStepWorker] to read steps in the background.
   */
  fun enqueueReadStepWorker() {
    val readStepWorker = OneTimeWorkRequestBuilder<ReadStepWorker>()
      .setInitialDelay(10, TimeUnit.SECONDS)
      .build()
    WorkManager.getInstance(context).enqueue(readStepWorker)
  }

  /**
   * Determines whether all the specified permissions are already granted.
   */
  suspend fun hasAllPermissions(permissions: Set<String>): Boolean {
    return healthConnectClient.permissionController.getGrantedPermissions().containsAll(permissions)
  }

  fun requestPermissionsActivityContract(): ActivityResultContract<Set<String>, Set<String>> {
    return PermissionController.createRequestPermissionResultContract()
  }

  /**
   * Obtains a list of [SleepSessionRecord]s in a specified time frame.
   */
  suspend fun readSleepSessions(start: Instant, end: Instant): List<SleepSessionRecord> {
    val request = ReadRecordsRequest(
      recordType = SleepSessionRecord::class,
      timeRangeFilter = TimeRangeFilter.between(start, end),
      ascendingOrder = false
    )
    val response = healthConnectClient.readRecords(request)
    return response.records
  }

  /**
   * Returns the total sleep duration using both raw and aggregate methods.
   */
  suspend fun computeTotalSleep(start: Instant, end: Instant): Map<String, Any> {
    val uniqueOrigins = mutableSetOf<DataOrigin>()
    val rawSubtotals = mutableMapOf<String, Duration>()

    val rawResults = try {
      val response = healthConnectClient.readRecords(
        ReadRecordsRequest(
          recordType = SleepSessionRecord::class,
          timeRangeFilter = TimeRangeFilter.between(start, end),
          ascendingOrder = false
        )
      )
      
      var total = Duration.ZERO
      var light = Duration.ZERO
      var rem = Duration.ZERO
      var deep = Duration.ZERO
      var awake = Duration.ZERO
      
      response.records.forEach { session ->
          val origin = session.metadata.dataOrigin
          uniqueOrigins.add(origin)
          val sessionDuration = Duration.between(session.startTime, session.endTime)
          total = total.plus(sessionDuration)
          rawSubtotals[origin.packageName] = (rawSubtotals[origin.packageName] ?: Duration.ZERO).plus(sessionDuration)

          session.stages.forEach { stage ->
              val duration = Duration.between(stage.startTime, stage.endTime)
              when (stage.stage) {
                  SleepSessionRecord.STAGE_TYPE_LIGHT -> light = light.plus(duration)
                  SleepSessionRecord.STAGE_TYPE_REM -> rem = rem.plus(duration)
                  SleepSessionRecord.STAGE_TYPE_DEEP -> deep = deep.plus(duration)
                  SleepSessionRecord.STAGE_TYPE_AWAKE -> awake = awake.plus(duration)
              }
          }
      }
      
      mapOf(
        "total" to total,
        "light" to light,
        "rem" to rem,
        "deep" to deep,
        "awake" to awake,
        "gaps" to Duration.ZERO
      )
    } catch (e: Exception) {
      mapOf(
        "total" to Duration.ZERO,
        "light" to Duration.ZERO,
        "rem" to Duration.ZERO,
        "deep" to Duration.ZERO,
        "awake" to Duration.ZERO,
        "gaps" to Duration.ZERO
      )
    }

    val aggregateSubtotals = mutableMapOf<String, Duration>()
    uniqueOrigins.forEach { origin ->
        try {
            val response = healthConnectClient.aggregate(
                AggregateRequest(
                    metrics = setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    dataOriginFilter = setOf(origin)
                )
            )
            aggregateSubtotals[origin.packageName] = response[SleepSessionRecord.SLEEP_DURATION_TOTAL] ?: Duration.ZERO
        } catch (e: Exception) {
            // ignore
        }
    }

    val aggregateResults = try {
      val response = healthConnectClient.aggregate(
        AggregateRequest(
          metrics = setOf(SleepSessionRecord.SLEEP_DURATION_TOTAL),
          timeRangeFilter = TimeRangeFilter.between(start, end)
        )
      )
      mapOf(
        "total" to (response[SleepSessionRecord.SLEEP_DURATION_TOTAL] ?: Duration.ZERO),
        "light" to Duration.ZERO,
        "rem" to Duration.ZERO,
        "deep" to Duration.ZERO,
        "awake" to Duration.ZERO,
        "gaps" to Duration.ZERO
      )
    } catch (e: Exception) {
      mapOf(
        "total" to Duration.ZERO,
        "light" to Duration.ZERO,
        "rem" to Duration.ZERO,
        "deep" to Duration.ZERO,
        "awake" to Duration.ZERO,
        "gaps" to Duration.ZERO
      )
    }

    return mapOf(
      "rawTotal" to rawResults,
      "rawSubtotals" to rawSubtotals,
      "aggregateTotal" to aggregateResults,
      "aggregateSubtotals" to aggregateSubtotals
    )
  }

  /**
   * Obtains a list of [StepsRecord]s in a specified time frame.
   */
  suspend fun readSteps(start: Instant, end: Instant): List<StepsRecord> {
    val request = ReadRecordsRequest(
      recordType = StepsRecord::class,
      timeRangeFilter = TimeRangeFilter.between(start, end),
      ascendingOrder = false
    )
    val response = healthConnectClient.readRecords(request)
    return response.records
  }

  /**
   * Returns the total steps using both raw and aggregate methods, with subtotals by data origin.
   */
  suspend fun computeTotalSteps(start: Instant, end: Instant): Map<String, Any> {
    val aggregateSubtotals = mutableMapOf<String, Long>()
    val uniqueOrigins = mutableSetOf<DataOrigin>()

    val rawSubtotals = mutableMapOf<String, Long>()
    var rawTotal = 0L
    try {
      val response = healthConnectClient.readRecords(
        ReadRecordsRequest(
          recordType = StepsRecord::class,
          timeRangeFilter = TimeRangeFilter.between(start, end),
          ascendingOrder = false
        )
      )
      response.records.forEach { record ->
          val origin = record.metadata.dataOrigin
          uniqueOrigins.add(origin)
          val count = record.count
          rawTotal += count
          rawSubtotals[origin.packageName] = rawSubtotals.getOrDefault(origin.packageName, 0L) + count
      }
    } catch (e: Exception) {
      // ignore
    }

    uniqueOrigins.forEach { origin ->
        try {
            val response = healthConnectClient.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    dataOriginFilter = setOf(origin)
                )
            )
            aggregateSubtotals[origin.packageName] = response[StepsRecord.COUNT_TOTAL] ?: 0L
        } catch (e: Exception) {
            // ignore
        }
    }

    var aggregateTotal = 0L
    try {
      val response = healthConnectClient.aggregate(
        AggregateRequest(
          metrics = setOf(StepsRecord.COUNT_TOTAL),
          timeRangeFilter = TimeRangeFilter.between(start, end)
        )
      )
      aggregateTotal = response[StepsRecord.COUNT_TOTAL] ?: 0L
    } catch (e: Exception) {
      // ignore
    }

    return mapOf(
      "rawTotal" to rawTotal,
      "rawSubtotals" to rawSubtotals,
      "aggregateTotal" to aggregateTotal,
      "aggregateSubtotals" to aggregateSubtotals
    )
  }

  /**
   * Obtains a list of [DistanceRecord]s in a specified time frame.
   */
  suspend fun readDistance(start: Instant, end: Instant): List<DistanceRecord> {
    val request = ReadRecordsRequest(
      recordType = DistanceRecord::class,
      timeRangeFilter = TimeRangeFilter.between(start, end),
      ascendingOrder = false
    )
    val response = healthConnectClient.readRecords(request)
    return response.records
  }

  /**
   * Returns the total distance using both raw and aggregate methods, with subtotals by data origin.
   */
  suspend fun computeTotalDistance(start: Instant, end: Instant): Map<String, Any> {
    val aggregateSubtotals = mutableMapOf<String, Length>()
    val uniqueOrigins = mutableSetOf<DataOrigin>()

    val rawSubtotals = mutableMapOf<String, Length>()
    var rawTotal = Length.meters(0.0)
    try {
      val response = healthConnectClient.readRecords(
        ReadRecordsRequest(
          recordType = DistanceRecord::class,
          timeRangeFilter = TimeRangeFilter.between(start, end),
          ascendingOrder = false
        )
      )
      response.records.forEach { record ->
          val origin = record.metadata.dataOrigin
          uniqueOrigins.add(origin)
          val distance = record.distance
          rawTotal = Length.meters(rawTotal.inMeters + distance.inMeters)
          rawSubtotals[origin.packageName] = Length.meters(
              (rawSubtotals[origin.packageName]?.inMeters ?: 0.0) + distance.inMeters
          )
      }
    } catch (e: Exception) {
      // ignore
    }

    uniqueOrigins.forEach { origin ->
        try {
            val response = healthConnectClient.aggregate(
                AggregateRequest(
                    metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    dataOriginFilter = setOf(origin)
                )
            )
            aggregateSubtotals[origin.packageName] = response[DistanceRecord.DISTANCE_TOTAL] ?: Length.meters(0.0)
        } catch (e: Exception) {
            // ignore
        }
    }

    var aggregateTotal = Length.meters(0.0)
    try {
      val response = healthConnectClient.aggregate(
        AggregateRequest(
          metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
          timeRangeFilter = TimeRangeFilter.between(start, end)
        )
      )
      aggregateTotal = response[DistanceRecord.DISTANCE_TOTAL] ?: Length.meters(0.0)
    } catch (e: Exception) {
      // ignore
    }

    return mapOf(
      "rawTotal" to rawTotal,
      "rawSubtotals" to rawSubtotals,
      "aggregateTotal" to aggregateTotal,
      "aggregateSubtotals" to aggregateSubtotals
    )
  }

  /**
   * Obtains a list of [ActiveCaloriesBurnedRecord]s in a specified time frame.
   */
  suspend fun readActiveCalories(start: Instant, end: Instant): List<ActiveCaloriesBurnedRecord> {
    val request = ReadRecordsRequest(
      recordType = ActiveCaloriesBurnedRecord::class,
      timeRangeFilter = TimeRangeFilter.between(start, end),
      ascendingOrder = false
    )
    val response = healthConnectClient.readRecords(request)
    return response.records
  }

  /**
   * Returns the total active calories using both raw and aggregate methods, with subtotals by data origin.
   */
  suspend fun computeTotalActiveCalories(start: Instant, end: Instant): Map<String, Any> {
    val aggregateSubtotals = mutableMapOf<String, Energy>()
    val uniqueOrigins = mutableSetOf<DataOrigin>()

    val rawSubtotals = mutableMapOf<String, Energy>()
    var rawTotal = Energy.calories(0.0)
    try {
      val response = healthConnectClient.readRecords(
        ReadRecordsRequest(
          recordType = ActiveCaloriesBurnedRecord::class,
          timeRangeFilter = TimeRangeFilter.between(start, end),
          ascendingOrder = false
        )
      )
      response.records.forEach { record ->
          val origin = record.metadata.dataOrigin
          uniqueOrigins.add(origin)
          val calories = record.energy
          rawTotal = Energy.calories(rawTotal.inCalories + calories.inCalories)
          rawSubtotals[origin.packageName] = Energy.calories(
              (rawSubtotals[origin.packageName]?.inCalories ?: 0.0) + calories.inCalories
          )
      }
    } catch (e: Exception) {
      // ignore
    }

    uniqueOrigins.forEach { origin ->
        try {
            val response = healthConnectClient.aggregate(
                AggregateRequest(
                    metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    dataOriginFilter = setOf(origin)
                )
            )
            aggregateSubtotals[origin.packageName] = response[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL] ?: Energy.calories(0.0)
        } catch (e: Exception) {
            // ignore
        }
    }

    var aggregateTotal = Energy.calories(0.0)
    try {
      val response = healthConnectClient.aggregate(
        AggregateRequest(
          metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
          timeRangeFilter = TimeRangeFilter.between(start, end)
        )
      )
      aggregateTotal = response[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL] ?: Energy.calories(0.0)
    } catch (e: Exception) {
      // ignore
    }

    return mapOf(
      "rawTotal" to rawTotal,
      "rawSubtotals" to rawSubtotals,
      "aggregateTotal" to aggregateTotal,
      "aggregateSubtotals" to aggregateSubtotals
    )
  }

  /**
   * Obtains a list of [RestingHeartRateRecord]s in a specified time frame.
   */
  suspend fun readRestingHeartRate(start: Instant, end: Instant): List<RestingHeartRateRecord> {
    val request = ReadRecordsRequest(
      recordType = RestingHeartRateRecord::class,
      timeRangeFilter = TimeRangeFilter.between(start, end),
      ascendingOrder = false
    )
    val response = healthConnectClient.readRecords(request)
    return response.records
  }

  /**
   * Obtains a list of [HeartRateRecord]s in a specified time frame.
   */
  suspend fun readHeartRate(start: Instant, end: Instant): List<HeartRateRecord> {
    val request = ReadRecordsRequest(
      recordType = HeartRateRecord::class,
      timeRangeFilter = TimeRangeFilter.between(start, end),
      ascendingOrder = false
    )
    val response = healthConnectClient.readRecords(request)
    return response.records
  }

  /**
   * Obtains a list of [RespiratoryRateRecord]s in a specified time frame.
   */
  suspend fun readRespiratoryRate(start: Instant, end: Instant): List<RespiratoryRateRecord> {
    val request = ReadRecordsRequest(
      recordType = RespiratoryRateRecord::class,
      timeRangeFilter = TimeRangeFilter.between(start, end),
      ascendingOrder = false
    )
    val response = healthConnectClient.readRecords(request)
    return response.records
  }

  /**
   * Obtains a list of [HeartRateVariabilityRmssdRecord]s in a specified time frame.
   */
  suspend fun readHeartRateVariability(start: Instant, end: Instant): List<HeartRateVariabilityRmssdRecord> {
    val request = ReadRecordsRequest(
      recordType = HeartRateVariabilityRmssdRecord::class,
      timeRangeFilter = TimeRangeFilter.between(start, end),
      ascendingOrder = false
    )
    val response = healthConnectClient.readRecords(request)
    return response.records
  }

  private fun isSupported() = Build.VERSION.SDK_INT >= MIN_SUPPORTED_SDK
}
