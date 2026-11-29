package com.chifahi.mespas

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.LocalDate
import java.time.ZoneId

/**
 * Lit les pas enregistrés par Health Connect (Fitbit, le téléphone…)
 * pour les comparer avec ceux comptés par Mes Pas.
 */
object HealthCompare {

    val PERMISSIONS = setOf(HealthPermission.getReadPermission(StepsRecord::class))

    fun isAvailable(context: Context): Boolean =
        HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun hasPermission(context: Context): Boolean {
        if (!isAvailable(context)) return false
        val granted = HealthConnectClient.getOrCreate(context)
            .permissionController.getGrantedPermissions()
        return granted.containsAll(PERMISSIONS)
    }

    /** Pas par jour, pour les [days] derniers jours (30 au maximum sans permission spéciale). */
    suspend fun stepsByDay(context: Context, days: Int): Map<LocalDate, Long> {
        val client = HealthConnectClient.getOrCreate(context)
        val zone = ZoneId.systemDefault()
        val result = mutableMapOf<LocalDate, Long>()
        val today = LocalDate.now()
        for (i in 0 until days) {
            val d = today.minusDays(i.toLong())
            val start = d.atStartOfDay(zone).toInstant()
            val end = d.plusDays(1).atStartOfDay(zone).toInstant()
            try {
                val r = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(start, end)
                    )
                )
                result[d] = r[StepsRecord.COUNT_TOTAL] ?: 0L
            } catch (_: Exception) {
                break
            }
        }
        return result
    }
}
