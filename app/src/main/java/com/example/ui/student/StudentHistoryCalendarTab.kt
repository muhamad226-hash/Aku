package com.example.ui.student

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.AttendanceRecord
import com.example.model.PrayerProof
import com.example.model.PrayerStatus
import com.example.model.PrayerTimeSlot
import com.example.model.TeacherNote
import com.example.ui.common.EmptyStateBanner
import com.example.ui.common.PrayerProgressBarChart
import com.example.ui.common.ProofPhotoThumbnail
import com.example.ui.common.StatusBadge
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusYellow
import com.example.util.DateTimeUtils
import java.util.Calendar

@Composable
fun StudentHistoryCalendarTab(
    attendanceList: List<AttendanceRecord>,
    proofsList: List<PrayerProof>,
    notes: List<TeacherNote>,
    onPreviewPhoto: (PrayerProof) -> Unit
) {
    val nowCal = remember { Calendar.getInstance() }
    var currentYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var currentMonth by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH)) }
    var selectedDateKey by remember { mutableStateOf(DateTimeUtils.todayKey()) }

    val attendanceByDate = remember(attendanceList) { attendanceList.associateBy { it.dateKey } }
    val selectedAttendance = attendanceByDate[selectedDateKey]
    val selectedProofs = remember(proofsList, selectedDateKey) {
        proofsList.filter { it.dateKey == selectedDateKey }.associateBy { it.prayerKey }
    }

    val last7ChartData = remember(attendanceByDate) {
        DateTimeUtils.recentDateKeys(7).map { key ->
            val short = key.takeLast(2)
            val pct = attendanceByDate[key]?.percentage?.toInt() ?: 0
            short to pct
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 42.dp, start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Kalender & Riwayat Salat",
                style = MaterialTheme.typography.headlineMedium,
                color = EmeraldPrimary
            )
            Text(
                text = "Ketuk tanggal pada kalender untuk melihat detail foto bukti dan verifikasi.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Interactive Monthly Calendar
        item {
            MonthlyAttendanceCalendarCard(
                year = currentYear,
                monthZeroBased = currentMonth,
                selectedDateKey = selectedDateKey,
                attendanceByDate = attendanceByDate,
                onPrevMonth = {
                    if (currentMonth == 0) {
                        currentMonth = 11
                        currentYear -= 1
                    } else {
                        currentMonth -= 1
                    }
                },
                onNextMonth = {
                    if (currentMonth == 11) {
                        currentMonth = 0
                        currentYear += 1
                    } else {
                        currentMonth += 1
                    }
                },
                onSelectDate = { selectedDateKey = it }
            )
        }

        // Selected Date Detail Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = DateTimeUtils.formatIndonesianFullDate(selectedDateKey),
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldPrimary
                        )
                        Text(
                            text = "${selectedAttendance?.percentage ?: 0}%",
                            style = MaterialTheme.typography.titleLarge,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    PrayerTimeSlot.entries.forEach { slot ->
                        val st = selectedAttendance?.statusFor(slot) ?: PrayerStatus.BELUM
                        val proof = selectedProofs[slot.key]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                if (proof?.photoBase64 != null) {
                                    ProofPhotoThumbnail(
                                        photoBase64 = proof.photoBase64,
                                        contentDescription = slot.label,
                                        onClick = { onPreviewPhoto(proof) },
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Column {
                                    Text(slot.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    if (proof?.submittedAt != null) {
                                        Text(
                                            text = DateTimeUtils.formatTimestampTime(proof.submittedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            StatusBadge(status = st)
                        }
                    }
                }
            }
        }

        // 7-Day Progress Chart
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Grafik Perkembangan 7 Hari Terakhir",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PrayerProgressBarChart(items = last7ChartData)
                }
            }
        }

        // Attendance History List
        item {
            Text(
                text = "Riwayat Absensi Sebelumnya",
                style = MaterialTheme.typography.titleMedium,
                color = EmeraldPrimary
            )
        }

        if (attendanceList.isEmpty()) {
            item {
                EmptyStateBanner(
                    title = "Belum Ada Riwayat Absensi",
                    subtitle = "Mulai laporkan salat lima waktu hari ini dari tab Hari Ini."
                )
            }
        } else {
            items(attendanceList, key = { it.dateKey }) { record ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedDateKey = record.dateKey },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = DateTimeUtils.formatIndonesianFullDate(record.dateKey),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${record.completedCount}/5 salat diisi • ${record.verifiedCount} diverifikasi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(color = EmeraldContainer, shape = RoundedCornerShape(50)) {
                            Text(
                                text = "${record.percentage}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (notes.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Semua Catatan Guru",
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldPrimary
                )
            }
            items(notes, key = { it.id }) { note ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "${DateTimeUtils.formatShortDate(note.dateKey)} • ${note.authorName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = note.note, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyAttendanceCalendarCard(
    year: Int,
    monthZeroBased: Int,
    selectedDateKey: String,
    attendanceByDate: Map<String, AttendanceRecord>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit
) {
    val dateKeys = remember(year, monthZeroBased) { DateTimeUtils.monthDateKeys(year, monthZeroBased) }
    val offset = remember(year, monthZeroBased) { DateTimeUtils.firstDayOffsetInWeek(year, monthZeroBased) }
    val dayHeaders = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevMonth) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Bulan sebelumnya")
                }
                Text(
                    text = DateTimeUtils.formatMonthYear(year, monthZeroBased),
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldPrimary
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Bulan berikutnya")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                dayHeaders.forEach { d ->
                    Text(
                        text = d,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            val totalCells = offset + dateKeys.size
            val rows = (totalCells + 6) / 7
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    for (c in 0 until 7) {
                        val idx = r * 7 + c - offset
                        if (idx in dateKeys.indices) {
                            val key = dateKeys[idx]
                            val dayNum = key.takeLast(2).toIntOrNull() ?: (idx + 1)
                            val record = attendanceByDate[key]
                            val pct = record?.percentage?.toInt() ?: -1
                            val isSelected = key == selectedDateKey
                            val dotColor = when {
                                pct >= 80 -> StatusGreen
                                pct in 1..79 -> StatusYellow
                                pct == 0 -> StatusRed
                                else -> Color.Transparent
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) EmeraldContainer else Color.Transparent)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.dp,
                                        color = if (isSelected) EmeraldPrimary else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onSelectDate(key) }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$dayNum",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
