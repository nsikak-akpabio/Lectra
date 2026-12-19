const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_lecturer_1";
const BOB_UID = "bob_lecturer_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("courses").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("grades").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Unauth",
      title: "Dr.",
      department: "CS",
      institution: "Uni",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("LecturerProfile: owner create/update succeeds; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Dr. Ada Lovelace",
      title: "Dr.",
      department: "Computer Science",
      institution: "Lagos Tech University",
      email: "ada@ltu.edu",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      department: "Software Engineering",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read/write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      title: "Dean",
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field & future timestamp fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      title: "Prof.",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Course & LectureSession: valid Kotlin payloads succeed; orphan lecture & bad weights fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("courses")
      .doc("csc301")
      .set({
        userId: ALICE_UID,
        courseCode: "CSC 301",
        courseTitle: "Data Structures & Algorithms",
        semester: "2026/2027 Harmattan",
        department: "Computer Science",
        creditUnits: 3,
        caWeight: 30,
        examWeight: 70,
        status: "DRAFT",
        studentCount: 0,
        publishedCount: 0,
        averageScore: 0.0,
        passRate: 0.0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject invalid CA + Exam weight sum
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("courses")
      .doc("csc302")
      .set({
        userId: ALICE_UID,
        courseCode: "CSC 302",
        courseTitle: "Operating Systems",
        semester: "2026/2027 Harmattan",
        department: "Computer Science",
        creditUnits: 3,
        caWeight: 40,
        examWeight: 70,
        status: "DRAFT",
        studentCount: 0,
        publishedCount: 0,
        averageScore: 0.0,
        passRate: 0.0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject @DocumentId `id` field
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("courses")
      .doc("csc303")
      .set({
        id: "csc303",
        userId: ALICE_UID,
        courseCode: "CSC 303",
        courseTitle: "Compilers",
        semester: "2026/2027 Harmattan",
        department: "Computer Science",
        creditUnits: 3,
        caWeight: 30,
        examWeight: 70,
        status: "DRAFT",
        studentCount: 0,
        publishedCount: 0,
        averageScore: 0.0,
        passRate: 0.0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Valid lecture referencing existing course succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("lectures")
      .doc("lec_1")
      .set({
        userId: ALICE_UID,
        courseId: "csc301",
        courseCode: "CSC 301",
        courseTitle: "Data Structures & Algorithms",
        topic: "Balanced Search Trees",
        venue: "LT-2 Main Hall",
        dayOfWeek: 1,
        startTimeMinutes: 540,
        durationMinutes: 120,
        lectureType: "LECTURE",
        sessionStatus: "UPCOMING",
        notes: "Bring lab handouts",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Partial status update succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("lectures")
      .doc("lec_1")
      .update({
        sessionStatus: "COMPLETED",
        updatedAt: pastDate(1000),
      })
  );

  // Orphan lecture referencing non-existent course fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("lectures")
      .doc("lec_orphan")
      .set({
        userId: ALICE_UID,
        courseId: "non_existent",
        courseCode: "CSC 999",
        courseTitle: "Ghost Course",
        topic: "Intro",
        venue: "LT-1",
        dayOfWeek: 2,
        startTimeMinutes: 600,
        durationMinutes: 60,
        lectureType: "LECTURE",
        sessionStatus: "UPCOMING",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Cross-user list denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("courses").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("lectures").get()
  );
});

test("StudentGrade & GradePublication: input, compile, publish & immutable audit trail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("courses")
      .doc("csc301")
      .set({
        userId: ALICE_UID,
        courseCode: "CSC 301",
        courseTitle: "Data Structures & Algorithms",
        semester: "2026/2027 Harmattan",
        department: "Computer Science",
        creditUnits: 3,
        caWeight: 30,
        examWeight: 70,
        status: "DRAFT",
        studentCount: 0,
        publishedCount: 0,
        averageScore: 0.0,
        passRate: 0.0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Input grade
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("grades")
      .doc("g_001")
      .set({
        userId: ALICE_UID,
        courseId: "csc301",
        matricNumber: "CSC/2023/001",
        studentName: "Chinedu Okeke",
        caScore: 25.0,
        examScore: 56.0,
        totalScore: 81.0,
        letterGrade: "A",
        gradePoint: 5.0,
        gradeStatus: "DRAFT",
        remark: "Excellent",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Compile & publish grade
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("grades")
      .doc("g_001")
      .update({
        totalScore: 81.0,
        letterGrade: "A",
        gradePoint: 5.0,
        gradeStatus: "PUBLISHED",
        remark: "Excellent",
        updatedAt: pastDate(1000),
      })
  );

  // Filtered query matching repository
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("grades")
      .where("courseId", "==", "csc301")
      .get()
  );

  // Immutable publication record creation
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("publications")
      .doc("pub_csc301_1")
      .set({
        userId: ALICE_UID,
        courseId: "csc301",
        courseCode: "CSC 301",
        courseTitle: "Data Structures & Algorithms",
        semester: "2026/2027 Harmattan",
        publicationRef: "PUB-CSC301-2026",
        studentCount: 1,
        averageScore: 81.0,
        passRate: 100.0,
        lecturerName: "Dr. Ada Lovelace",
        publishedAt: pastDate(500),
      })
  );

  // Publication cannot be updated or deleted
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("publications")
      .doc("pub_csc301_1")
      .update({ averageScore: 99.0 })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("publications")
      .doc("pub_csc301_1")
      .delete()
  );

  // Cross-user access fails
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("grades")
      .where("courseId", "==", "csc301")
      .get()
  );
});
