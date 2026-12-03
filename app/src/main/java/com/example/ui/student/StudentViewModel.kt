package com.example.ui.student

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AbsensiRepository
import com.example.data.PreferencesRepository
import com.example.model.AttendanceRecord
import com.example.model.PrayerProof
import com.example.model.PrayerTimeSlot
import com.example.model.TeacherNote
import com.example.model.UiState
import com.example.util.NotificationReminderHelper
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

class StudentViewModel(
    private val repository: AbsensiRepository,
    private val preferencesRepository: PreferencesRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeStudentAttendance(currentUserId)
            .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing student attendance", root)
                emit(UiState.Error(friendlyFirestoreMessage(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val proofsState: StateFlow<UiState<List<PrayerProof>>> =
        repository.observeStudentProofs(currentUserId)
            .map<List<PrayerProof>, UiState<List<PrayerProof>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing student proofs", root)
                emit(UiState.Error(friendlyFirestoreMessage(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notesState: StateFlow<List<TeacherNote>> =
        repository.observeStudentNotes(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing student notes", error)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val reminderStates: StateFlow<Map<PrayerTimeSlot, Boolean>> =
        preferencesRepository.reminderStates
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000L),
                PrayerTimeSlot.entries.associateWith { false }
            )

    fun submitPrayer(
        studentId: String,
        studentName: String,
        slot: PrayerTimeSlot,
        photoBase64: String?,
        excuseReason: String?,
        existingTodayAttendance: AttendanceRecord?,
        existingProof: PrayerProof?
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.submitPrayerProof(
                studentId = studentId,
                studentName = studentName,
                slot = slot,
                photoBase64 = photoBase64,
                excuseReason = excuseReason,
                existingTodayAttendance = existingTodayAttendance,
                existingProof = existingProof
            ).onSuccess {
                _feedbackMessage.value = if (excuseReason != null && photoBase64 == null) {
                    "Keterangan ${slot.label} berhasil dikirim untuk ditinjau guru."
                } else {
                    "Foto bukti ${slot.label} berhasil dikirim!"
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "Gagal mengirim absensi."
            }
            _isSubmitting.value = false
        }
    }

    fun setReminderEnabled(context: Context, slot: PrayerTimeSlot, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setReminderEnabled(slot, enabled)
            NotificationReminderHelper.scheduleDailyReminder(context, slot, enabled)
            _feedbackMessage.value = if (enabled) {
                "Pengingat ${slot.label} diaktifkan."
            } else {
                "Pengingat ${slot.label} dimatikan."
            }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    private companion object {
        const val TAG = "StudentVM"
    }
}
