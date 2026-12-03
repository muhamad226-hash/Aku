package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AbsensiRepository
import com.example.data.GoogleAuthHelper
import com.example.data.PreferencesRepository
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.ui.SessionViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.StudentLinkingScreen
import com.example.ui.common.LoadingScreen
import com.example.ui.student.StudentDashboardScreen
import com.example.ui.student.StudentViewModel
import com.example.ui.teacher.TeacherDashboardHost
import com.example.ui.teacher.TeacherViewModel
import com.example.ui.theme.AbsensiSalatTheme
import com.example.util.NotificationReminderHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationReminderHelper.ensureChannel(this)
        setContent {
            AbsensiSalatTheme {
                AppNavigationRoot()
            }
        }
    }
}

@Composable
fun AppNavigationRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedSessionHost(
                currentUserId = uid,
                currentUserEmail = user.email.orEmpty(),
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedSessionHost(
    currentUserId: String,
    currentUserEmail: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val sessionViewModel: SessionViewModel = viewModel(
        key = "session_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                SessionViewModel(AbsensiRepository(db), currentUserId)
            }
        }
    )

    val accountState by sessionViewModel.userAccountState.collectAsStateWithLifecycle()
    val schoolConfig by sessionViewModel.schoolConfig.collectAsStateWithLifecycle()
    val bootstrapError by sessionViewModel.bootstrapError.collectAsStateWithLifecycle()
    val actionMessage by sessionViewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by sessionViewModel.isBusy.collectAsStateWithLifecycle()

    val doSignOut: () -> Unit = {
        GoogleAuthHelper.signOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = onSignedOut
        )
    }

    when (val state = accountState) {
        UiState.Loading -> LoadingScreen("Menyiapkan sesi Anda...")
        is UiState.Error -> SessionErrorView(
            message = state.message,
            onRetry = { sessionViewModel.bootstrap() },
            onSignOut = doSignOut
        )
        is UiState.Success -> {
            val account: UserAccount? = state.data
            if (account == null) {
                if (!bootstrapError.isNullOrBlank()) {
                    SessionErrorView(
                        message = bootstrapError!!,
                        onRetry = { sessionViewModel.bootstrap() },
                        onSignOut = doSignOut
                    )
                } else {
                    LoadingScreen("Menghubungkan akun...")
                }
            } else if (account.isTeacher()) {
                val teacherViewModel: TeacherViewModel = viewModel(
                    key = "teacher_$currentUserId",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            TeacherViewModel(AbsensiRepository(db), currentUserId)
                        }
                    }
                )
                TeacherDashboardHost(
                    account = account,
                    schoolConfig = schoolConfig,
                    viewModel = teacherViewModel,
                    onSignOut = doSignOut
                )
            } else if (account.linkedStudentId.isNullOrBlank()) {
                StudentLinkingScreen(
                    signedInEmail = currentUserEmail,
                    isBusy = isBusy,
                    feedbackMessage = actionMessage ?: bootstrapError,
                    onLinkStudent = { fullName -> sessionViewModel.linkStudentByFullName(fullName) },
                    onTryTeacherAccess = { sessionViewModel.tryActivateTeacher() },
                    onSignOut = doSignOut
                )
            } else {
                val studentViewModel: StudentViewModel = viewModel(
                    key = "student_$currentUserId",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            StudentViewModel(
                                repository = AbsensiRepository(db),
                                preferencesRepository = PreferencesRepository(app),
                                currentUserId = currentUserId
                            )
                        }
                    }
                )
                StudentDashboardScreen(
                    account = account,
                    schoolConfig = schoolConfig,
                    viewModel = studentViewModel,
                    onSignOut = doSignOut
                )
            }
        }
    }
}

@Composable
private fun SessionErrorView(
    message: String,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Gagal Memuat Akun",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) { Text("Coba Lagi") }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onSignOut) { Text("Keluar Akun") }
    }
}
