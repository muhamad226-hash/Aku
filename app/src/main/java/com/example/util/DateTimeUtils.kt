package com.example.util

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateTimeUtils {
    private val localeId = Locale.forLanguageTag("id-ID")
    private val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val fullIndonesianFormat = SimpleDateFormat("EEEE, d MMMM yyyy", localeId)
    private val shortDateFormat = SimpleDateFormat("d MMM yyyy", localeId)
    private val monthYearFormat = SimpleDateFormat("MMMM yyyy", localeId)
    private val timeWibFormat = SimpleDateFormat("HH:mm", localeId)
    private val dateTimeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", localeId)

    fun todayKey(): String = keyFormat.format(Date())

    fun formatDateKey(date: Date): String = keyFormat.format(date)

    fun parseDateKey(dateKey: String): Date? = runCatching { keyFormat.parse(dateKey) }.getOrNull()

    fun formatIndonesianFullDate(dateKey: String = todayKey()): String {
        val date = parseDateKey(dateKey) ?: Date()
        return fullIndonesianFormat.format(date)
    }

    fun formatShortDate(dateKey: String): String {
        val date = parseDateKey(dateKey) ?: return dateKey
        return shortDateFormat.format(date)
    }

    fun formatMonthYear(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return monthYearFormat.format(cal.time)
    }

    fun formatTimestampTime(timestamp: Timestamp?): String {
        if (timestamp == null) return "-"
        return "${timeWibFormat.format(timestamp.toDate())} WIB"
    }

    fun formatTimestampFull(timestamp: Timestamp?): String {
        if (timestamp == null) return "-"
        return "${dateTimeFormat.format(timestamp.toDate())} WIB"
    }

    fun nowRevisionStamp(): String = "${dateTimeFormat.format(Date())} WIB"

    fun shiftDateKey(dateKey: String, deltaDays: Int): String {
        val cal = Calendar.getInstance().apply {
            time = parseDateKey(dateKey) ?: Date()
            add(Calendar.DAY_OF_MONTH, deltaDays)
        }
        return keyFormat.format(cal.time)
    }

    fun recentDateKeys(days: Int, endDateKey: String = todayKey()): List<String> {
        val endDate = parseDateKey(endDateKey) ?: Date()
        val cal = Calendar.getInstance()
        return (days - 1 downTo 0).map { offset ->
            cal.time = endDate
            cal.add(Calendar.DAY_OF_MONTH, -offset)
            keyFormat.format(cal.time)
        }
    }

    fun monthDateKeys(year: Int, monthZeroBased: Int): List<String> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return (1..maxDay).map { day ->
            cal.set(Calendar.DAY_OF_MONTH, day)
            keyFormat.format(cal.time)
        }
    }

    fun firstDayOffsetInWeek(year: Int, monthZeroBased: Int): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        // Monday = 0 .. Sunday = 6
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return when (dow) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    fun semesterDateRange(endDateKey: String = todayKey()): Pair<String, String> {
        val cal = Calendar.getInstance().apply {
            time = parseDateKey(endDateKey) ?: Date()
        }
        val month = cal.get(Calendar.MONTH) // 0..11
        val year = cal.get(Calendar.YEAR)
        return if (month >= Calendar.JULY) {
            // Semester Ganjil: Jul - Dec
            val start = String.format(Locale.US, "%04d-07-01", year)
            val end = String.format(Locale.US, "%04d-12-31", year)
            start to end
        } else {
            // Semester Genap: Jan - Jun
            val start = String.format(Locale.US, "%04d-01-01", year)
            val end = String.format(Locale.US, "%04d-06-30", year)
            start to end
        }
    }

    fun normalizeStudentName(name: String): String =
        name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

    fun studentNameSlug(name: String): String =
        normalizeStudentName(name).replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "siswa" }
}
