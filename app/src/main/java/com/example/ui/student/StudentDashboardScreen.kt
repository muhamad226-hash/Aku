package com.example.ui.student

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AttendanceRecord
import com.example.model.PrayerProof
import com.example.model.PrayerStatus
import com.example.model.PrayerTimeSlot
import com.example.model.SchoolConfig
import com.example.model.TeacherNote
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.common.FullScreenPhotoDialog
import com.example.ui.common.LoadingScreen
import com.example.ui.common.ProofPhotoThumbnail
import com.example.ui.common.StatusBadge
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusRedBg
import com.example.ui.theme.StatusYellowBg
import com.example.util.DateTimeUtils
import com.example.util.ImageUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDashboardScreen(
    account: UserAccount,
    schoolConfig: SchoolConfig,
    viewModel: StudentViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val proofsState by viewModel.proofsState.collectAsStateWithLifecycle()
    val notes by viewModel.notesState.collectAsStateWithLifecycle()
    val reminderStates by viewModel.reminderStates.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activePhotoSlot by remember { mutableStateOf<PrayerTimeSlot?>(null) }
    var activeExcuseSlot by remember { mutableStateOf<PrayerTimeSlot?>(null) }
    var previewProof by remember { mutableStateOf<PrayerProof?>(null) }
    var isCompressingPhoto by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val studentId = account.linkedStudentId.orEmpty()
    val studentName = account.linkedStudentName ?: account.displayName

    LaunchedEffect(feedback) {
        if (!feedback.isNullOrBlank()) {
            snackbarHostState.showSnackbar(feedback!!)
            viewModel.clearFeedback()
        }
    }

    val attendanceList = (attendanceState as? UiState.Success)?.data ?: emptyList()
    val proofsList = (proofsState as? UiState.Success)?.data ?: emptyList()
    val todayKey = DateTimeUtils.todayKey()
    val todayAttendance = attendanceList.firstOrNull { it.dateKey == todayKey }
    val todayProofsMap = remember(proofsList, todayKey) {
        proofsList.filter { it.dateKey == todayKey }.associateBy { it.prayerKey }
    }

    fun handleSelectedImageUri(uri: Uri, slot: PrayerTimeSlot) {
        scope.launch {
            isCompressingPhoto = true
            val result = ImageUtils.compressUriToBase64(context, uri)
            isCompressingPhoto = false
            result.onSuccess { base64 ->
                viewModel.submitPrayer(
                    studentId = studentId,
                    studentName = studentName,
                    slot = slot,
                    photoBase64 = base64,
                    excuseReason = null,
                    existingTodayAttendance = todayAttendance,
                    existingProof = todayProofsMap[slot.key]
                )
            }.onFailure { err ->
                snackbarHostState.showSnackbar(err.message ?: "Gagal memproses foto.")
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = activePhotoSlot
        activePhotoSlot = null
        if (uri != null && slot != null) {
            handleSelectedImageUri(uri, slot)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        val slot = activePhotoSlot
        pendingCameraUri = null
        activePhotoSlot = null
        if (success && uri != null && slot != null) {
            handleSelectedImageUri(uri, slot)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val slot = activePhotoSlot
        if (granted && slot != null) {
            val uri = ImageUtils.createTempCameraUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            activePhotoSlot = null
            scope.launch {
                snackbarHostState.showSnackbar("Izin kamera diperlukan untuk memotret bukti salat, atau gunakan Galeri.")
            }
        }
    }

    val navItems = listOf(
        Triple(0, "Hari Ini", Icons.Filled.Today),
        Triple(1, "Kalender & Riwayat", Icons.Filled.CalendarMonth),
        Triple(2, "Pengingat & Info", Icons.Filled.NotificationsActive)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = CreamBackground,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { (idx, label, icon) ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        Spacer(modifier = Modifier.height(16.dp))
                        navItems.forEach { (idx, label, icon) ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxSize()
                    ) {
                        when {
                            attendanceState is UiState.Loading && proofsState is UiState.Loading -> {
                                LoadingScreen("Memuat data absensi salat...")
                            }
                            attendanceState is UiState.Error -> {
                                ErrorStateBox((attendanceState as UiState.Error).message)
                            }
                            else -> {
                                when (selectedTab) {
                                    0 -> StudentTodayContent(
                                        studentName = studentName,
                                        schoolConfig = schoolConfig,
                                        todayKey = todayKey,
                                        todayAttendance = todayAttendance,
                                        todayProofsMap = todayProofsMap,
                                        recentNotes = notes.take(3),
                                        isBusy = isSubmitting || isCompressingPhoto,
                                        onUploadClick = { slot -> activePhotoSlot = slot },
                                        onExcuseClick = { slot -> activeExcuseSlot = slot },
                                        onPreviewPhoto = { proof -> previewProof = proof },
                                        onSignOut = onSignOut
                                    )
                                    1 -> StudentHistoryCalendarTab(
                                        attendanceList = attendanceList,
                                        proofsList = proofsList,
                                        notes = notes,
                                        onPreviewPhoto = { proof -> previewProof = proof }
                                    )
                                    2 -> StudentInfoTab(
                                        schoolConfig = schoolConfig,
                                        reminderStates = reminderStates,
                                        onToggleReminder = { slot, enabled ->
                                            viewModel.setReminderEnabled(context, slot, enabled)
                                        },
                                        onSignOut = onSignOut
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom sheet: Choose Camera or Gallery
    if (activePhotoSlot != null && pendingCameraUri == null) {
        val slot = activePhotoSlot!!
        ModalBottomSheet(onDismissRequest = { activePhotoSlot = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Unggah Foto Bukti ${slot.label}",
                    style = MaterialTheme.typography.titleLarge,
                    color = EmeraldPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pilih ambil foto langsung dari kamera atau unggah dari galeri HP. Tanggal dan jam pengiriman dicatat otomatis oleh server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            val uri = ImageUtils.createTempCameraUri(context)
                            pendingCameraUri = uri
                            takePictureLauncher.launch(uri)
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("camera_option_button")
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ambil Foto dengan Kamera")
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("gallery_option_button")
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pilih Foto dari Galeri")
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    // Excuse Reason Dialog
    if (activeExcuseSlot != null) {
        val slot = activeExcuseSlot!!
        ExcuseDialog(
            slot = slot,
            onDismiss = { activeExcuseSlot = null },
            onSubmit = { reason ->
                activeExcuseSlot = null
                viewModel.submitPrayer(
                    studentId = studentId,
                    studentName = studentName,
                    slot = slot,
                    photoBase64 = null,
                    excuseReason = reason,
                    existingTodayAttendance = todayAttendance,
                    existingProof = todayProofsMap[slot.key]
                )
            }
        )
    }

    // Full-Screen Photo Preview
    if (previewProof != null) {
        val p = previewProof!!
        FullScreenPhotoDialog(
            photoBase64 = p.photoBase64,
            title = "${p.prayerLabel} • ${p.studentName}",
            subtitle = "Dikirim: ${DateTimeUtils.formatTimestampFull(p.submittedAt)}",
            onDismiss = { previewProof = null }
        )
    }
}

@Composable
private fun StudentTodayContent(
    studentName: String,
    schoolConfig: SchoolConfig,
    todayKey: String,
    todayAttendance: AttendanceRecord?,
    todayProofsMap: Map<String, PrayerProof>,
    recentNotes: List<TeacherNote>,
    isBusy: Boolean,
    onUploadClick: (PrayerTimeSlot) -> Unit,
    onExcuseClick: (PrayerTimeSlot) -> Unit,
    onPreviewPhoto: (PrayerProof) -> Unit,
    onSignOut: () -> Unit
) {
    val completedCount = PrayerTimeSlot.entries.count { slot ->
        val status = todayAttendance?.statusFor(slot) ?: PrayerStatus.BELUM
        status.isFilled()
    }
    val percentage = (completedCount * 100) / 5

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            // Emerald Gradient Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(EmeraldDark, EmeraldPrimary))
                    )
                    .padding(top = 42.dp, start = 20.dp, end = 20.dp, bottom = 22.dp)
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
                                    imageVector = Icons.Filled.Mosque,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = schoolConfig.schoolName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = GoldContainer
                                )
                                Text(
                                    text = studentName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("student_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Keluar Akun",
                                tint = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = DateTimeUtils.formatIndonesianFullDate(todayKey),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = GoldContainer
                                    )
                                    Text(
                                        text = "Status Hari Ini: $completedCount dari 5 Salat",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = "$percentage%",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = GoldAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { percentage / 100f },
                                color = GoldAccent,
                                trackColor = Color.White.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(RoundedCornerShape(50))
                            )
                        }
                    }
                }
            }
        }

        if (isBusy) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mengirim laporan ke server...", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            Surface(
                color = EmeraldContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.LockClock,
                        contentDescription = null,
                        tint = OnEmeraldContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tanggal dan jam pengiriman dicatat otomatis oleh server. Foto bukti membantu guru mendampingi ibadahmu.",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnEmeraldContainer
                    )
                }
            }
        }

        items(PrayerTimeSlot.entries, key = { it.key }) { slot ->
            val proof = todayProofsMap[slot.key]
            val status = todayAttendance?.statusFor(slot) ?: PrayerStatus.BELUM
            StudentPrayerCard(
                slot = slot,
                schedule = schoolConfig.scheduleFor(slot),
                status = status,
                proof = proof,
                isBusy = isBusy,
                onUploadClick = { onUploadClick(slot) },
                onExcuseClick = { onExcuseClick(slot) },
                onPreviewPhoto = { if (proof != null) onPreviewPhoto(proof) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        if (recentNotes.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text(
                        text = "Catatan Terbaru dari Guru",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    recentNotes.forEach { note ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = GoldContainer.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${DateTimeUtils.formatShortDate(note.dateKey)} • ${note.authorName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldDark,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(text = note.note, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentPrayerCard(
    slot: PrayerTimeSlot,
    schedule: String,
    status: PrayerStatus,
    proof: PrayerProof?,
    isBusy: Boolean,
    onUploadClick: () -> Unit,
    onExcuseClick: () -> Unit,
    onPreviewPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showHistory by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = slot.label,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "$schedule • ${slot.rakaatInfo}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                StatusBadge(status = status)
            }

            if (proof != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!proof.photoBase64.isNullOrBlank()) {
                        ProofPhotoThumbnail(
                            photoBase64 = proof.photoBase64,
                            contentDescription = "Foto bukti ${slot.label}",
                            onClick = onPreviewPhoto,
                            modifier = Modifier.size(76.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dikirim: ${DateTimeUtils.formatTimestampTime(proof.submittedAt)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldPrimary
                        )
                        if (!proof.excuseReason.isNullOrBlank()) {
                            Surface(
                                color = StatusYellowBg,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text(
                                    text = "Keterangan: ${proof.excuseReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (!proof.teacherNote.isNullOrBlank()) {
                            Text(
                                text = "Catatan Guru: ${proof.teacherNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldDark,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        if (proof.revisionHistory.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clickable { showHistory = !showHistory }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Riwayat perubahan (${proof.revisionCount}x) • ${if (showHistory) "Tutup" else "Lihat"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showHistory) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        proof.revisionHistory.forEach { entry ->
                            Text(text = "• $entry", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onUploadClick,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("upload_proof_${slot.key}")
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (proof?.photoBase64 != null) "Kirim Ulang" else "Unggah Foto",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                OutlinedButton(
                    onClick = onExcuseClick,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("excuse_proof_${slot.key}")
                ) {
                    Icon(Icons.AutoMirrored.Filled.EventNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Izin", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun ExcuseDialog(
    slot: PrayerTimeSlot,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val presetReasons = listOf(
        "Sedang Sakit",
        "Dalam Perjalanan (Safar)",
        "Berhalangan Syar'i",
        "Kendala HP / Kamera"
    )
    var selectedPreset by remember { mutableStateOf(presetReasons.first()) }
    var customReason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Keterangan ${slot.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pilih alasan jika tidak dapat melaksanakan salat atau mengunggah foto saat ini:",
                    style = MaterialTheme.typography.bodySmall
                )
                presetReasons.forEach { reason ->
                    FilterChip(
                        selected = selectedPreset == reason,
                        onClick = { selectedPreset = reason },
                        label = { Text(reason) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = customReason,
                    onValueChange = { customReason = it },
                    label = { Text("Keterangan Tambahan (Opsional)") },
                    placeholder = { Text("Tulis alasan singkat untuk guru...") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalReason = if (customReason.isNotBlank()) {
                        "$selectedPreset — ${customReason.trim()}"
                    } else {
                        selectedPreset
                    }
                    onSubmit(finalReason)
                }
            ) {
                Text("Kirim Keterangan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun ErrorStateBox(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(color = StatusRedBg, shape = RoundedCornerShape(16.dp)) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = StatusRed)
                Spacer(modifier = Modifier.width(10.dp))
                Text(text = message, color = StatusRed, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
