package com.raindroid.app.media

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.raindroid.app.RainDroidApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SleepTimerState(
    val isActive: Boolean = false,
    val endEpochMs: Long = 0L,
    val durationMinutes: Int = 0,
) {
    fun remainingMinutes(nowEpochMs: Long): Int {
        if (!isActive || endEpochMs <= nowEpochMs) return 0
        val remainingMs = endEpochMs - nowEpochMs
        return ((remainingMs + 59_999L) / 60_000L).toInt()
    }
}

interface SleepAlarmScheduler {
    fun scheduleAlarm(triggerAtEpochMs: Long)
    fun cancelAlarm()
}

class AndroidSleepAlarmScheduler(
    private val context: Context,
) : SleepAlarmScheduler {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun pendingIntent(): PendingIntent {
        val intent = Intent(context, SleepTimerAlarmReceiver::class.java).setAction(ACTION_SLEEP_TIMER_FIRE)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    override fun scheduleAlarm(triggerAtEpochMs: Long) {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtEpochMs, pendingIntent())
    }

    override fun cancelAlarm() {
        alarmManager.cancel(pendingIntent())
    }

    companion object {
        const val ACTION_SLEEP_TIMER_FIRE = "com.raindroid.app.action.SLEEP_TIMER_FIRE"
        private const val REQUEST_CODE = 7301
    }
}

/**
 * Wake-lock-free AlarmManager sleep timer supporting cycle presets (Off -> 10 -> 15 -> 30 -> 45 -> 60 -> Off).
 */
class SleepTimerManager(
    private val scheduler: SleepAlarmScheduler,
    private val presetMinutes: List<Int> = listOf(10, 15, 30, 45, 60),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    fun schedule(minutes: Int): SleepTimerState {
        if (minutes <= 0) {
            return cancel()
        }
        val endMs = clockMs() + minutes * 60_000L
        scheduler.scheduleAlarm(endMs)
        val next = SleepTimerState(isActive = true, endEpochMs = endMs, durationMinutes = minutes)
        _state.value = next
        return next
    }

    fun cancel(): SleepTimerState {
        scheduler.cancelAlarm()
        val off = SleepTimerState(isActive = false, endEpochMs = 0L, durationMinutes = 0)
        _state.value = off
        return off
    }

    fun cyclePreset(): SleepTimerState {
        val current = _state.value
        if (!current.isActive || current.endEpochMs <= clockMs()) {
            return schedule(presetMinutes.firstOrNull() ?: 15)
        }
        val currentIdx = presetMinutes.indexOf(current.durationMinutes)
        return if (currentIdx < 0 || currentIdx >= presetMinutes.lastIndex) {
            cancel()
        } else {
            schedule(presetMinutes[currentIdx + 1])
        }
    }

    fun onAlarmFired() {
        _state.value = SleepTimerState(isActive = false, endEpochMs = 0L, durationMinutes = 0)
    }
}

class SleepTimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? RainDroidApplication ?: return
        val container = app.container
        container.sleepTimerManager.onAlarmFired()
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                container.mediaPlaybackController.sendCommand(MediaTransportCommand.PAUSE)
                container.widgetSyncCoordinator.requestRefresh("sleep_timer_fired")
            } finally {
                pendingResult.finish()
            }
        }
    }
}
