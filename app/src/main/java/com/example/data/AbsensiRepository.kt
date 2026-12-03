package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AdminUser
import com.example.model.AttendanceRecord
import com.example.model.PrayerProof
import com.example.model.PrayerStatus
import com.example.model.PrayerTimeSlot
import com.example.model.SchoolConfig
import com.example.model.Student
import com.example.model.StudentLookup
import com.example.model.TeacherInvite
import com.example.model.TeacherNote
import com.example.model.UserAccount
import com.example.util.DateTimeUtils
import com.example.util.ImportedStudentRow
import com.example.util.OperationType
import com.example.util.friendlyFirestoreMessage
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AbsensiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "muhamad226@guru.sd.belajar.id"
        const val DEFAULT_SCHOOL_CONFIG_ID = "sdn_plosogede_1"
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- USER BOOTSTRAP & ROLE ---

    suspend fun ensureUserBootstrap(): Result<UserAccount> {
        val current = auth.currentUser
            ?: return Result.failure(IllegalStateException("Pengguna belum masuk."))
        val uid = current.uid
        val email = current.email.orEmpty()
        val displayName = current.displayName?.takeIf { it.isNotBlank() }
            ?: email.substringBefore('@').ifBlank { "Pengguna" }
        val userDocPath = "users/$uid"

        return try {
            val userRef = db.collection("users").document(uid)
            val existingSnap = userRef.get().await()
            val isBootstrapped = current.isEmailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

            if (existingSnap.exists()) {
                val account = existingSnap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserAccount(userId = uid, email = email, displayName = displayName)
                if (isBootstrapped && account.role != "teacher") {
                    ensureAdminRecord(uid, email, displayName)
                    userRef.update(
                        mapOf(
                            "role" to "teacher",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    return Result.success(account.copy(role = "teacher"))
                }
                return Result.success(account)
            }

            val isInvited = if (current.isEmailVerified && email.isNotBlank()) {
                runCatching {
                    db.collection("teacher_invites").document(email.lowercase()).get().await().exists()
                }.getOrDefault(false)
            } else {
                false
            }

            val assignedRole = if (isBootstrapped || isInvited) {
                ensureAdminRecord(uid, email, displayName)
                "teacher"
            } else {
                "student"
            }

            val payload = mapOf(
                "userId" to uid,
                "email" to email.take(150),
                "displayName" to displayName.take(100),
                "role" to assignedRole,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userRef.set(payload).await()

            if (assignedRole == "teacher") {
                ensureDefaultSchoolConfig(uid, displayName)
            }

            val fresh = userRef.get().await()
                .toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserAccount(userId = uid, email = email, displayName = displayName, role = assignedRole)
            Result.success(fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDocPath)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    private suspend fun ensureAdminRecord(uid: String, email: String, displayName: String) {
        val adminRef = db.collection("admins").document(uid)
        val snap = runCatching { adminRef.get().await() }.getOrNull()
        if (snap == null || !snap.exists()) {
            adminRef.set(
                mapOf(
                    "uid" to uid,
                    "email" to email.take(150),
                    "displayName" to displayName.take(100),
                    "addedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private suspend fun ensureDefaultSchoolConfig(uid: String, teacherName: String) {
        val ref = db.collection("school_config").document(DEFAULT_SCHOOL_CONFIG_ID)
        val snap = runCatching { ref.get().await() }.getOrNull()
        if (snap == null || !snap.exists()) {
            val defaults = SchoolConfig(teacherName = teacherName)
            ref.set(
                mapOf(
                    "schoolName" to defaults.schoolName,
                    "npsn" to defaults.npsn,
                    "address" to defaults.address,
                    "principalName" to defaults.principalName,
                    "teacherName" to defaults.teacherName,
                    "academicYear" to defaults.academicYear,
                    "semester" to defaults.semester,
                    "subuhTime" to defaults.subuhTime,
                    "zuhurTime" to defaults.zuhurTime,
                    "asarTime" to defaults.asarTime,
                    "magribTime" to defaults.magribTime,
                    "isyaTime" to defaults.isyaTime,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun tryActivateInvitedTeacher(): Result<Unit> {
        val current = auth.currentUser
            ?: return Result.failure(IllegalStateException("Pengguna belum masuk."))
        val uid = current.uid
        val email = current.email?.lowercase().orEmpty()
        if (!current.isEmailVerified || email.isBlank()) {
            return Result.failure(IllegalStateException("Email Google Anda belum terverifikasi."))
        }
        return try {
            val isBootstrapped = email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
            val isInvited = isBootstrapped || db.collection("teacher_invites").document(email).get().await().exists()
            if (!isInvited) {
                return Result.failure(IllegalStateException("Email $email belum terdaftar sebagai guru/administrator."))
            }
            val displayName = current.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore('@')
            ensureAdminRecord(uid, email, displayName)
            db.collection("users").document(uid).update(
                mapOf(
                    "role" to "teacher",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            ensureDefaultSchoolConfig(uid, displayName)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admins/$uid")
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    fun observeUserAccount(uid: String): Flow<UserAccount?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun linkStudentByFullName(fullNameInput: String): Result<Student> {
        val trimmed = fullNameInput.trim().replace(Regex("\\s+"), " ")
        if (trimmed.length < 2) {
            return Result.failure(IllegalArgumentException("Masukkan nama lengkap siswa terlebih dahulu."))
        }
        val uid = requireUserId()
        val slug = DateTimeUtils.studentNameSlug(trimmed)
        val lookupPath = "student_lookup/$slug"
        return try {
            val lookupSnap = db.collection("student_lookup").document(slug).get().await()
            if (!lookupSnap.exists()) {
                return Result.failure(
                    IllegalStateException("Nama \"$trimmed\" tidak ditemukan di daftar siswa kelas 6 SDN Plosogede 1. Periksa ejaan atau hubungi guru kelas.")
                )
            }
            val lookup = lookupSnap.toObject(StudentLookup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Data siswa tidak valid."))
            if (!lookup.active) {
                return Result.failure(IllegalStateException("Status siswa \"${lookup.studentName}\" sedang dinonaktifkan oleh guru."))
            }

            val studentRef = db.collection("students").document(lookup.studentId)
            try {
                studentRef.update(
                    mapOf(
                        "linkedUserId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, studentRef.path)
                return Result.failure(
                    IllegalStateException("Nama siswa \"${lookup.studentName}\" sudah tertaut ke akun Google lain. Hubungi guru kelas jika perlu mereset tautan akun.")
                )
            }

            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to lookup.studentName.take(100),
                    "linkedStudentId" to lookup.studentId,
                    "linkedStudentName" to lookup.studentName.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val student = studentRef.get().await()
                .toObject(Student::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: Student(id = lookup.studentId, studentName = lookup.studentName, linkedUserId = uid)
            Result.success(student)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, lookupPath)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    // --- SCHOOL CONFIG ---

    fun observeSchoolConfig(uid: String): Flow<SchoolConfig> = flow {
        val path = "school_config/$DEFAULT_SCHOOL_CONFIG_ID"
        emitAll(
            db.collection("school_config").document(DEFAULT_SCHOOL_CONFIG_ID)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(SchoolConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: SchoolConfig()
                    } else {
                        SchoolConfig()
                    }
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun saveSchoolConfig(config: SchoolConfig): Result<Unit> {
        val path = "school_config/$DEFAULT_SCHOOL_CONFIG_ID"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "schoolName" to config.schoolName.trim().take(120),
                "npsn" to config.npsn.trim().take(30),
                "address" to config.address.trim().take(250),
                "principalName" to config.principalName.trim().take(100),
                "teacherName" to config.teacherName.trim().take(100),
                "academicYear" to config.academicYear.trim().take(30),
                "semester" to config.semester.trim().take(30),
                "subuhTime" to config.subuhTime.trim().take(20),
                "zuhurTime" to config.zuhurTime.trim().take(20),
                "asarTime" to config.asarTime.trim().take(20),
                "magribTime" to config.magribTime.trim().take(20),
                "isyaTime" to config.isyaTime.trim().take(20),
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("school_config").document(DEFAULT_SCHOOL_CONFIG_ID).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    // --- STUDENT QUERIES & SUBMISSIONS ---

    fun observeStudentAttendance(uid: String): Flow<List<AttendanceRecord>> = flow {
        val path = "attendance"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateKey }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeStudentProofs(uid: String): Flow<List<PrayerProof>> = flow {
        val path = "prayer_proofs"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PrayerProof::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeStudentNotes(uid: String): Flow<List<TeacherNote>> = flow {
        val path = "teacher_notes"
        emitAll(
            db.collection(path)
                .whereEqualTo("studentUserId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TeacherNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun submitPrayerProof(
        studentId: String,
        studentName: String,
        slot: PrayerTimeSlot,
        photoBase64: String?,
        excuseReason: String?,
        existingTodayAttendance: AttendanceRecord?,
        existingProof: PrayerProof?
    ): Result<Unit> {
        val dateKey = DateTimeUtils.todayKey()
        val proofId = "${studentId}_${dateKey}_${slot.key}"
        val attendanceId = "${studentId}_${dateKey}"
        val proofPath = "prayer_proofs/$proofId"

        return try {
            val uid = requireUserId()
            val isExcuse = !excuseReason.isNullOrBlank() && photoBase64.isNullOrBlank()
            val submissionType = if (isExcuse) "izin" else "hadir"
            val newStatus = if (isExcuse) PrayerStatus.IZIN else PrayerStatus.MENUNGGU

            val proofRef = db.collection("prayer_proofs").document(proofId)
            val stamp = DateTimeUtils.nowRevisionStamp()

            if (existingProof == null) {
                val actionDesc = if (isExcuse) {
                    "$stamp • Mengajukan keterangan izin: ${excuseReason.orEmpty().take(80)}"
                } else {
                    "$stamp • Mengunggah foto bukti ${slot.label}"
                }
                val createMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "studentId" to studentId,
                    "studentName" to studentName.take(100),
                    "dateKey" to dateKey,
                    "prayerKey" to slot.key,
                    "prayerLabel" to slot.label,
                    "submissionType" to submissionType,
                    "verificationStatus" to PrayerStatus.MENUNGGU.raw,
                    "revisionCount" to 1L,
                    "revisionHistory" to listOf(actionDesc),
                    "submittedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoBase64.isNullOrBlank()) createMap["photoBase64"] = photoBase64
                if (!excuseReason.isNullOrBlank()) createMap["excuseReason"] = excuseReason.trim().take(300)
                proofRef.set(createMap).await()
            } else {
                val nextRev = (existingProof.revisionCount + 1L).coerceAtMost(100L)
                val actionDesc = if (isExcuse) {
                    "$stamp • Pembaruan izin (revisi #$nextRev): ${excuseReason.orEmpty().take(70)}"
                } else {
                    "$stamp • Kirim ulang foto bukti (revisi #$nextRev)"
                }
                val updatedHistory = (existingProof.revisionHistory + actionDesc).takeLast(20)
                val updateMap = mutableMapOf<String, Any>(
                    "submissionType" to submissionType,
                    "verificationStatus" to PrayerStatus.MENUNGGU.raw,
                    "revisionCount" to nextRev,
                    "revisionHistory" to updatedHistory,
                    "submittedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoBase64.isNullOrBlank()) {
                    updateMap["photoBase64"] = photoBase64
                } else if (existingProof.photoBase64 != null) {
                    updateMap["photoBase64"] = FieldValue.delete()
                }
                if (!excuseReason.isNullOrBlank()) {
                    updateMap["excuseReason"] = excuseReason.trim().take(300)
                } else if (existingProof.excuseReason != null) {
                    updateMap["excuseReason"] = FieldValue.delete()
                }
                proofRef.update(updateMap).await()
            }

            // Synchronize daily attendance document
            val subuh = if (slot == PrayerTimeSlot.SUBUH) newStatus else PrayerStatus.fromRaw(existingTodayAttendance?.subuhStatus)
            val zuhur = if (slot == PrayerTimeSlot.ZUHUR) newStatus else PrayerStatus.fromRaw(existingTodayAttendance?.zuhurStatus)
            val asar = if (slot == PrayerTimeSlot.ASAR) newStatus else PrayerStatus.fromRaw(existingTodayAttendance?.asarStatus)
            val magrib = if (slot == PrayerTimeSlot.MAGRIB) newStatus else PrayerStatus.fromRaw(existingTodayAttendance?.magribStatus)
            val isya = if (slot == PrayerTimeSlot.ISYA) newStatus else PrayerStatus.fromRaw(existingTodayAttendance?.isyaStatus)

            val allStatuses = listOf(subuh, zuhur, asar, magrib, isya)
            val completedCount = allStatuses.count { it.isFilled() }.toLong()
            val verifiedCount = existingTodayAttendance?.verifiedCount ?: 0L
            val percentage = (completedCount * 100L) / 5L

            val attRef = db.collection("attendance").document(attendanceId)
            if (existingTodayAttendance == null) {
                attRef.set(
                    mapOf(
                        "userId" to uid,
                        "studentId" to studentId,
                        "studentName" to studentName.take(100),
                        "dateKey" to dateKey,
                        "subuhStatus" to subuh.raw,
                        "zuhurStatus" to zuhur.raw,
                        "asarStatus" to asar.raw,
                        "magribStatus" to magrib.raw,
                        "isyaStatus" to isya.raw,
                        "completedCount" to completedCount,
                        "verifiedCount" to 0L,
                        "percentage" to percentage,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                attRef.update(
                    mapOf(
                        "studentName" to studentName.take(100),
                        "${slot.key}Status" to newStatus.raw,
                        "completedCount" to completedCount,
                        "percentage" to percentage,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, proofPath)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    // --- TEACHER / ADMIN OBSERVATION ---

    fun observeAllStudents(uid: String): Flow<List<Student>> = flow {
        val path = "students"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Student::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.studentName.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAllAttendance(uid: String): Flow<List<AttendanceRecord>> = flow {
        val path = "attendance"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAllProofs(uid: String): Flow<List<PrayerProof>> = flow {
        val path = "prayer_proofs"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PrayerProof::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAllTeacherNotes(uid: String): Flow<List<TeacherNote>> = flow {
        val path = "teacher_notes"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TeacherNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAdminUsers(uid: String): Flow<List<AdminUser>> = flow {
        val path = "admins"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap -> snap.toObjects(AdminUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeTeacherInvites(uid: String): Flow<List<TeacherInvite>> = flow {
        val path = "teacher_invites"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap -> snap.toObjects(TeacherInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    // --- TEACHER STUDENT MANAGEMENT ---

    suspend fun addStudent(name: String, nisn: String?, className: String = "Kelas 6"): Result<Unit> {
        val cleanName = name.trim().replace(Regex("\\s+"), " ")
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Nama siswa minimal 2 karakter."))
        }
        val normalized = DateTimeUtils.normalizeStudentName(cleanName)
        val slug = DateTimeUtils.studentNameSlug(cleanName)
        val studentId = "stu_${System.currentTimeMillis()}_${(100..999).random()}"
        val path = "students/$studentId"
        return try {
            val uid = requireUserId()
            val existingLookup = db.collection("student_lookup").document(slug).get().await()
            if (existingLookup.exists()) {
                return Result.failure(IllegalStateException("Siswa bernama \"$cleanName\" sudah terdaftar."))
            }
            val batch = db.batch()
            val studentPayload = mutableMapOf<String, Any>(
                "studentName" to cleanName.take(100),
                "normalizedName" to normalized.take(100),
                "className" to className.trim().ifBlank { "Kelas 6" }.take(30),
                "active" to true,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!nisn.isNullOrBlank()) studentPayload["nisn"] = nisn.trim().take(30)
            batch.set(db.collection("students").document(studentId), studentPayload)

            val lookupPayload = mapOf(
                "studentId" to studentId,
                "studentName" to cleanName.take(100),
                "active" to true,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(db.collection("student_lookup").document(slug), lookupPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    suspend fun updateStudent(
        student: Student,
        newName: String,
        newNisn: String?,
        newClassName: String
    ): Result<Unit> {
        val cleanName = newName.trim().replace(Regex("\\s+"), " ")
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Nama siswa minimal 2 karakter."))
        }
        val oldSlug = DateTimeUtils.studentNameSlug(student.studentName)
        val newSlug = DateTimeUtils.studentNameSlug(cleanName)
        val newNormalized = DateTimeUtils.normalizeStudentName(cleanName)
        val path = "students/${student.id}"
        return try {
            val uid = requireUserId()
            if (oldSlug != newSlug) {
                val conflict = db.collection("student_lookup").document(newSlug).get().await()
                if (conflict.exists()) {
                    return Result.failure(IllegalStateException("Siswa bernama \"$cleanName\" sudah terdaftar."))
                }
            }

            val batch = db.batch()
            val updateMap = mutableMapOf<String, Any>(
                "studentName" to cleanName.take(100),
                "normalizedName" to newNormalized.take(100),
                "className" to newClassName.trim().ifBlank { "Kelas 6" }.take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!newNisn.isNullOrBlank()) {
                updateMap["nisn"] = newNisn.trim().take(30)
            } else if (student.nisn != null) {
                updateMap["nisn"] = FieldValue.delete()
            }
            batch.update(db.collection("students").document(student.id), updateMap)

            if (oldSlug != newSlug) {
                batch.delete(db.collection("student_lookup").document(oldSlug))
                batch.set(
                    db.collection("student_lookup").document(newSlug),
                    mapOf(
                        "studentId" to student.id,
                        "studentName" to cleanName.take(100),
                        "active" to student.active,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    db.collection("student_lookup").document(newSlug),
                    mapOf(
                        "studentName" to cleanName.take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    suspend fun toggleStudentActive(student: Student, active: Boolean): Result<Unit> {
        val slug = DateTimeUtils.studentNameSlug(student.studentName)
        val path = "students/${student.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("students").document(student.id),
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            )
            val lookupRef = db.collection("student_lookup").document(slug)
            if (lookupRef.get().await().exists()) {
                batch.update(
                    lookupRef,
                    mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    suspend fun unlinkStudentAccount(student: Student): Result<Unit> {
        val path = "students/${student.id}"
        return try {
            requireUserId()
            db.collection("students").document(student.id).update(
                mapOf(
                    "linkedUserId" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    suspend fun deleteStudent(student: Student): Result<Unit> {
        val slug = DateTimeUtils.studentNameSlug(student.studentName)
        val path = "students/${student.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("students").document(student.id))
            batch.delete(db.collection("student_lookup").document(slug))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    suspend fun importStudentsBatch(
        rows: List<ImportedStudentRow>,
        existingStudents: List<Student>
    ): Result<Int> {
        val existingSlugs = existingStudents.map { DateTimeUtils.studentNameSlug(it.studentName) }.toMutableSet()
        return try {
            val uid = requireUserId()
            val newRows = rows.filter { row ->
                val slug = DateTimeUtils.studentNameSlug(row.name)
                slug.isNotBlank() && existingSlugs.add(slug)
            }
            if (newRows.isEmpty()) return Result.success(0)

            var importedCount = 0
            newRows.chunked(200).forEachIndexed { chunkIdx, chunk ->
                val batch = db.batch()
                chunk.forEachIndexed { idx, row ->
                    val studentId = "stu_${System.currentTimeMillis()}_${chunkIdx}_${idx}"
                    val slug = DateTimeUtils.studentNameSlug(row.name)
                    val normalized = DateTimeUtils.normalizeStudentName(row.name)
                    val studentPayload = mutableMapOf<String, Any>(
                        "studentName" to row.name.take(100),
                        "normalizedName" to normalized.take(100),
                        "className" to row.className.take(30),
                        "active" to true,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!row.nisn.isNullOrBlank()) studentPayload["nisn"] = row.nisn.take(30)
                    batch.set(db.collection("students").document(studentId), studentPayload)
                    batch.set(
                        db.collection("student_lookup").document(slug),
                        mapOf(
                            "studentId" to studentId,
                            "studentName" to row.name.take(100),
                            "active" to true,
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    importedCount++
                }
                batch.commit().await()
            }
            Result.success(importedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "students")
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    // --- TEACHER VERIFICATION & NOTES ---

    suspend fun verifyPrayerProof(
        proof: PrayerProof,
        attendanceForDay: AttendanceRecord?,
        approved: Boolean,
        teacherNote: String?,
        verifierName: String
    ): Result<Unit> {
        val path = "prayer_proofs/${proof.id}"
        return try {
            val uid = requireUserId()
            val newStatus = if (approved) PrayerStatus.TERVERIFIKASI else PrayerStatus.DITOLAK
            val cleanNote = teacherNote?.trim()?.take(500)

            val proofUpdate = mutableMapOf<String, Any>(
                "verificationStatus" to newStatus.raw,
                "verifiedBy" to verifierName.take(128),
                "verifiedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!cleanNote.isNullOrBlank()) {
                proofUpdate["teacherNote"] = cleanNote
            }
            db.collection("prayer_proofs").document(proof.id).update(proofUpdate).await()

            val slot = PrayerTimeSlot.fromKey(proof.prayerKey)
            val attId = "${proof.studentId}_${proof.dateKey}"
            if (attendanceForDay != null) {
                val subuh = if (slot == PrayerTimeSlot.SUBUH) newStatus else PrayerStatus.fromRaw(attendanceForDay.subuhStatus)
                val zuhur = if (slot == PrayerTimeSlot.ZUHUR) newStatus else PrayerStatus.fromRaw(attendanceForDay.zuhurStatus)
                val asar = if (slot == PrayerTimeSlot.ASAR) newStatus else PrayerStatus.fromRaw(attendanceForDay.asarStatus)
                val magrib = if (slot == PrayerTimeSlot.MAGRIB) newStatus else PrayerStatus.fromRaw(attendanceForDay.magribStatus)
                val isya = if (slot == PrayerTimeSlot.ISYA) newStatus else PrayerStatus.fromRaw(attendanceForDay.isyaStatus)

                val all = listOf(subuh, zuhur, asar, magrib, isya)
                val completedCount = all.count { it.isFilled() }.toLong()
                val verifiedCount = all.count { it == PrayerStatus.TERVERIFIKASI }.toLong()
                val percentage = (completedCount * 100L) / 5L

                db.collection("attendance").document(attId).update(
                    mapOf(
                        "${slot.key}Status" to newStatus.raw,
                        "completedCount" to completedCount,
                        "verifiedCount" to verifiedCount,
                        "percentage" to percentage,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (!cleanNote.isNullOrBlank()) {
                val noteId = "note_${System.currentTimeMillis()}_${(100..999).random()}"
                db.collection("teacher_notes").document(noteId).set(
                    mapOf(
                        "studentId" to proof.studentId,
                        "studentName" to proof.studentName.take(100),
                        "studentUserId" to proof.userId,
                        "dateKey" to proof.dateKey,
                        "prayerKey" to slot.key,
                        "note" to cleanNote,
                        "status" to if (approved) "terverifikasi" else "perlu_perbaikan",
                        "authorId" to uid,
                        "authorName" to verifierName.take(100),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    suspend fun addTeacherNote(
        student: Student,
        dateKey: String,
        prayerSlot: PrayerTimeSlot?,
        noteText: String,
        authorName: String
    ): Result<Unit> {
        val clean = noteText.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Catatan tidak boleh kosong."))
        val noteId = "note_${System.currentTimeMillis()}_${(100..999).random()}"
        val path = "teacher_notes/$noteId"
        return try {
            val uid = requireUserId()
            val payload = mutableMapOf<String, Any>(
                "studentId" to student.id,
                "studentName" to student.studentName.take(100),
                "studentUserId" to (student.linkedUserId ?: ""),
                "dateKey" to dateKey,
                "note" to clean.take(500),
                "status" to "catatan",
                "authorId" to uid,
                "authorName" to authorName.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (prayerSlot != null) payload["prayerKey"] = prayerSlot.key
            db.collection("teacher_notes").document(noteId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    // --- ADMIN ACCOUNT MANAGEMENT ---

    suspend fun inviteTeacherEmail(email: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(IllegalArgumentException("Masukkan alamat email Google yang valid."))
        }
        val path = "teacher_invites/$cleanEmail"
        return try {
            val uid = requireUserId()
            db.collection("teacher_invites").document(cleanEmail).set(
                mapOf(
                    "email" to cleanEmail.take(150),
                    "invitedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }

    suspend fun removeTeacherInvite(email: String): Result<Unit> {
        val path = "teacher_invites/$email"
        return try {
            requireUserId()
            db.collection("teacher_invites").document(email).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(Exception(friendlyFirestoreMessage(e)))
        }
    }
}
