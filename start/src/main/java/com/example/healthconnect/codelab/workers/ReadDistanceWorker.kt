package com.example.healthconnect.codelab.workers

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.coroutineScope
import java.time.LocalDateTime

/**
 *  Read total distance in last 24 hours
 */
class ReadDistanceWorker(context: Context, workerParams: WorkerParameters): CoroutineWorker(context, workerParams) {
    override suspend fun doWork(): Result = coroutineScope {
        val context = applicationContext
        val healthConnectClient = HealthConnectClient.getOrCreate(context)

        val endTime = LocalDateTime.now()
        val startTime = endTime.minusHours(24)

        val request = AggregateRequest(
            metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
            timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
        )
        val response = healthConnectClient.aggregate(request)
        val distance = response[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: 0.0

        Log.i("BackgroundReadWorker", "There is $distance meters of distance in Health Connect in the last 24 hours. ")


        return@coroutineScope Result.success()
    }
}
