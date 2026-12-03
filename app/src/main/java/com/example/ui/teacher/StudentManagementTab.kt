package com.example.ui.teacher

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Student
import com.example.ui.common.EmptyStateBanner
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg
import com.example.util.ExcelXlsxHelper
import com.example.util.ImportedStudentRow
import kotlinx.coroutines.launch

@Composable
fun StudentManagementTab(
    students: List<Student>,
    isBusy: Boolean,
    onAddStudent: (String, String?, String) -> Unit,
    onUpdateStudent: (Student, String, String?, String) -> Unit,
    onToggleActive: (Student, Boolean) -> Unit,
    onUnlinkAccount: (Student) -> Unit,
    onDeleteStudent: (Student) -> Unit,
    onImportStudents: (List<ImportedStudentRow>) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var sortAscending by remember { mutableStateOf(true) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var deletingStudent by remember { mutableStateOf<Student?>(null) }
    var pendingImportRows by remember { mutableStateOf<List<ImportedStudentRow>?>(null) }

    val importExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ExcelXlsxHelper.importStudentsFromUri(context, uri)
                    .onSuccess { rows -> pendingImportRows = rows }
                    .onFailure { err -> onShowFeedback(err.message ?: "Gagal membaca file Excel.") }
            }
        }
    }

    val templateExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            scope.launch {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    ExcelXlsxHelper.writeXlsxToStream(
                        outputStream = out,
                        sheetTitle = "Template Siswa Kelas 6",
                        headers = listOf("No", "Nama Siswa", "NISN", "Kelas"),
                        rows = listOf(
                            listOf("1", "Ahmad Fauzi", "0123456789", "Kelas 6"),
                            listOf("2", "Siti Aisyah", "0123456790", "Kelas 6")
                        )
                    ).onSuccess {
                        onShowFeedback("Template Excel berhasil disimpan.")
                    }.onFailure {
                        onShowFeedback(it.message ?: "Gagal membuat template Excel.")
                    }
                }
            }
        }
    }

    val filteredSorted = remember(students, searchQuery, sortAscending) {
        val filtered = students.filter {
            searchQuery.isBlank() || it.studentName.contains(searchQuery.trim(), ignoreCase = true)
        }
        if (sortAscending) filtered.sortedBy { it.studentName.lowercase() }
        else filtered.sortedByDescending { it.studentName.lowercase() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 42.dp, start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Manajemen Data Siswa Kelas 6",
                style = MaterialTheme.typography.headlineMedium,
                color = EmeraldPrimary
            )
            Text(
                text = "Total ${students.size} siswa (${students.count { it.active }} aktif) • SDN Plosogede 1",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showAddDialog = true },
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_student_button")
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Siswa")
                }
                OutlinedButton(
                    onClick = {
                        importExcelLauncher.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "text/csv",
                                "text/comma-separated-values",
                                "*/*"
                            )
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_excel_button")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Impor Excel")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { templateExportLauncher.launch("Template_Siswa_SDN_Plosogede_1.xlsx") }
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Unduh Template Excel (.xlsx)")
                }
                FilterChip(
                    selected = true,
                    onClick = { sortAscending = !sortAscending },
                    leadingIcon = { Icon(Icons.Filled.SortByAlpha, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (sortAscending) "Urut A-Z" else "Urut Z-A") }
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari nama siswa...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filteredSorted.isEmpty()) {
            item {
                EmptyStateBanner(
                    title = "Daftar Siswa Masih Kosong",
                    subtitle = "Tambahkan nama siswa kelas 6 secara manual atau impor daftar siswa dari file Excel (.xlsx / .csv)."
                )
            }
        } else {
            items(filteredSorted, key = { it.id }) { student ->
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.studentName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${student.className} • NISN: ${student.nisn ?: "-"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = if (student.active) StatusGreenBg else StatusRedBg,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (student.active) "Aktif" else "Nonaktif",
                                    color = if (student.active) StatusGreen else StatusRed,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = student.active,
                                    onCheckedChange = { onToggleActive(student, it) }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (!student.linkedUserId.isNullOrBlank()) "Akun Google tertaut" else "Belum login",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!student.linkedUserId.isNullOrBlank()) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                if (!student.linkedUserId.isNullOrBlank()) {
                                    IconButton(onClick = { onUnlinkAccount(student) }) {
                                        Icon(Icons.Filled.LinkOff, contentDescription = "Reset Tautan Akun", tint = EmeraldPrimary)
                                    }
                                }
                                IconButton(onClick = { editingStudent = student }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit Nama Siswa", tint = EmeraldPrimary)
                                }
                                IconButton(onClick = { deletingStudent = student }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Hapus Siswa", tint = StatusRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        StudentFormDialog(
            title = "Tambah Siswa Kelas 6",
            initialName = "",
            initialNisn = "",
            initialClass = "Kelas 6",
            onDismiss = { showAddDialog = false },
            onSave = { name, nisn, cls ->
                showAddDialog = false
                onAddStudent(name, nisn, cls)
            }
        )
    }

    if (editingStudent != null) {
        val st = editingStudent!!
        StudentFormDialog(
            title = "Edit Data Siswa",
            initialName = st.studentName,
            initialNisn = st.nisn ?: "",
            initialClass = st.className,
            onDismiss = { editingStudent = null },
            onSave = { name, nisn, cls ->
                editingStudent = null
                onUpdateStudent(st, name, nisn, cls)
            }
        )
    }

    if (deletingStudent != null) {
        val st = deletingStudent!!
        AlertDialog(
            onDismissRequest = { deletingStudent = null },
            title = { Text("Hapus Data Siswa?") },
            text = {
                Text("Anda yakin ingin menghapus \"${st.studentName}\" dari daftar siswa SDN Plosogede 1? Tindakan ini tidak dapat dibatalkan.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        deletingStudent = null
                        onDeleteStudent(st)
                    }
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingStudent = null }) { Text("Batal") }
            }
        )
    }

    if (pendingImportRows != null) {
        val rows = pendingImportRows!!
        AlertDialog(
            onDismissRequest = { pendingImportRows = null },
            title = { Text("Konfirmasi Impor ${rows.size} Siswa") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Pratinjau daftar siswa dari file Excel:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    rows.take(8).forEachIndexed { idx, r ->
                        Surface(color = EmeraldContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "${idx + 1}. ${r.name}${r.nisn?.let { " ($it)" } ?: ""}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (rows.size > 8) {
                        Text("... dan ${rows.size - 8} siswa lainnya", style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    pendingImportRows = null
                    onImportStudents(rows)
                }) {
                    Text("Impor Sekarang")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportRows = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun StudentFormDialog(
    title: String,
    initialName: String,
    initialNisn: String,
    initialClass: String,
    onDismiss: () -> Unit,
    onSave: (String, String?, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var nisn by remember { mutableStateOf(initialNisn) }
    var className by remember { mutableStateOf(initialClass) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Lengkap Siswa *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nisn,
                    onValueChange = { nisn = it },
                    label = { Text("NISN (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = className,
                    onValueChange = { className = it },
                    label = { Text("Kelas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, nisn.ifBlank { null }, className) },
                enabled = name.trim().length >= 2
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
