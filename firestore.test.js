const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const TEACHER_UID = "teacher_uid_001";
const TEACHER_EMAIL = "muhamad226@guru.sd.belajar.id";
const STUDENT_A_UID = "student_uid_a";
const STUDENT_B_UID = "student_uid_b";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function teacherDb() {
  return testEnv.authenticatedContext(TEACHER_UID, {
    email: TEACHER_EMAIL,
    email_verified: true,
  }).firestore();
}

function spoofedTeacherDb() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: TEACHER_EMAIL,
    email_verified: false,
  }).firestore();
}

function studentDb(uid) {
  return testEnv.authenticatedContext(uid, {
    email: `${uid}@gmail.com`,
    email_verified: true,
  }).firestore();
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("students").get());
  await assertFails(unauth.collection("attendance").get());
  await assertFails(unauth.collection("prayer_proofs").get());
  await assertFails(unauth.collection("users").doc("u1").get());
  await assertFails(unauth.collection("school_config").doc("sdn_plosogede_1").get());
});

test("Email spoofing with email_verified=false cannot gain admin access", async () => {
  const spoof = spoofedTeacherDb();
  const now = new Date(Date.now() - 1000);
  await assertFails(
    spoof.collection("students").doc("stu_1").set({
      studentName: "Ahmad Fauzi",
      normalizedName: "ahmad fauzi",
      className: "Kelas 6",
      active: true,
      createdBy: "spoof_uid",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(spoof.collection("students").get());
});

test("Bootstrapped teacher can manage students, lookup index, and school config", async () => {
  const db = teacherDb();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    db.collection("students").doc("stu_ahmad").set({
      studentName: "Ahmad Fauzi",
      normalizedName: "ahmad fauzi",
      nisn: "0123456789",
      className: "Kelas 6",
      active: true,
      createdBy: TEACHER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    db.collection("student_lookup").doc("ahmad_fauzi").set({
      studentId: "stu_ahmad",
      studentName: "Ahmad Fauzi",
      active: true,
      createdBy: TEACHER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    db.collection("school_config").doc("sdn_plosogede_1").set({
      schoolName: "SDN Plosogede 1",
      npsn: "20538000",
      address: "Desa Plosogede, Kec. Ngluwar, Kab. Magelang",
      principalName: "Kepala Sekolah SDN Plosogede 1",
      teacherName: "Wali Kelas 6",
      academicYear: "2026/2027",
      semester: "Ganjil",
      subuhTime: "04:15 - 05:30",
      zuhurTime: "11:45 - 14:45",
      asarTime: "15:00 - 17:30",
      magribTime: "17:45 - 18:50",
      isyaTime: "19:00 - 23:59",
      updatedBy: TEACHER_UID,
      updatedAt: now,
    })
  );
});

test("Student login lookup works by exact doc get, but student cannot list roster or escalate role", async () => {
  const tDb = teacherDb();
  const sDb = studentDb(STUDENT_A_UID);
  const now = new Date(Date.now() - 2000);

  await tDb.collection("students").doc("stu_ahmad").set({
    studentName: "Ahmad Fauzi",
    normalizedName: "ahmad fauzi",
    className: "Kelas 6",
    active: true,
    createdBy: TEACHER_UID,
    createdAt: now,
    updatedAt: now,
  });
  await tDb.collection("student_lookup").doc("ahmad_fauzi").set({
    studentId: "stu_ahmad",
    studentName: "Ahmad Fauzi",
    active: true,
    createdBy: TEACHER_UID,
    createdAt: now,
    updatedAt: now,
  });

  // Student can look up exact name doc
  await assertSucceeds(sDb.collection("student_lookup").doc("ahmad_fauzi").get());
  // Student CANNOT list entire student_lookup or students collection
  await assertFails(sDb.collection("student_lookup").get());
  await assertFails(sDb.collection("students").get());

  // Student CANNOT self-assign role='teacher'
  await assertFails(
    sDb.collection("users").doc(STUDENT_A_UID).set({
      userId: STUDENT_A_UID,
      email: "student_uid_a@gmail.com",
      displayName: "Ahmad Fauzi",
      role: "teacher",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student CAN create role='student' and claim their unlinked student record
  await assertSucceeds(
    sDb.collection("users").doc(STUDENT_A_UID).set({
      userId: STUDENT_A_UID,
      email: "student_uid_a@gmail.com",
      displayName: "Ahmad Fauzi",
      role: "student",
      linkedStudentId: "stu_ahmad",
      linkedStudentName: "Ahmad Fauzi",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    sDb.collection("students").doc("stu_ahmad").update({
      linkedUserId: STUDENT_A_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Student B CANNOT hijack Ahmad's already-linked student record
  const bDb = studentDb(STUDENT_B_UID);
  await assertFails(
    bDb.collection("students").doc("stu_ahmad").update({
      linkedUserId: STUDENT_B_UID,
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Student prayer proof and attendance submission, isolation, and teacher verification", async () => {
  const tDb = teacherDb();
  const sDb = studentDb(STUDENT_A_UID);
  const bDb = studentDb(STUDENT_B_UID);
  const now = new Date(Date.now() - 3000);

  await tDb.collection("students").doc("stu_ahmad").set({
    studentName: "Ahmad Fauzi",
    normalizedName: "ahmad fauzi",
    className: "Kelas 6",
    active: true,
    linkedUserId: STUDENT_A_UID,
    createdBy: TEACHER_UID,
    createdAt: now,
    updatedAt: now,
  });

  // Student submits Subuh proof (cannot self-verify)
  await assertFails(
    sDb.collection("prayer_proofs").doc("stu_ahmad_2026-12-02_subuh").set({
      userId: STUDENT_A_UID,
      studentId: "stu_ahmad",
      studentName: "Ahmad Fauzi",
      dateKey: "2026-12-02",
      prayerKey: "subuh",
      prayerLabel: "Subuh",
      submissionType: "hadir",
      photoBase64: "abc123",
      verificationStatus: "terverifikasi",
      revisionCount: 1,
      revisionHistory: ["2026-12-02 04:30 • Unggah foto bukti"],
      submittedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    sDb.collection("prayer_proofs").doc("stu_ahmad_2026-12-02_subuh").set({
      userId: STUDENT_A_UID,
      studentId: "stu_ahmad",
      studentName: "Ahmad Fauzi",
      dateKey: "2026-12-02",
      prayerKey: "subuh",
      prayerLabel: "Subuh",
      submissionType: "hadir",
      photoBase64: "abc123",
      verificationStatus: "menunggu",
      revisionCount: 1,
      revisionHistory: ["2026-12-02 04:30 • Unggah foto bukti"],
      submittedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    sDb.collection("attendance").doc("stu_ahmad_2026-12-02").set({
      userId: STUDENT_A_UID,
      studentId: "stu_ahmad",
      studentName: "Ahmad Fauzi",
      dateKey: "2026-12-02",
      subuhStatus: "menunggu",
      zuhurStatus: "belum",
      asarStatus: "belum",
      magribStatus: "belum",
      isyaStatus: "belum",
      completedCount: 1,
      verifiedCount: 0,
      percentage: 20,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student A can query own attendance and proofs
  await assertSucceeds(sDb.collection("attendance").where("userId", "==", STUDENT_A_UID).get());
  await assertSucceeds(sDb.collection("prayer_proofs").where("userId", "==", STUDENT_A_UID).get());

  // Student B cannot read Student A's data or run unfiltered list
  await assertFails(bDb.collection("attendance").get());
  await assertFails(bDb.collection("attendance").doc("stu_ahmad_2026-12-02").get());
  await assertFails(bDb.collection("prayer_proofs").doc("stu_ahmad_2026-12-02_subuh").get());

  // Student A can resubmit photo proof
  await assertSucceeds(
    sDb.collection("prayer_proofs").doc("stu_ahmad_2026-12-02_subuh").update({
      photoBase64: "xyz789",
      revisionCount: 2,
      revisionHistory: ["2026-12-02 04:30 • Unggah foto bukti", "2026-12-02 04:35 • Kirim ulang foto bukti (revisi #2)"],
      verificationStatus: "menunggu",
      submittedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Teacher verifies proof & updates attendance + adds teacher note
  await assertSucceeds(
    tDb.collection("prayer_proofs").doc("stu_ahmad_2026-12-02_subuh").update({
      verificationStatus: "terverifikasi",
      teacherNote: "Bagus sekali, tetap istiqomah salat Subuh!",
      verifiedBy: "Wali Kelas 6",
      verifiedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    tDb.collection("attendance").doc("stu_ahmad_2026-12-02").update({
      subuhStatus: "terverifikasi",
      verifiedCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    tDb.collection("teacher_notes").doc("note_1").set({
      studentId: "stu_ahmad",
      studentName: "Ahmad Fauzi",
      studentUserId: STUDENT_A_UID,
      dateKey: "2026-12-02",
      prayerKey: "subuh",
      note: "Alhamdulillah sudah tertib salat Subuh.",
      status: "terverifikasi",
      authorId: TEACHER_UID,
      authorName: "Wali Kelas 6",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Student A can read their own teacher notes, Student B cannot
  await assertSucceeds(sDb.collection("teacher_notes").where("studentUserId", "==", STUDENT_A_UID).get());
  await assertFails(bDb.collection("teacher_notes").doc("note_1").get());
});
