package com.example.ui.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AttendanceRecord
import com.example.model.PrayerProof
import com.example.model.PrayerStatus
import com.example.model.PrayerTimeSlot
import com.example.model.SchoolConfig
import com.example.model.Student
import com.example.model.UserAccount
import com.example.ui.common.EmptyStateBanner
import com.example.ui.common.StatusDotCell
import com.example.ui.common.StatusLegendRow
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusYellow
import com.example.util.DateTimeUtils

@Composable
fun TeacherMonitoringTab(
    account: UserAccount,
    schoolConfig: SchoolConfig,
    students: List<Student>,
    allAttendance: List<AttendanceRecord>,
    allProofs: List<PrayerProof>,
    onSelectStudent: (Student) -> Unit,
    onSignOut: () -> Unit
) {
    var selectedDateKey by remember { mutableStateOf(DateTimeUtils.todayKey()) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("Semua") }

    val activeStudents = remember(students) { students.filter { it.active } }
    val dayAttendanceMap = remember(allAttendance, selectedDateKey) {
        allAttendance.filter { it.dateKey == selectedDateKey }.associateBy { it.studentId }
    }
    val dayProofs = remember(allProofs, selectedDateKey) {
        allProofs.filter { it.dateKey == selectedDateKey }
    }

    // 6 Required Teacher Statistics
    val totalStudents = activeStudents.size
    val studentsFilled = activeStudents.count { (dayAttendanceMap[it.id]?.completedCount ?: 0L) > 0L }
    val studentsNotFilled = (totalStudents - studentsFilled).coerceAtLeast(0)
    val totalReportsToday = dayProofs.size
    val verifiedReportsToday = dayProofs.count { it.verificationStatus == PrayerStatus.TERVERIFIKASI.raw }
    val pendingReportsToday = dayProofs.count { it.verificationStatus == PrayerStatus.MENUNGGU.raw }

    val filteredStudents = remember(activeStudents, dayAttendanceMap, searchQuery, statusFilter) {
        activeStudents.filter { student ->
            val matchesName = searchQuery.isBlank() ||
                student.studentName.contains(searchQuery.trim(), ignoreCase = true)
            val att = dayAttendanceMap[student.id]
            val filledCount = att?.completedCount ?: 0L
            val hasPending = PrayerTimeSlot.entries.any {
                att?.statusFor(it) == PrayerStatus.MENUNGGU
            }
            val matchesFilter = when (statusFilter) {
                "Sudah Mengisi" -> filledCount > 0L
                "Belum Mengisi" -> filledCount == 0L
                "Menunggu Verifikasi" -> hasPending
                else -> true
            }
            matchesName && matchesFilter
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(EmeraldDark, EmeraldPrimary)))
                    .padding(top = 42.dp, start = 20.dp, end = 20.dp, bottom = 20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = GoldContainer) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Dashboard Guru • ${schoolConfig.schoolName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldContainer
                                )
                                Text(
                                    text = account.displayName.ifBlank { "Administrator Kelas 6" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("teacher_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Keluar Akun",
                                tint = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Date Stepper
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { selectedDateKey = DateTimeUtils.shiftDateKey(selectedDateKey, -1) }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Tanggal sebelumnya",
                                    tint = Color.White
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = DateTimeUtils.formatIndonesianFullDate(selectedDateKey),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                if (selectedDateKey != DateTimeUtils.todayKey()) {
                                    Text(
                                        text = "Kembali ke Hari Ini",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldContainer,
                                        modifier = Modifier.clickable { selectedDateKey = DateTimeUtils.todayKey() }
                                    )
                                }
                            }
                            IconButton(onClick = { selectedDateKey = DateTimeUtils.shiftDateKey(selectedDateKey, 1) }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Tanggal berikutnya",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6 Statistics Cards
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatKpiCard("Total Siswa", "$totalStudents", EmeraldPrimary, Modifier.weight(1f))
                    StatKpiCard("Sudah Mengisi", "$studentsFilled", StatusGreen, Modifier.weight(1f))
                    StatKpiCard("Belum Mengisi", "$studentsNotFilled", StatusRed, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatKpiCard("Laporan Masuk", "$totalReportsToday", EmeraldPrimary, Modifier.weight(1f))
                    StatKpiCard("Diverifikasi", "$verifiedReportsToday", StatusBlue, Modifier.weight(1f))
                    StatKpiCard("Belum Verifikasi", "$pendingReportsToday", StatusYellow, Modifier.weight(1f))
                }
            }
        }

        // Search & Filter
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama siswa kelas 6...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                val filters = listOf("Semua", "Sudah Mengisi", "Belum Mengisi", "Menunggu Verifikasi")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters.size) { idx ->
                        val f = filters[idx]
                        FilterChip(
                            selected = statusFilter == f,
                            onClick = { statusFilter = f },
                            label = { Text(f) }
                        )
                    }
                }
                StatusLegendRow()
            }
        }

        // Monitoring Table
        item {
            if (activeStudents.isEmpty()) {
                EmptyStateBanner(
                    title = "Belum Ada Data Siswa Terdaftar",
                    subtitle = "Buka tab Data Siswa untuk menambah daftar siswa kelas 6 atau mengimpor dari Excel.",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            } else {
                MonitoringTableCard(
                    students = filteredStudents,
                    attendanceByStudent = dayAttendanceMap,
                    onSelectStudent = onSelectStudent,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun StatKpiCard(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MonitoringTableCard(
    students: List<Student>,
    attendanceByStudent: Map<String, AttendanceRecord>,
    onSelectStudent: (Student) -> Unit,
    modifier: Modifier = Modifier
) {
    val hScroll = rememberScrollState()
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.horizontalScroll(hScroll)) {
            // Header Row (10 Columns)
            Row(
                modifier = Modifier
                    .background(EmeraldPrimary)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TableHeaderCell("No", 36.dp)
                TableHeaderCell("Nama Siswa", 160.dp)
                TableHeaderCell("Subuh", 56.dp)
                TableHeaderCell("Zuhur", 56.dp)
                TableHeaderCell("Asar", 56.dp)
                TableHeaderCell("Magrib", 56.dp)
                TableHeaderCell("Isya", 56.dp)
                TableHeaderCell("Total", 56.dp)
                TableHeaderCell("%", 54.dp)
                TableHeaderCell("Aksi", 90.dp)
            }

            if (students.isEmpty()) {
                Text(
                    text = "Tidak ada siswa yang sesuai filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                students.forEachIndexed { index, student ->
                    val att = attendanceByStudent[student.id]
                    val completed = att?.completedCount ?: 0L
                    val pct = att?.percentage ?: 0L
                    Row(
                        modifier = Modifier
                            .clickable { onSelectStudent(student) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${index + 1}", modifier = Modifier.width(36.dp), style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = student.studentName,
                            modifier = Modifier.width(160.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        PrayerTimeSlot.entries.forEach { slot ->
                            Box(modifier = Modifier.width(56.dp), contentAlignment = Alignment.Center) {
                                StatusDotCell(status = att?.statusFor(slot) ?: PrayerStatus.BELUM)
                            }
                        }
                        Text(
                            text = "$completed/5",
                            modifier = Modifier.width(56.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$pct%",
                            modifier = Modifier.width(54.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary
                        )
                        TextButton(
                            onClick = { onSelectStudent(student) },
                            modifier = Modifier.width(90.dp)
                        ) {
                            Text("Detail", style = MaterialTheme.typography.labelMedium)
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                }
            }
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.width(width)
    )
}
