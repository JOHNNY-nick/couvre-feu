package dev.couvrefeu.system

import android.app.AlarmManager
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.couvrefeu.system.alarm.AlarmScheduler
import dev.couvrefeu.system.receiver.BlockReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@Suppress("DEPRECATION") // champs de ShadowAlarmManager.ScheduledAlarm
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AlarmSchedulerTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val am = context.getSystemService(AlarmManager::class.java)
    private val scheduler = AlarmScheduler(context, DeviceState(context))

    @Test
    fun `debut programme en alarme reveil, intent explicite et immuable`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        scheduler.scheduleStart(3, 1_000_000)
        val alarm = shadowOf(am).scheduledAlarms.single()
        assertEquals(1_000_000L, alarm.triggerAtMs)
        assertTrue((alarm.alarmClockInfo != null))
        val intent = shadowOf(alarm.operation).savedIntent
        assertEquals(BlockReceiver.ACTION_START, intent.action)
        assertEquals(BlockReceiver::class.java.name, intent.component?.className)
        assertEquals(3L, intent.getLongExtra(BlockReceiver.EXTRA_ID, -1))
        assertTrue(shadowOf(alarm.operation).isImmutable)
    }

    @Test
    fun `repli inexact sans permission d'alarme exacte`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        scheduler.scheduleStart(4, 2_000_000)
        val alarm = shadowOf(am).scheduledAlarms.single()
        assertTrue(alarm.alarmClockInfo == null)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
    }

    @Test
    fun `fin sur l'horloge monotone et annulation`() {
        scheduler.scheduleEnd(5_000)
        val alarm = shadowOf(am).scheduledAlarms.single()
        assertEquals(AlarmManager.ELAPSED_REALTIME_WAKEUP, alarm.type)
        scheduler.cancelEnd()
        assertTrue(shadowOf(am).scheduledAlarms.isEmpty())
    }

    @Test
    fun `annulation d'une plage retire debut et avertissement`() {
        scheduler.scheduleStart(5, 1_000_000)
        scheduler.scheduleWarning(5, 900_000)
        assertEquals(2, shadowOf(am).scheduledAlarms.size)
        scheduler.cancel(5)
        assertTrue(shadowOf(am).scheduledAlarms.isEmpty())
    }
}
