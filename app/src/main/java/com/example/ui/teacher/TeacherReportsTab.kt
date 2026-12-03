package com.example.ui.teacher

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AttendanceRecord
import com.example.model.PrayerTimeSlot
import com.example.model.SchoolConfig
import com.example.model.Student
import com.example.ui.common.PrayerProgressBarChart
import com.example.ui.theme.EmeraldPrimary
import com.example.util.DateTimeUtils
import com.example.util.ExcelXlsxHelper
import com.example.util.PdfPrintHelper
import com.example.util.ReportTableSpec
import kotlinx.coroutines.launch
import java.util.Calendar

enum class ReportPeriod(val label: String) {
    HARIAN("Harian"),
    MINGGUAN("Mingguan"),
    BULANAN("Bulanan"),
    SEMESTER("Semester")
}

data class StudentRecapRow(
    val studentName: String,
    val subuh: Int,
    val zuhur: Int,
    val asar: Int,
    val magrib: Int,
    val isya: Int,
    val totalFilled: Int,
    val maxPossible: Int,
    val percentage: Int
)

@Composable
fun TeacherReportsTab(
    schoolConfig: SchoolConfig,
    students: List<Student>,
    allAttendance: List<AttendanceRecord>,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedPeriod by remember { mutableStateOf(ReportPeriod.HARIAN) }
    var anchorDateKey by remember { mutableStateOf(DateTimeUtils.todayKey()) }
    var searchName by remember { mutableStateOf("") }
    var selectedPrayerFilter by remember { mutableStateOf<PrayerTimeSlot?>(null) }

    val activeStudents = remember(students) { students.filter { it.active }.sortedBy { it.studentName.lowercase() } }

    val dateRangeKeys = remember(selectedPeriod, anchorDateKey) {
        when (selectedPeriod) {
            ReportPeriod.HARIAN -> listOf(anchorDateKey)
            ReportPeriod.MINGGUAN -> DateTimeUtils.recentDateKeys(7, anchorDateKey)
            ReportPeriod.BULANAN -> {
                val cal = Calendar.getInstance().apply {
                    time = DateTimeUtils.parseDateKey(anchorDateKey) ?: java.util.Date()
                }
                DateTimeUtils.monthDateKeys(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
            }
            ReportPeriod.SEMESTER -> {
                val (start, end) = DateTimeUtils.semesterDateRange(anchorDateKey)
                val list = mutableListOf<String>()
                var cursor = start
                var guard = 0
                while (cursor <= end && guard < 200) {
                    list.add(cursor)
                    cursor = DateTimeUtils.shiftDateKey(cursor, 1)
                    guard++
                }
                list
            }
        }
    }

    val periodLabel = remember(selectedPeriod, anchorDateKey, dateRangeKeys) {
        when (selectedPeriod) {
            ReportPeriod.HARIAN -> DateTimeUtils.formatIndonesianFullDate(anchorDateKey)
            ReportPeriod.MINGGUAN -> "${DateTimeUtils.formatShortDate(dateRangeKeys.first())} - ${DateTimeUtils.formatShortDate(dateRangeKeys.last())}"
            ReportPeriod.BULANAN -> {
                val cal = Calendar.getInstance().apply {
                    time = DateTimeUtils.parseDateKey(anchorDateKey) ?: java.util.Date()
                }
                DateTimeUtils.formatMonthYear(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
            }
            ReportPeriod.SEMESTER -> "Semester ${schoolConfig.semester} (${schoolConfig.academicYear})"
        }
    }

    val dateSet = remember(dateRangeKeys) { dateRangeKeys.toSet() }
    val filteredAttendance = remember(allAttendance, dateSet) {
        allAttendance.filter { it.dateKey in dateSet }
    }

    val recapRows = remember(activeStudents, filteredAttendance, dateRangeKeys, searchName, selectedPrayerFilter) {
        val daysCount = when (selectedPeriod) {
            ReportPeriod.HARIAN -> 1
            ReportPeriod.MINGGUAN -> 7
            ReportPeriod.BULANAN -> dateRangeKeys.size
            ReportPeriod.SEMESTER -> filteredAttendance.map { it.dateKey }.distinct().size.coerceAtLeast(1)
        }
        activeStudents
            .filter { searchName.isBlank() || it.studentName.contains(searchName.trim(), ignoreCase = true) }
            .map { st ->
                val records = filteredAttendance.filter { it.studentId == st.id }
                val subuh = records.count { it.statusFor(PrayerTimeSlot.SUBUH).isFilled() }
                val zuhur = records.count { it.statusFor(PrayerTimeSlot.ZUHUR).isFilled() }
                val asar = records.count { it.statusFor(PrayerTimeSlot.ASAR).isFilled() }
                val magrib = records.count { it.statusFor(PrayerTimeSlot.MAGRIB).isFilled() }
                val isya = records.count { it.statusFor(PrayerTimeSlot.ISYA).isFilled() }

                val totalFilled = if (selectedPrayerFilter == null) {
                    subuh + zuhur + asar + magrib + isya
                } else {
                    when (selectedPrayerFilter!!) {
                        PrayerTimeSlot.SUBUH -> subuh
                        PrayerTimeSlot.ZUHUR -> zuhur
                        PrayerTimeSlot.ASAR -> asar
                        PrayerTimeSlot.MAGRIB -> magrib
                        PrayerTimeSlot.ISYA -> isya
                    }
                }
                val maxPossible = if (selectedPrayerFilter == null) daysCount * 5 else daysCount
                val pct = if (maxPossible > 0) ((totalFilled * 100) / maxPossible).coerceAtMost(100) else 0
                StudentRecapRow(
                    studentName = st.studentName,
                    subuh = subuh,
                    zuhur = zuhur,
                    asar = asar,
                    magrib = magrib,
                    isya = isya,
                    totalFilled = totalFilled,
                    maxPossible = maxPossible,
                    percentage = pct
                )
            }
    }

    val prayerBarData = remember(recapRows, selectedPeriod, dateRangeKeys) {
        val denom = (activeStudents.size * when (selectedPeriod) {
            ReportPeriod.HARIAN -> 1
            ReportPeriod.MINGGUAN -> 7
            ReportPeriod.BULANAN -> dateRangeKeys.size
            ReportPeriod.SEMESTER -> filteredAttendance.map { it.dateKey }.distinct().size.coerceAtLeast(1)
        }).coerceAtLeast(1)
        listOf(
            "Subuh" to ((recapRows.sumOf { it.subuh } * 100) / denom).coerceAtMost(100),
            "Zuhur" to ((recapRows.sumOf { it.zuhur } * 100) / denom).coerceAtMost(100),
            "Asar" to ((recapRows.sumOf { it.asar } * 100) / denom).coerceAtMost(100),
            "Magrib" to ((recapRows.sumOf { it.magrib } * 100) / denom).coerceAtMost(100),
            "Isya" to ((recapRows.sumOf { it.isya } * 100) / denom).coerceAtMost(100)
        )
    }

    val reportSpec = remember(recapRows, selectedPeriod, periodLabel, schoolConfig) {
        val headers = listOf("Nama Siswa", "Subuh", "Zuhur", "Asar", "Magrib", "Isya", "Total", "Persentase")
        val rows = recapRows.map { r ->
            listOf(
                r.studentName,
                "${r.subuh}",
                "${r.zuhur}",
                "${r.asar}",
                "${r.magrib}",
                "${r.isya}",
                "${r.totalFilled}/${r.maxPossible}",
                "${r.percentage}%"
            )
        }
        val avg = if (recapRows.isEmpty()) 0 else recapRows.sumOf { it.percentage } / recapRows.size
        ReportTableSpec(
            title = "Rekapitulasi ${selectedPeriod.label} Absensi Salat 5 Waktu",
            subtitle = "Kelas 6 • ${schoolConfig.teacherName}",
            schoolName = schoolConfig.schoolName,
            periodLabel = periodLabel,
            headers = headers,
            rows = rows,
            footerSummary = "Jumlah Siswa: ${recapRows.size} • Rata-rata Kelas: $avg%"
        )
    }

    val xlsxExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            scope.launch {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    ExcelXlsxHelper.writeXlsxToStream(
                        outputStream = out,
                        sheetTitle = "Rekap ${selectedPeriod.label}",
                        headers = reportSpec.headers,
                        rows = reportSpec.rows
                    ).onSuccess {
                        onShowFeedback("Laporan Excel (.xlsx) berhasil disimpan.")
                    }.onFailure {
                        onShowFeedback(it.message ?: "Gagal mengekspor Excel.")
                    }
                }
            }
        }
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    PdfPrintHelper.writeReportPdfToStream(out, reportSpec)
                        .onSuccess { onShowFeedback("Laporan PDF berhasil disimpan.") }
                        .onFailure { onShowFeedback(it.message ?: "Gagal mengekspor PDF.") }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 42.dp, start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Rekapitulasi & Laporan",
                style = MaterialTheme.typography.headlineMedium,
                color = EmeraldPrimary
            )
            Text(
                text = periodLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Period Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ReportPeriod.entries.size) { idx ->
                    val period = ReportPeriod.entries[idx]
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        label = { Text(period.label) }
                    )
                }
            }
        }

        // Prayer Time Filter & Student Search
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedPrayerFilter == null,
                            onClick = { selectedPrayerFilter = null },
                            label = { Text("Semua 5 Waktu") }
                        )
                    }
                    items(PrayerTimeSlot.entries.size) { idx ->
                        val slot = PrayerTimeSlot.entries[idx]
                        FilterChip(
                            selected = selectedPrayerFilter == slot,
                            onClick = { selectedPrayerFilter = slot },
                            label = { Text(slot.label.removePrefix("Salat ")) }
                        )
                    }
                }
                OutlinedTextField(
                    value = searchName,
                    onValueChange = { searchName = it },
                    placeholder = { Text("Filter nama siswa...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Export Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        xlsxExportLauncher.launch("Rekap_Salat_${selectedPeriod.label}_${DateTimeUtils.todayKey()}.xlsx")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Excel", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = {
                        pdfExportLauncher.launch("Rekap_Salat_${selectedPeriod.label}_${DateTimeUtils.todayKey()}.pdf")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = { PdfPrintHelper.printReport(context, reportSpec) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cetak", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Bar Chart Per Prayer Time
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Rekap Persentase per Waktu Salat (${selectedPeriod.label})",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PrayerProgressBarChart(items = prayerBarData)
                }
            }
        }

        // Recap Table: Nama siswa | Subuh | Zuhur | Asar | Magrib | Isya | Total | Persentase
        item {
            val hScroll = rememberScrollState()
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.horizontalScroll(hScroll)) {
                    Row(
                        modifier = Modifier
                            .background(EmeraldPrimary)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        RecapHeader("Nama Siswa", 160.dp)
                        RecapHeader("Subuh", 56.dp)
                        RecapHeader("Zuhur", 56.dp)
                        RecapHeader("Asar", 56.dp)
                        RecapHeader("Magrib", 56.dp)
                        RecapHeader("Isya", 56.dp)
                        RecapHeader("Total", 64.dp)
                        RecapHeader("Persentase", 80.dp)
                    }
                    if (recapRows.isEmpty()) {
                        Text(
                            text = "Belum ada data siswa atau absensi pada filter ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        recapRows.forEach { r ->
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    r.studentName,
                                    modifier = Modifier.width(160.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("${r.subuh}", modifier = Modifier.width(56.dp), style = MaterialTheme.typography.bodySmall)
                                Text("${r.zuhur}", modifier = Modifier.width(56.dp), style = MaterialTheme.typography.bodySmall)
                                Text("${r.asar}", modifier = Modifier.width(56.dp), style = MaterialTheme.typography.bodySmall)
                                Text("${r.magrib}", modifier = Modifier.width(56.dp), style = MaterialTheme.typography.bodySmall)
                                Text("${r.isya}", modifier = Modifier.width(56.dp), style = MaterialTheme.typography.bodySmall)
                                Text("${r.totalFilled}/${r.maxPossible}", modifier = Modifier.width(64.dp), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Text("${r.percentage}%", modifier = Modifier.width(80.dp), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecapHeader(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.width(width)
    )
}
