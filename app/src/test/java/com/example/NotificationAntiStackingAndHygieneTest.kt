package com.example

import com.example.reminder.ReminderCategory
import com.example.reminder.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class NotificationAntiStackingAndHygieneTest {

    @Test
    fun quietHoursWrapAroundMidnightWorksCorrectly() {
        assertTrue(ReminderScheduler.isWithinQuietHours(22, 22, 7))
        assertTrue(ReminderScheduler.isWithinQuietHours(23, 22, 7))
        assertTrue(ReminderScheduler.isWithinQuietHours(0, 22, 7))
        assertTrue(ReminderScheduler.isWithinQuietHours(3, 22, 7))
        assertTrue(ReminderScheduler.isWithinQuietHours(6, 22, 7))

        assertFalse(ReminderScheduler.isWithinQuietHours(7, 22, 7))
        assertFalse(ReminderScheduler.isWithinQuietHours(12, 22, 7))
        assertFalse(ReminderScheduler.isWithinQuietHours(21, 22, 7))
    }

    @Test
    fun quietHoursSameDayWindowWorksCorrectly() {
        assertTrue(ReminderScheduler.isWithinQuietHours(14, 14, 17))
        assertTrue(ReminderScheduler.isWithinQuietHours(16, 14, 17))
        assertFalse(ReminderScheduler.isWithinQuietHours(13, 14, 17))
        assertFalse(ReminderScheduler.isWithinQuietHours(17, 14, 17))
        assertFalse(ReminderScheduler.isWithinQuietHours(10, 10, 10))
    }

    @Test
    fun computeNextNonQuietTimeReschedulesNightToMorning() {
        val lateNight = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 23, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val scheduled = ReminderScheduler.computeNextNonQuietTimeMillis(lateNight, 22, 7)
        val resultCal = Calendar.getInstance().apply { timeInMillis = scheduled }

        assertEquals(11, resultCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, resultCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(5, resultCal.get(Calendar.MINUTE))
        assertTrue(scheduled > lateNight)
    }

    @Test
    fun waterRemindersAlwaysCollapseToSingleDisplayId() {
        val ids = (50000..50007).map { rawId ->
            ReminderScheduler.resolveNotificationDisplayId(rawId, ReminderCategory.WATER)
        }
        assertTrue(ids.all { it == ReminderScheduler.WATER_NOTIFICATION_ID })
    }

    @Test
    fun weeklyDigestIdDoesNotCollideWithBabyVaccines() {
        assertFalse(ReminderScheduler.WEEKLY_DIGEST_NOTIFICATION_ID in 60000..69999)
        assertNotEquals(ReminderScheduler.WATER_NOTIFICATION_ID, ReminderScheduler.WEEKLY_DIGEST_NOTIFICATION_ID)
        assertNotEquals(ReminderScheduler.SUMMARY_NOTIFICATION_ID, ReminderScheduler.WEEKLY_DIGEST_NOTIFICATION_ID)
    }

    @Test
    fun categoriesInferCorrectChannelsAndDeepLinks() {
        val waterCat = ReminderScheduler.inferCategory(50003, 0)
        assertEquals(ReminderCategory.WATER, waterCat)
        assertFalse(waterCat.isCritical)
        assertEquals(2, waterCat.defaultTab)

        val medCat = ReminderScheduler.inferCategory(300, 3)
        assertEquals(ReminderCategory.MEDICATION, medCat)
        assertTrue(medCat.isCritical)
        assertEquals(3, medCat.defaultTab)

        val stockCat = ReminderScheduler.inferCategory(20005, 5)
        assertEquals(ReminderCategory.STOCK_EXPIRY, stockCat)
        assertFalse(stockCat.isCritical)
        assertEquals(4, stockCat.defaultTab)
        assertEquals("home_pharmacy", stockCat.defaultSubScreen)

        val apptCat = ReminderScheduler.inferCategory(10021, 0)
        assertEquals(ReminderCategory.APPOINTMENT, apptCat)
        assertTrue(apptCat.isCritical)
        assertEquals(4, apptCat.defaultTab)
        assertEquals("appointments", apptCat.defaultSubScreen)

        val vaxCat = ReminderScheduler.inferCategory(60102, 0)
        assertEquals(ReminderCategory.VACCINE, vaxCat)
        assertTrue(vaxCat.isCritical)
        assertEquals(5, vaxCat.defaultTab)

        val digestCat = ReminderScheduler.inferCategory(ReminderScheduler.WEEKLY_DIGEST_NOTIFICATION_ID, 0)
        assertEquals(ReminderCategory.WEEKLY_DIGEST, digestCat)
        assertFalse(digestCat.isCritical)
        assertEquals(0, digestCat.defaultTab)
    }

    @Test
    fun stealthModeMasksPrivateMedicalDetails() {
        val (publicTitle, publicBody) = ReminderScheduler.maskForStealthMode(
            isStealth = true,
            title = "موعد دواء الفوليك أسيد",
            body = "الجرعة: قرص واحد"
        )
        assertEquals("جوري 🌸", publicTitle)
        assertFalse(publicBody.contains("الفوليك"))

        val (normalTitle, normalBody) = ReminderScheduler.maskForStealthMode(
            isStealth = false,
            title = "موعد دواء الفوليك أسيد",
            body = "الجرعة: قرص واحد"
        )
        assertEquals("موعد دواء الفوليك أسيد", normalTitle)
        assertEquals("الجرعة: قرص واحد", normalBody)
    }
}
