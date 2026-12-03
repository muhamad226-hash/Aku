package com.example.ui.teacher

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.SchoolConfig
import com.example.model.Student
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.common.LoadingScreen
import com.example.ui.theme.CreamBackground

@Composable
fun TeacherDashboardHost(
    account: UserAccount,
    schoolConfig: SchoolConfig,
    viewModel: TeacherViewModel,
    onSignOut: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val proofsState by viewModel.proofsState.collectAsStateWithLifecycle()
    val notes by viewModel.notesState.collectAsStateWithLifecycle()
    val adminUsers by viewModel.adminUsers.collectAsStateWithLifecycle()
    val teacherInvites by viewModel.teacherInvites.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedStudentId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(feedback) {
        if (!feedback.isNullOrBlank()) {
            snackbarHostState.showSnackbar(feedback!!)
            viewModel.clearFeedback()
        }
    }

    val students = (studentsState as? UiState.Success)?.data ?: emptyList()
    val allAttendance = (attendanceState as? UiState.Success)?.data ?: emptyList()
    val allProofs = (proofsState as? UiState.Success)?.data ?: emptyList()

    val selectedStudent: Student? = remember(students, selectedStudentId) {
        selectedStudentId?.let { id -> students.firstOrNull { it.id == id } }
    }

    if (selectedStudent != null) {
        BackHandler { selectedStudentId = null }
        StudentDetailScreen(
            student = selectedStudent,
            schoolConfig = schoolConfig,
            verifierName = account.displayName.ifBlank { "Guru Kelas 6" },
            allAttendance = allAttendance.filter { it.studentId == selectedStudent.id },
            allProofs = allProofs.filter { it.studentId == selectedStudent.id },
            studentNotes = notes.filter { it.studentId == selectedStudent.id },
            isBusy = isBusy,
            snackbarHostState = snackbarHostState,
            onVerifyProof = { proof, att, approved, note ->
                viewModel.verifyProof(proof, att, approved, note, account.displayName.ifBlank { "Guru Kelas 6" })
            },
            onAddNote = { dateKey, slot, noteText ->
                viewModel.addTeacherNote(selectedStudent, dateKey, slot, noteText, account.displayName.ifBlank { "Guru Kelas 6" })
            },
            onShowFeedback = { viewModel.showFeedback(it) },
            onBack = { selectedStudentId = null }
        )
        return
    }

    val navItems = listOf(
        Triple(0, "Pemantauan", Icons.Filled.Dashboard),
        Triple(1, "Data Siswa", Icons.Filled.Groups),
        Triple(2, "Rekap", Icons.Filled.Assessment),
        Triple(3, "Pengaturan", Icons.Filled.Settings)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 760.dp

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
                    Box(
                        modifier = Modifier
                            .widthIn(max = 1040.dp)
                            .fillMaxSize()
                    ) {
                        if (studentsState is UiState.Loading) {
                            LoadingScreen("Memuat data kelas 6 SDN Plosogede 1...")
                        } else {
                            when (selectedTab) {
                                0 -> TeacherMonitoringTab(
                                    account = account,
                                    schoolConfig = schoolConfig,
                                    students = students,
                                    allAttendance = allAttendance,
                                    allProofs = allProofs,
                                    onSelectStudent = { selectedStudentId = it.id },
                                    onSignOut = onSignOut
                                )
                                1 -> StudentManagementTab(
                                    students = students,
                                    isBusy = isBusy,
                                    onAddStudent = viewModel::addStudent,
                                    onUpdateStudent = viewModel::updateStudent,
                                    onToggleActive = viewModel::toggleStudentActive,
                                    onUnlinkAccount = viewModel::unlinkStudentAccount,
                                    onDeleteStudent = viewModel::deleteStudent,
                                    onImportStudents = { rows -> viewModel.importStudents(rows, students) },
                                    onShowFeedback = viewModel::showFeedback
                                )
                                2 -> TeacherReportsTab(
                                    schoolConfig = schoolConfig,
                                    students = students,
                                    allAttendance = allAttendance,
                                    onShowFeedback = viewModel::showFeedback
                                )
                                3 -> TeacherSettingsTab(
                                    account = account,
                                    schoolConfig = schoolConfig,
                                    adminUsers = adminUsers,
                                    teacherInvites = teacherInvites,
                                    isBusy = isBusy,
                                    onSaveSchoolConfig = viewModel::saveSchoolConfig,
                                    onInviteTeacher = viewModel::inviteTeacherEmail,
                                    onRemoveInvite = viewModel::removeTeacherInvite,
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
