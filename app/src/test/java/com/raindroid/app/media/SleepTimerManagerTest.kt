package com.raindroid.app.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerManagerTest {

    private class FakeScheduler : SleepAlarmScheduler {
        var scheduledAt: Long? = null
        var cancelCount: Int = 0
        override fun scheduleAlarm(triggerAtEpochMs: Long) {
            scheduledAt = triggerAtEpochMs
        }
        override fun cancelAlarm() {
            scheduledAt = null
            cancelCount++
        }
    }

    @Test
    fun cyclesThroughAllPresetsAndCancelsAtEnd() {
        var nowMs = 1_000_000L
        val scheduler = FakeScheduler()
        val manager = SleepTimerManager(
            scheduler = scheduler,
            presetMinutes = listOf(10, 15, 30),
            clockMs = { nowMs },
        )

        val first = manager.cyclePreset()
        assertTrue(first.isActive)
        assertEquals(10, first.durationMinutes)
        assertEquals(10, first.remainingMinutes(nowMs))
        assertEquals(nowMs + 600_000L, scheduler.scheduledAt)

        val second = manager.cyclePreset()
        assertEquals(15, second.durationMinutes)

        val third = manager.cyclePreset()
        assertEquals(30, third.durationMinutes)

        val off = manager.cyclePreset()
        assertFalse(off.isActive)
        assertEquals(0, off.remainingMinutes(nowMs))
        assertEquals(1, scheduler.cancelCount)
    }

    @Test
    fun alarmFiredClearsActiveState() {
        val scheduler = FakeScheduler()
        val manager = SleepTimerManager(scheduler = scheduler, clockMs = { 500_000L })
        manager.schedule(20)
        assertTrue(manager.state.value.isActive)

        manager.onAlarmFired()
        assertFalse(manager.state.value.isActive)
    }
}
