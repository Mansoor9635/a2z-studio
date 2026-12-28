package com.a2z.studio.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.a2z.studio.model.DeviceStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.delay

/**
 * Limits parallel heavy jobs based on device RAM and real thermal status.
 */
class ConcurrencyController(private val context: Context) {
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager

    private val _status = MutableStateFlow(readStatus(userCap = 0))
    val status: StateFlow<DeviceStatus> = _status.asStateFlow()

    @Volatile
    private var thermalStatus: Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        powerManager.currentThermalStatus
    } else PowerManager.THERMAL_STATUS_NONE

    private var userParallelCap: Int = 0 // 0 = Auto

    private val heavyActive = java.util.concurrent.atomic.AtomicInteger(0)
    val ioSemaphore: Semaphore = Semaphore(2)

    /** Dynamically limits heavy encodes to 1 on low-RAM/older/hot phones, 2 max otherwise. */
    suspend fun <T> withHeavyPermit(block: suspend () -> T): T {
        while (true) {
            val limit = recommendedMaxHeavy().coerceAtLeast(1)
            val current = heavyActive.get()
            if (current < limit && heavyActive.compareAndSet(current, current + 1)) {
                return try {
                    block()
                } finally {
                    heavyActive.decrementAndGet()
                }
            }
            delay(180L)
        }
    }

    fun isLowEndDevice(): Boolean = refresh().isLowRamDevice

    fun recommendedFfmpegThreads(): Int {
        val status = refresh()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        return when {
            status.isThermallyThrottled || status.isLowRamDevice || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q -> 2
            cores >= 8 -> 4
            else -> 2
        }
    }

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                powerManager.addThermalStatusListener(context.mainExecutor) { newStatus ->
                    thermalStatus = newStatus
                    _status.value = readStatus(userParallelCap)
                }
            }
        }
    }

    fun setUserParallelCap(cap: Int) {
        userParallelCap = cap.coerceIn(0, 2)
        _status.value = readStatus(userParallelCap)
    }

    fun refresh(): DeviceStatus = readStatus(userParallelCap).also { _status.value = it }

    fun recommendedMaxHeavy(): Int = refresh().maxHeavyConcurrency

    private fun readStatus(userCap: Int): DeviceStatus {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val lowRam = activityManager.isLowRamDevice || totalMb <= 4200L || availMb < 900L ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.P

        val (thermalLabel, throttled) = when (thermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> "Cool" to false
            PowerManager.THERMAL_STATUS_LIGHT -> "Normal" to false
            PowerManager.THERMAL_STATUS_MODERATE -> "Warm" to false
            PowerManager.THERMAL_STATUS_SEVERE -> "Hot · throttled to 1 job" to true
            PowerManager.THERMAL_STATUS_CRITICAL -> "Critical · throttled to 1 job" to true
            PowerManager.THERMAL_STATUS_EMERGENCY,
            PowerManager.THERMAL_STATUS_SHUTDOWN -> "Overheating · throttled" to true
            else -> "Normal" to false
        }

        val autoMax = if (lowRam || throttled) 1 else 2
        val effective = if (userCap == 0) autoMax else minOf(userCap, if (throttled) 1 else userCap)

        return DeviceStatus(
            availableRamMb = availMb,
            totalRamMb = totalMb,
            isLowRamDevice = lowRam,
            thermalStatusLabel = thermalLabel,
            isThermallyThrottled = throttled,
            maxHeavyConcurrency = effective,
            freeStorageBytes = SizeEstimator.freeStorageBytes(context)
        )
    }
}
