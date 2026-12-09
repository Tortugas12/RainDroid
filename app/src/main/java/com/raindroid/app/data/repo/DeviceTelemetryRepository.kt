package com.raindroid.app.data.repo

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs

data class DeviceTelemetrySnapshot(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val ramUsedPercent: Int,
    val ramUsedGb: Float,
    val ramTotalGb: Float,
    val storageUsedPercent: Int,
    val storageFreeGb: Float,
    val storageTotalGb: Float,
    val networkLabel: String,
)

/**
 * Live device telemetry provider (Battery, RAM, Storage, Network) with graceful degradation.
 */
class DeviceTelemetryRepository(
    private val context: Context,
) {
    fun readSnapshot(): DeviceTelemetrySnapshot {
        val (batteryPct, charging) = readBattery()
        val (ramPct, ramUsedGb, ramTotalGb) = readRam()
        val (storagePct, storageFreeGb, storageTotalGb) = readStorage()
        val networkLabel = readNetworkLabel()

        return DeviceTelemetrySnapshot(
            batteryPercent = batteryPct,
            isCharging = charging,
            ramUsedPercent = ramPct,
            ramUsedGb = ramUsedGb,
            ramTotalGb = ramTotalGb,
            storageUsedPercent = storagePct,
            storageFreeGb = storageFreeGb,
            storageTotalGb = storageTotalGb,
            networkLabel = networkLabel,
        )
    }

    private fun readBattery(): Pair<Int, Boolean> {
        return runCatching {
            val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
            val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL ||
                plugged != 0
            pct to charging
        }.getOrDefault(0 to false)
    }

    private fun readRam(): Triple<Int, Float, Float> {
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            val total = memInfo.totalMem.coerceAtLeast(1L)
            val used = (total - memInfo.availMem).coerceAtLeast(0L)
            val pct = ((used * 100L) / total).toInt().coerceIn(0, 100)
            val gb = 1024f * 1024f * 1024f
            Triple(pct, used / gb, total / gb)
        }.getOrDefault(Triple(0, 0f, 0f))
    }

    private fun readStorage(): Triple<Int, Float, Float> {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes.coerceAtLeast(1L)
            val free = stat.availableBytes.coerceAtLeast(0L)
            val used = (total - free).coerceAtLeast(0L)
            val pct = ((used * 100L) / total).toInt().coerceIn(0, 100)
            val gb = 1024f * 1024f * 1024f
            Triple(pct, free / gb, total / gb)
        }.getOrDefault(Triple(0, 0f, 0f))
    }

    private fun readNetworkLabel(): String {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return "Offline"
            val caps = cm.getNetworkCapabilities(network) ?: return "Offline"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "Online"
            }
        }.getOrDefault("Offline")
    }
}
