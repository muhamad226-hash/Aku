package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AbsensiRepository
import com.example.model.SchoolConfig
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.util.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionViewModel(
    private val repository: AbsensiRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _bootstrapError = MutableStateFlow<String?>(null)
    val bootstrapError: StateFlow<String?> = _bootstrapError.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val userAccountState: StateFlow<UiState<UserAccount?>> = repository.observeUserAccount(currentUserId)
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user account", rootError)
            emit(UiState.Error(friendlyFirestoreMessage(rootError)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val schoolConfig: StateFlow<SchoolConfig> = repository.observeSchoolConfig(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing school config", error)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = SchoolConfig()
        )

    init {
        bootstrap()
    }

    fun bootstrap() {
        viewModelScope.launch {
            _isBusy.value = true
            _bootstrapError.value = null
            repository.ensureUserBootstrap()
                .onFailure { err ->
                    _bootstrapError.value = err.message ?: "Gagal menyiapkan akun."
                }
            _isBusy.value = false
        }
    }

    fun linkStudentByFullName(fullName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _actionMessage.value = null
            repository.linkStudentByFullName(fullName)
                .onSuccess { student ->
                    _actionMessage.value = "Selamat datang, ${student.studentName}!"
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Gagal mencocokkan nama siswa."
                }
            _isBusy.value = false
        }
    }

    fun tryActivateTeacher() {
        viewModelScope.launch {
            _isBusy.value = true
            _actionMessage.value = null
            repository.tryActivateInvitedTeacher()
                .onSuccess {
                    _actionMessage.value = "Akun Guru/Administrator berhasil diaktifkan!"
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Aktivasi guru gagal."
                }
            _isBusy.value = false
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    private companion object {
        const val TAG = "SessionVM"
    }
}
