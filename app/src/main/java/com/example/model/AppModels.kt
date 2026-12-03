package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PrayerTimeSlot(
    val key: String,
    val label: String,
    val defaultSchedule: String,
    val rakaatInfo: String
) {
    SUBUH("subuh", "Salat Subuh", "04:15 - 05:30 WIB", "2 Rakaat"),
    ZUHUR("zuhur", "Salat Zuhur", "11:45 - 14:45 WIB", "4 Rakaat"),
    ASAR("asar", "Salat Asar", "15:00 - 17:30 WIB", "4 Rakaat"),
    MAGRIB("magrib", "Salat Magrib", "17:45 - 18:50 WIB", "3 Rakaat"),
    ISYA("isya", "Salat Isya", "19:00 - 23:59 WIB", "4 Rakaat");

    companion object {
        fun fromKey(raw: String?): PrayerTimeSlot =
            entries.firstOrNull { it.key == raw } ?: SUBUH
    }
}

enum class PrayerStatus(val raw: String, val label: String) {
    BELUM("belum", "Belum Mengisi"),
    MENUNGGU("menunggu", "Menunggu Verifikasi"),
    TERVERIFIKASI("terverifikasi", "Sudah Diverifikasi"),
    DITOLAK("ditolak", "Perlu Perbaikan"),
    IZIN("izin", "Izin / Berhalangan");

    fun isFilled(): Boolean = this != BELUM && this != DITOLAK

    companion object {
        fun fromRaw(raw: String?): PrayerStatus =
            entries.firstOrNull { it.raw == raw } ?: BELUM
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "student",
    val linkedStudentId: String? = null,
    val linkedStudentName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isTeacher(): Boolean = role == "teacher"
}

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val studentName: String = "",
    val normalizedName: String = "",
    val nisn: String? = null,
    val className: String = "Kelas 6",
    val active: Boolean = true,
    val linkedUserId: String? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudentLookup(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val active: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val dateKey: String = "",
    val subuhStatus: String = PrayerStatus.BELUM.raw,
    val zuhurStatus: String = PrayerStatus.BELUM.raw,
    val asarStatus: String = PrayerStatus.BELUM.raw,
    val magribStatus: String = PrayerStatus.BELUM.raw,
    val isyaStatus: String = PrayerStatus.BELUM.raw,
    val completedCount: Long = 0L,
    val verifiedCount: Long = 0L,
    val percentage: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusFor(slot: PrayerTimeSlot): PrayerStatus = when (slot) {
        PrayerTimeSlot.SUBUH -> PrayerStatus.fromRaw(subuhStatus)
        PrayerTimeSlot.ZUHUR -> PrayerStatus.fromRaw(zuhurStatus)
        PrayerTimeSlot.ASAR -> PrayerStatus.fromRaw(asarStatus)
        PrayerTimeSlot.MAGRIB -> PrayerStatus.fromRaw(magribStatus)
        PrayerTimeSlot.ISYA -> PrayerStatus.fromRaw(isyaStatus)
    }
}

@Keep
@IgnoreExtraProperties
data class PrayerProof(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val dateKey: String = "",
    val prayerKey: String = PrayerTimeSlot.SUBUH.key,
    val prayerLabel: String = PrayerTimeSlot.SUBUH.label,
    val submissionType: String = "hadir",
    val excuseReason: String? = null,
    val photoBase64: String? = null,
    val photoUrl: String? = null,
    val verificationStatus: String = PrayerStatus.MENUNGGU.raw,
    val teacherNote: String? = null,
    val verifiedBy: String? = null,
    val verifiedAt: Timestamp? = null,
    val revisionCount: Long = 1L,
    val revisionHistory: List<String> = emptyList(),
    @ServerTimestamp val submittedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeacherNote(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentUserId: String = "",
    val dateKey: String = "",
    val prayerKey: String? = null,
    val note: String = "",
    val status: String = "catatan",
    val authorId: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeacherInvite(
    @DocumentId val id: String = "",
    val email: String = "",
    val invitedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SchoolConfig(
    @DocumentId val id: String = "",
    val schoolName: String = "SDN Plosogede 1",
    val npsn: String = "20307512",
    val address: String = "Desa Plosogede, Kec. Ngluwar, Kab. Magelang, Jawa Tengah",
    val principalName: String = "Kepala Sekolah SDN Plosogede 1",
    val teacherName: String = "Guru Kelas 6",
    val academicYear: String = "2026/2027",
    val semester: String = "Ganjil",
    val subuhTime: String = "04:15 - 05:30 WIB",
    val zuhurTime: String = "11:45 - 14:45 WIB",
    val asarTime: String = "15:00 - 17:30 WIB",
    val magribTime: String = "17:45 - 18:50 WIB",
    val isyaTime: String = "19:00 - 23:59 WIB",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun scheduleFor(slot: PrayerTimeSlot): String = when (slot) {
        PrayerTimeSlot.SUBUH -> subuhTime
        PrayerTimeSlot.ZUHUR -> zuhurTime
        PrayerTimeSlot.ASAR -> asarTime
        PrayerTimeSlot.MAGRIB -> magribTime
        PrayerTimeSlot.ISYA -> isyaTime
    }
}
