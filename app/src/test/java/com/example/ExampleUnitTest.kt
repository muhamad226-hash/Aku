package com.example

import com.example.model.AttendanceRecord
import com.example.model.PrayerStatus
import com.example.model.PrayerTimeSlot
import com.example.util.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `student name normalization and slug generation are consistent`() {
        assertEquals("ahmad fauzi", DateTimeUtils.normalizeStudentName("  Ahmad   Fauzi "))
        assertEquals("ahmad_fauzi", DateTimeUtils.studentNameSlug("  Ahmad   Fauzi! "))
    }

    @Test
    fun `prayer status safe parsing falls back to BELUM`() {
        assertEquals(PrayerStatus.TERVERIFIKASI, PrayerStatus.fromRaw("terverifikasi"))
        assertEquals(PrayerStatus.BELUM, PrayerStatus.fromRaw("unknown_value"))
        assertTrue(PrayerStatus.MENUNGGU.isFilled())
        assertTrue(PrayerStatus.IZIN.isFilled())
        assertFalse(PrayerStatus.BELUM.isFilled())
        assertFalse(PrayerStatus.DITOLAK.isFilled())
    }

    @Test
    fun `attendance record maps all five prayer slots`() {
        val record = AttendanceRecord(
            studentId = "stu_1",
            studentName = "Ahmad Fauzi",
            dateKey = "2026-12-02",
            subuhStatus = "terverifikasi",
            zuhurStatus = "menunggu",
            asarStatus = "izin",
            magribStatus = "ditolak",
            isyaStatus = "belum"
        )
        assertEquals(PrayerStatus.TERVERIFIKASI, record.statusFor(PrayerTimeSlot.SUBUH))
        assertEquals(PrayerStatus.MENUNGGU, record.statusFor(PrayerTimeSlot.ZUHUR))
        assertEquals(PrayerStatus.IZIN, record.statusFor(PrayerTimeSlot.ASAR))
        assertEquals(PrayerStatus.DITOLAK, record.statusFor(PrayerTimeSlot.MAGRIB))
        assertEquals(PrayerStatus.BELUM, record.statusFor(PrayerTimeSlot.ISYA))
    }
}
