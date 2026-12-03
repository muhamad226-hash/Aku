package com.example.ui.teacher

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AbsensiRepository
import com.example.model.AdminUser
import com.example.model.AttendanceRecord
import com.example.model.PrayerProof
import com.example.model.PrayerTimeSlot
import com.example.model.SchoolConfig
import com.example.model.Student
import com.example.model.TeacherInvite
import com.example.model.TeacherNote
import com.example.model.UiState
import com.example.util.ImportedStudentRow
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

class TeacherViewModel(
    private val repository: AbsensiRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val studentsState: StateFlow<UiState<List<Student>>> =
        repository.observeAllStudents(currentUserId)
            .map<List<Student>, UiState<List<Student>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing students", root)
                emit(UiState.Error(friendlyFirestoreMessage(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAllAttendance(currentUserId)
            .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing all attendance", root)
                emit(UiState.Error(friendlyFirestoreMessage(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val proofsState: StateFlow<UiState<List<PrayerProof>>> =
        repository.observeAllProofs(currentUserId)
            .map<List<PrayerProof>, UiState<List<PrayerProof>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing all proofs", root)
                emit(UiState.Error(friendlyFirestoreMessage(root)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notesState: StateFlow<List<TeacherNote>> =
        repository.observeAllTeacherNotes(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing teacher notes", error)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminUsers: StateFlow<List<AdminUser>> =
        repository.observeAdminUsers(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing admins", error)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val teacherInvites: StateFlow<List<TeacherInvite>> =
        repository.observeTeacherInvites(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing teacher invites", error)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun addStudent(name: String, nisn: String?, className: String = "Kelas 6") {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addStudent(name, nisn, className)
                .onSuccess { _feedbackMessage.value = "Siswa \"$name\" berhasil ditambahkan." }
                .onFailure { _feedbackMessage.value = it.message ?: "Gagal menambahkan siswa." }
            _isBusy.value = false
        }
    }

    fun updateStudent(student: Student, newName: String, newNisn: String?, newClassName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateStudent(student, newName, newNisn, newClassName)
                .onSuccess { _feedbackMessage.value = "Data siswa berhasil diperbarui." }
                .onFailure { _feedbackMessage.value = it.message ?: "Gagal memperbarui data siswa." }
            _isBusy.value = false
        }
    }

    fun toggleStudentActive(student: Student, active: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.toggleStudentActive(student, active)
                .onSuccess {
                    _feedbackMessage.value = if (active) {
                        "${student.studentName} diaktifkan kembali."
                    } else {
                        "${student.studentName} dinonaktifkan."
                    }
                }
                .onFailure { _feedbackMessage.value = it.message ?: "Gagal mengubah status siswa." }
            _isBusy.value = false
        }
    }

    fun unlinkStudentAccount(student: Student) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.unlinkStudentAccount(student)
                .onSuccess { _feedbackMessage.value = "Tautan akun ${student.studentName} berhasil direset." }
                .onFailure { _feedbackMessage.value = it.message ?: "Gagal mereset tautan akun." }
            _isBusy.value = false
        }
    }

    fun deleteStudent(student: Student) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteStudent(student)
                .onSuccess { _feedbackMessage.value = "Data ${student.studentName} telah dihapus." }
                .onFailure { _feedbackMessage.value = it.message ?: "Gagal menghapus siswa." }
            _isBusy.value = false
        }
    }

    fun importStudents(rows: List<ImportedStudentRow>, existingStudents: List<Student>) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.importStudentsBatch(rows, existingStudents)
                .onSuccess { count ->
                    _feedbackMessage.value = if (count > 0) {
                        "$count siswa baru berhasil diimpor."
                    } else {
                        "Semua siswa dalam file sudah terdaftar."
                    }
                }
                .onFailure { _feedbackMessage.value = it.message ?: "Gagal mengimpor data Excel." }
            _isBusy.value = false
        }
    }

    fun verifyProof(
        proof: PrayerProof,
        attendanceForDay: AttendanceRecord?,
        approved: Boolean,
        note: String?,
        verifierName: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.verifyPrayerProof(proof, attendanceForDay, approved, note, verifierName)
                .onSuccess {
                    _feedbackMessage.value = if (approved) {
                        "${proof.prayerLabel} untuk ${proof.studentName} diverifikasi."
                    } else {
                        "${proof.prayerLabel} ditandai perlu perbaikan."
                    }
                }
                .onFailure { _feedbackMessage.value = it.message ?: "Gagal memverifikasi." }
            _isBusy.value = false
        }
    }

    fun addTeacherNote(
        student: Student,
        dateKey: String,
        prayerSlot: PrayerTimeSlot?,
        noteText: String,
        authorName: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addTeacherNote(student, dateKey, prayerSlot, noteText, authorName)
                .onSuccess { _feedbackMessage.value = "Catatan guru tersimpan." }
                .onFailure { _feedbackMessage.value = it.message ?: "Gagal menyimpan catatan." }
            _isBusy.value = false
        }
    }

    fun saveSchoolConfig(config: SchoolConfig) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveSchoolConfig(config)
                .onSuccess { _feedbackMessage.value = "Profil sekolah & jadwal salat berhasil diperbarui." }
                .onFailure { _feedbackMessage.value = it.message ?: "Gagal menyimpan pengaturan sekolah." }
            _isBusy.value = false
        }
    }

    fun inviteTeacherEmail(email: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.inviteTeacherEmail(email)
                .onSuccess { _feedbackMessage.value = "Email $email didaftarkan sebagai guru/admin." }
                .onFailure { _feedbackMessage.value = it.message ?: "Gagal menambahkan undangan guru." }
            _isBusy.value = false
        }
    }

    fun removeTeacherInvite(email: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.removeTeacherInvite(email)
                .onSuccess { _feedbackMessage.value = "Undangan $email dihapus." }
                .onFailure { _feedbackMessage.value = it.message ?: "Gagal menghapus undangan." }
            _isBusy.value = false
        }
    }

    fun showFeedback(msg: String) {
        _feedbackMessage.value = msg
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    private companion object {
        const val TAG = "TeacherVM"
    }
}
