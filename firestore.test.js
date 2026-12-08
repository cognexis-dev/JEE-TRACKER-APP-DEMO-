const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_jee_123";
const BOB_UID = "bob_jee_456";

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

test("Unauthenticated user cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("mock_tests").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("study_sessions").doc("s1").set({
      userId: ALICE_UID,
      subject: "Physics",
      chapterName: "Electrostatics",
      durationSeconds: 1800,
      dateIso: "2026-12-04",
      startedAtMillis: 1700000000000,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, list, and delete MockTest; cross-user and invalid writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const mockRef = aliceDb.collection("users").doc(ALICE_UID).collection("mock_tests").doc("mock_1");

  await assertSucceeds(
    mockRef.set({
      userId: ALICE_UID,
      name: "AITS Full Test 1",
      dateIso: "2026-12-04",
      physicsMarks: 78,
      chemistryMarks: 82,
      mathsMarks: 68,
      maxMarks: 300,
      correctCount: 59,
      wrongCount: 8,
      unattemptedCount: 8,
      negativeMarks: 8,
      timeTakenMinutes: 175,
      correctMarkScheme: 4,
      wrongPenaltyScheme: 1,
      notes: "Good speed in physics",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("mock_tests").get());

  await assertSucceeds(
    mockRef.update({
      name: "AITS Full Test 1 (Revised)",
      physicsMarks: 82,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt overwrite
  await assertFails(
    mockRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("mock_tests").doc("mock_2").set({
      id: "mock_2",
      userId: ALICE_UID,
      name: "Bad Mock",
      dateIso: "2026-12-04",
      physicsMarks: 50,
      chemistryMarks: 50,
      mathsMarks: 50,
      maxMarks: 300,
      correctCount: 40,
      wrongCount: 10,
      unattemptedCount: 25,
      negativeMarks: 10,
      timeTakenMinutes: 180,
      correctMarkScheme: 4,
      wrongPenaltyScheme: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("mock_tests").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("mock_tests").doc("mock_1").delete());
});

test("Owner can create and update McqRound, TheoryTest, ChapterRecord, StudySession, StudyGoal, and UserPreferences", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("mcq_rounds").doc("mcq_1").set({
      userId: ALICE_UID,
      title: "Morning MCQ Drill",
      dateIso: "2026-12-04",
      physicsScore: 96,
      chemistryScore: 104,
      mathsScore: 88,
      physicsCorrect: 25,
      physicsWrong: 4,
      physicsUnattempted: 1,
      chemistryCorrect: 27,
      chemistryWrong: 4,
      chemistryUnattempted: 0,
      mathsCorrect: 23,
      mathsWrong: 4,
      mathsUnattempted: 3,
      timeTakenMinutes: 120,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("theory_tests").doc("theory_1").set({
      userId: ALICE_UID,
      title: "Subjective Theory Check",
      dateIso: "2026-12-04",
      physicsScore: 26,
      chemistryScore: 28,
      mathsScore: 24.5,
      timeTakenMinutes: 90,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Theory score > 30 must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("theory_tests").doc("theory_bad").set({
      userId: ALICE_UID,
      title: "Invalid Theory",
      dateIso: "2026-12-04",
      physicsScore: 35,
      chemistryScore: 25,
      mathsScore: 25,
      timeTakenMinutes: 60,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chapter_records").doc("ch_1").set({
      userId: ALICE_UID,
      subject: "Physics",
      chapterName: "Rotational Motion",
      attemptedCount: 40,
      correctCount: 32,
      wrongCount: 8,
      unattemptedCount: 5,
      marksObtained: 120,
      maxMarks: 180,
      avgTimePerQuestionSec: 110,
      testAppearances: 3,
      lastTestDateIso: "2026-12-04",
      recentAccuracyHistory: [70, 75, 80],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("study_sessions").doc("sess_1").set({
      userId: ALICE_UID,
      subject: "Mathematics",
      chapterName: "Definite Integration",
      durationSeconds: 3600,
      dateIso: "2026-12-04",
      startedAtMillis: 1700000000000,
      notes: "Solved 35 PYQs",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("study_goals").doc("goal_1").set({
      userId: ALICE_UID,
      title: "Revise Organic Named Reactions",
      dateIso: "2026-12-04",
      subject: "Chemistry",
      targetMinutes: 90,
      completed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      dailyStudyGoalHours: 8,
      weeklyMockGoal: 2,
      targetJeeScore: 250,
      examDateIso: "2027-01-22",
      themeMode: "SYSTEM",
      reminderEnabled: true,
      reminderHour: 20,
      reminderMinute: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("AnalysedPaper and batch-created ExtractedQuestions succeed for owner and fail for orphan/cross-user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const paperRef = aliceDb.collection("users").doc(ALICE_UID).collection("analysed_papers").doc("paper_1");
  const qRef = paperRef.collection("questions").doc("q_1");

  const batch = aliceDb.batch();
  batch.set(paperRef, {
    userId: ALICE_UID,
    title: "JEE Main Jan Shift 1",
    sourceType: "PDF",
    pageCount: 6,
    totalQuestions: 1,
    needsReviewCount: 0,
    dateIso: "2026-12-04",
    summaryNote: "Extracted cleanly",
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(qRef, {
    userId: ALICE_UID,
    paperId: "paper_1",
    questionNumber: "Q1",
    subject: "Physics",
    chapter: "Current Electricity",
    topic: "Wheatstone Bridge",
    questionType: "MCQ Single",
    marks: 4,
    needsReview: false,
    questionPreview: "Find equivalent resistance across AB.",
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    qRef.update({
      chapter: "Capacitors",
      needsReview: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Orphan question (parent paper does not exist) must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("analysed_papers")
      .doc("missing_paper")
      .collection("questions")
      .doc("q_orphan")
      .set({
        userId: ALICE_UID,
        paperId: "missing_paper",
        questionNumber: "Q1",
        subject: "Physics",
        chapter: "Optics",
        topic: "Lenses",
        questionType: "MCQ Single",
        marks: 4,
        needsReview: false,
        questionPreview: "Orphan test",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Cross-user question read denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("analysed_papers").doc("paper_1").collection("questions").get()
  );
});
