package com.example.ui.teacher

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.unit.dp
import com.example.model.AttendanceRecord
import com.example.model.PrayerProof
import com.example.model.PrayerStatus
import com.example.model.PrayerTimeSlot
import com.example.model.SchoolConfig
import com.example.model.Student
import com.example.model.TeacherNote
import com.example.ui.common.FullScreenPhotoDialog
import com.example.ui.common.ProofPhotoThumbnail
import com.example.ui.common.StatusBadge
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusYellowBg
import com.example.util.DateTimeUtils
import com.example.util.PdfPrintHelper
import com.example.util.ReportTableSpec
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDetailScreen(
    student: Student,
    schoolConfig: SchoolConfig,
    verifierName: String,
    allAttendance: List<AttendanceRecord>,
    allProofs: List<PrayerProof>,
    studentNotes: List<TeacherNote>,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onVerifyProof: (PrayerProof, AttendanceRecord?, Boolean, String?) -> Unit,
    onAddNote: (String, PrayerTimeSlot?, String) -> Unit,
    onShowFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedDateKey by remember { mutableStateOf(DateTimeUtils.todayKey()) }
    var fullPhotoProof by remember { mutableStateOf<PrayerProof?>(null) }
    var verifyingProof by remember { mutableStateOf<Pair<PrayerProof, Boolean>?>(null) }
    var showAddNoteDialog by remember { mutableStateOf(false) }

    val attendanceByDate = remember(allAttendance) { allAttendance.associateBy { it.dateKey } }
    val dayAttendance = attendanceByDate[selectedDateKey]
    val dayProofs = remember(allProofs, selectedDateKey) {
        allProofs.filter { it.dateKey == selectedDateKey }.associateBy { it.prayerKey }
    }

    val overallAvgPct = remember(allAttendance) {
        if (allAttendance.isEmpty()) 0 else (allAttendance.sumOf { it.percentage }.toInt() / allAttendance.size)
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val sorted = allAttendance.sortedByDescending { it.dateKey }
                val spec = ReportTableSpec(
                    title = "Laporan Individu Absensi Salat 5 Waktu",
                    subtitle = "Siswa: ${student.studentName} (${student.className})",
                    schoolName = schoolConfig.schoolName,
                    periodLabel = "Rata-rata Kehadiran: $overallAvgPct%",
                    headers = listOf("Tanggal", "Subuh", "Zuhur", "Asar", "Magrib", "Isya", "Total", "%"),
                    rows = sorted.map { rec ->
                        listOf(
                            rec.dateKey,
                            rec.statusFor(PrayerTimeSlot.SUBUH).label,
                            rec.statusFor(PrayerTimeSlot.ZUHUR).label,
                            rec.statusFor(PrayerTimeSlot.ASAR).label,
                            rec.statusFor(PrayerTimeSlot.MAGRIB).label,
                            rec.statusFor(PrayerTimeSlot.ISYA).label,
                            "${rec.completedCount}/5",
                            "${rec.percentage}%"
                        )
                    },
                    footerSummary = "Wali Kelas: $verifierName • Total Hari Tercatat: ${sorted.size}"
                )
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    PdfPrintHelper.writeReportPdfToStream(out, spec)
                        .onSuccess { onShowFeedback("Laporan PDF siswa berhasil disimpan.") }
                        .onFailure { onShowFeedback(it.message ?: "Gagal menyimpan PDF.") }
                }
            }
        }
    }

    Scaffold(
        containerColor = CreamBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = EmeraldPrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                title = {
                    Column {
                        Text(student.studentName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${student.className} • Rata-rata $overallAvgPct%", style = MaterialTheme.typography.labelSmall, color = GoldContainer)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        pdfExportLauncher.launch("Laporan_${student.studentName.replace(" ", "_")}.pdf")
                    }) {
                        Icon(Icons.Filled.Download, contentDescription = "Unduh Laporan Siswa PDF")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Identity & Summary Card
            item {
                Card(
                    modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Identitas Siswa", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                                Text(student.studentName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "NISN: ${student.nisn ?: "-"} • ${student.className}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(color = EmeraldContainer, shape = RoundedCornerShape(14.dp)) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("$overallAvgPct%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                    Text("Rekap", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showAddNoteDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tambah Catatan")
                            }
                            Button(
                                onClick = {
                                    pdfExportLauncher.launch("Laporan_${student.studentName.replace(" ", "_")}.pdf")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Unduh PDF")
                            }
                        }
                    }
                }
            }

            // Date Stepper
            item {
                Card(
                    modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedDateKey = DateTimeUtils.shiftDateKey(selectedDateKey, -1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Hari sebelumnya")
                        }
                        Text(
                            text = DateTimeUtils.formatIndonesianFullDate(selectedDateKey),
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldPrimary
                        )
                        IconButton(onClick = { selectedDateKey = DateTimeUtils.shiftDateKey(selectedDateKey, 1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Hari berikutnya")
                        }
                    }
                }
            }

            // 5 Prayers Detail Cards
            items(PrayerTimeSlot.entries, key = { it.key }) { slot ->
                val proof = dayProofs[slot.key]
                val status = dayAttendance?.statusFor(slot) ?: PrayerStatus.BELUM
                Card(
                    modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(slot.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (proof != null) "Dikirim: ${DateTimeUtils.formatTimestampFull(proof.submittedAt)}" else "Belum ada laporan",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(status = status)
                        }

                        if (proof != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!proof.photoBase64.isNullOrBlank()) {
                                    ProofPhotoThumbnail(
                                        photoBase64 = proof.photoBase64,
                                        contentDescription = "Foto bukti ${slot.label}",
                                        onClick = { fullPhotoProof = proof },
                                        modifier = Modifier.size(92.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (!proof.excuseReason.isNullOrBlank()) {
                                        Surface(color = StatusYellowBg, shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                text = "Alasan Izin: ${proof.excuseReason}",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                    }
                                    if (!proof.teacherNote.isNullOrBlank()) {
                                        Text(
                                            text = "Catatan Verifikasi: ${proof.teacherNote}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EmeraldPrimary
                                        )
                                    }
                                    if (proof.revisionCount > 1L) {
                                        Text(
                                            text = "Diperbarui ${proof.revisionCount}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { verifyingProof = proof to true },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusBlue),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Verifikasi")
                                }
                                OutlinedButton(
                                    onClick = { verifyingProof = proof to false },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRed),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Perlu Perbaikan")
                                }
                            }
                        }
                    }
                }
            }

            // Teacher Notes History
            if (studentNotes.isNotEmpty()) {
                item {
                    Text(
                        text = "Riwayat Catatan Guru",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPrimary,
                        modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth()
                    )
                }
                items(studentNotes, key = { it.id }) { note ->
                    Card(
                        modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${DateTimeUtils.formatShortDate(note.dateKey)} • ${note.authorName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                            Text(note.note, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Historical Days Recap
            if (allAttendance.isNotEmpty()) {
                item {
                    Text(
                        text = "Riwayat Absensi Harian (${allAttendance.size} Hari)",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPrimary,
                        modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth()
                    )
                }
                items(allAttendance.sortedByDescending { it.dateKey }, key = { it.dateKey }) { rec ->
                    Card(
                        onClick = { selectedDateKey = rec.dateKey },
                        modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(DateTimeUtils.formatIndonesianFullDate(rec.dateKey), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${rec.completedCount}/5 diisi • ${rec.verifiedCount} terverifikasi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text("${rec.percentage}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                        }
                    }
                }
            }
        }
    }

    if (fullPhotoProof != null) {
        val p = fullPhotoProof!!
        FullScreenPhotoDialog(
            photoBase64 = p.photoBase64,
            title = "${p.prayerLabel} • ${student.studentName}",
            subtitle = "Dikirim: ${DateTimeUtils.formatTimestampFull(p.submittedAt)}",
            onDismiss = { fullPhotoProof = null }
        )
    }

    if (verifyingProof != null) {
        val (proof, approved) = verifyingProof!!
        var noteInput by remember { mutableStateOf(proof.teacherNote ?: "") }
        AlertDialog(
            onDismissRequest = { verifyingProof = null },
            title = { Text(if (approved) "Verifikasi ${proof.prayerLabel}" else "Minta Perbaikan ${proof.prayerLabel}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (approved) {
                            "Berikan catatan apresiasi atau pendampingan untuk ${student.studentName} (opsional):"
                        } else {
                            "Berikan alasan mengapa foto bukti perlu dikirim ulang:"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Catatan Guru") },
                        placeholder = { Text("Contoh: Alhamdulillah, pertahankan salat tepat waktu!") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    verifyingProof = null
                    onVerifyProof(proof, dayAttendance, approved, noteInput.ifBlank { null })
                }) {
                    Text(if (approved) "Simpan Verifikasi" else "Kirim Perbaikan")
                }
            },
            dismissButton = {
                TextButton(onClick = { verifyingProof = null }) { Text("Batal") }
            }
        )
    }

    if (showAddNoteDialog) {
        var noteText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddNoteDialog = false },
            title = { Text("Catatan untuk ${student.studentName}") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Isi Catatan / Pesan Pembinaan") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAddNoteDialog = false
                        onAddNote(selectedDateKey, null, noteText)
                    },
                    enabled = noteText.isNotBlank()
                ) {
                    Text("Simpan Catatan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNoteDialog = false }) { Text("Batal") }
            }
        )
    }
}
