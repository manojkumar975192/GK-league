const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";
const DATE_KEY = "2026-11-25";
const MONTH_KEY = "2026-11";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 2000) {
  return new Date(Date.now() - ms);
}

function validStudentPayload(uid) {
  const ts = nowMinus(5000);
  return {
    uid,
    displayName: "தமிழ் மாணவர்",
    schoolName: "அரசு மேல்நிலைப் பள்ளி",
    gradeLevel: "உயர்நிலைப் பள்ளி",
    rewardPoints: 50,
    totalScore: 0,
    tournamentsCompleted: 0,
    currentStreak: 0,
    bestStreak: 0,
    adRewardCountToday: 0,
    categoryStats: {},
    createdAt: ts,
    updatedAt: ts,
  };
}

function validDailyTournamentPayload(creatorUid, count = 50) {
  const questions = [];
  for (let i = 1; i <= count; i++) {
    questions.push({
      id: `q${i}`,
      category: "தமிழ் இலக்கியம்",
      difficulty: "நடுத்தரம்",
      prompt: `திருக்குறள் வினா எண் ${i}`,
      options: ["விடை 1", "விடை 2", "விடை 3", "விடை 4"],
      correctIndex: i % 4,
      explanation: "தெளிவான தமிழ் விளக்கம்.",
    });
  }
  return {
    dateKey: DATE_KEY,
    title: "தமிழ் GK தினசரி தேர்வு",
    theme: "50 வினாக்கள் • 25 நிமிடம்",
    questions,
    createdByUid: creatorUid,
    createdAt: nowMinus(4000),
  };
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("students").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("daily_tournaments").doc(DATE_KEY).get());
  await assertFails(
    unauthDb
      .collection("tournament_submissions")
      .where("visibility", "==", "public_leaderboard")
      .where("dateKey", "==", DATE_KEY)
      .get()
  );
  await assertFails(
    unauthDb
      .collection("monthly_rankings")
      .where("visibility", "==", "public_leaderboard")
      .where("monthKey", "==", MONTH_KEY)
      .get()
  );
});

test("Student profile: owner create/read/update succeeds; PII & spoofing blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("students").doc(ALICE_UID).get());

  // Spoofing points on signup fails
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).set({
      ...validStudentPayload(ALICE_UID),
      rewardPoints: 99999,
    })
  );

  // Valid create succeeds
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );

  // Cross-user PII read & list denied
  await assertFails(bobDb.collection("students").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("students").get());

  // Action A: 20-question tournament finish (+50 max rank points, +16 correct answers) succeeds
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 100,
      totalScore: 16,
      tournamentsCompleted: 1,
      currentStreak: 1,
      bestStreak: 1,
      lastPlayedDate: DATE_KEY,
      categoryStats: { "தமிழ் இலக்கியம்": { correct: 10, total: 12 } },
      updatedAt: nowMinus(1000),
    })
  );

  // Action A cheating (+60 points > 50 max or +25 correct > 20 max) fails
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 160,
      totalScore: 30,
      tournamentsCompleted: 2,
      currentStreak: 2,
      bestStreak: 2,
      lastPlayedDate: DATE_KEY,
      categoryStats: {},
      updatedAt: nowMinus(500),
    })
  );

  // Legacy +25 rewarded ad bonus self-credit is removed and MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 125,
      adRewardCountToday: 1,
      adRewardDate: DATE_KEY,
      updatedAt: nowMinus(500),
    })
  );

  // Action C: Reward/cash deduction under 1,000 pts MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 75,
      updatedAt: nowMinus(450),
    })
  );

  // Grant Alice >= 1,000 pts via admin so we can verify valid 1,000-pt deduction
  const adminDb = testEnv
    .authenticatedContext("admin_owner_uid", {
      email: "manojkumar975192@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 1200,
      updatedAt: nowMinus(420),
    })
  );

  // Action C: Atomic reward or cash deduction >= 1,000 pts succeeds
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 200,
      updatedAt: nowMinus(400),
    })
  );

  // Action D: Simple Edit Profile (Name, School, Grade) without Student ID succeeds
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).update({
      displayName: "காவ்யா மாணவர்",
      schoolName: "அரசு மாதிரிப் பள்ளி, சென்னை",
      gradeLevel: "மேல்நிலைப் பள்ளி",
      updatedAt: nowMinus(300),
    })
  );
});

test("20-question 10-minute daily exam, negative marking, single-attempt-per-day & monthly rankings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("students").doc(BOB_UID).set(validStudentPayload(BOB_UID))
  );

  // Direct per-student tournament submission works WITHOUT creating a shared daily_tournaments/{dateKey} doc!

  // Valid passing submission with negative marking (15 right, 4 wrong => 14.0 >= 12, Rank #1 => 50 pts)
  const aliceSubId = `${DATE_KEY}_${ALICE_UID}`;
  await assertSucceeds(
    aliceDb.collection("tournament_submissions").doc(aliceSubId).set({
      uid: ALICE_UID,
      dateKey: DATE_KEY,
      monthKey: MONTH_KEY,
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      score: 14.0,
      correctCount: 15,
      wrongCount: 4,
      unansweredCount: 1,
      totalQuestions: 20,
      passed: true,
      rank: 1,
      durationMillis: 420000,
      pointsEarned: 50,
      visibility: "public_leaderboard",
      submittedAt: nowMinus(1000),
    })
  );

  // One tournament per day: second submission / overwrite for same dateKey MUST FAIL
  await assertFails(
    aliceDb.collection("tournament_submissions").doc(aliceSubId).set({
      uid: ALICE_UID,
      dateKey: DATE_KEY,
      monthKey: MONTH_KEY,
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      score: 20.0,
      correctCount: 20,
      wrongCount: 0,
      unansweredCount: 0,
      totalQuestions: 20,
      passed: true,
      rank: 1,
      durationMillis: 120000,
      pointsEarned: 50,
      visibility: "public_leaderboard",
      submittedAt: nowMinus(500),
    })
  );

  // Failing submission claiming non-zero points MUST FAIL
  const bobSubId = `${DATE_KEY}_${BOB_UID}`;
  await assertFails(
    bobDb.collection("tournament_submissions").doc(bobSubId).set({
      uid: BOB_UID,
      dateKey: DATE_KEY,
      monthKey: MONTH_KEY,
      studentName: "மாணவர் 2",
      schoolName: "அரசு பள்ளி",
      gradeLevel: "கல்லூரி",
      score: 9.5,
      correctCount: 10,
      wrongCount: 2,
      unansweredCount: 8,
      totalQuestions: 20,
      passed: false,
      rank: 2,
      durationMillis: 300000,
      pointsEarned: 50,
      visibility: "public_leaderboard",
      submittedAt: nowMinus(900),
    })
  );

  // Valid failing / early-quit auto-submit with 0 points succeeds (even negative net mark)
  await assertSucceeds(
    bobDb.collection("tournament_submissions").doc(bobSubId).set({
      uid: BOB_UID,
      dateKey: DATE_KEY,
      monthKey: MONTH_KEY,
      studentName: "மாணவர் 2",
      schoolName: "அரசு பள்ளி",
      gradeLevel: "கல்லூரி",
      score: -1.5,
      correctCount: 2,
      wrongCount: 14,
      unansweredCount: 4,
      totalQuestions: 20,
      passed: false,
      rank: 2,
      durationMillis: 600000,
      pointsEarned: 0,
      visibility: "public_leaderboard",
      submittedAt: nowMinus(800),
    })
  );

  // Duration exceeding 10 minutes (600,000 ms) fails
  await assertFails(
    bobDb.collection("tournament_submissions").doc(`${DATE_KEY}_${BOB_UID}_extra`).set({
      uid: BOB_UID,
      dateKey: DATE_KEY,
      monthKey: MONTH_KEY,
      studentName: "மாணவர் 2",
      schoolName: "அரசு பள்ளி",
      gradeLevel: "கல்லூரி",
      score: 16.0,
      correctCount: 16,
      wrongCount: 0,
      unansweredCount: 4,
      totalQuestions: 20,
      passed: true,
      rank: 1,
      durationMillis: 650000,
      pointsEarned: 50,
      visibility: "public_leaderboard",
      submittedAt: nowMinus(700),
    })
  );

  // Filtered daily leaderboard query succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb
      .collection("tournament_submissions")
      .where("visibility", "==", "public_leaderboard")
      .where("dateKey", "==", DATE_KEY)
      .get()
  );
  await assertFails(bobDb.collection("tournament_submissions").get());

  // Monthly ranking create (+50 pts official) & update (+20 pts official) & (+1 pt practice)
  const monthlyId = `${MONTH_KEY}_${ALICE_UID}`;
  await assertSucceeds(
    aliceDb.collection("monthly_rankings").doc(monthlyId).set({
      uid: ALICE_UID,
      monthKey: MONTH_KEY,
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      monthlyScore: 50,
      tournamentsPlayed: 1,
      totalDurationMillis: 720000,
      visibility: "public_leaderboard",
      lastSubmittedAt: nowMinus(1000),
      createdAt: nowMinus(1000),
      updatedAt: nowMinus(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("monthly_rankings").doc(monthlyId).update({
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      monthlyScore: 70,
      tournamentsPlayed: 2,
      totalDurationMillis: 1400000,
      lastSubmittedAt: nowMinus(500),
      updatedAt: nowMinus(500),
    })
  );
  // Practice tournament +1 pt update on existing monthly_rankings succeeds
  await assertSucceeds(
    aliceDb.collection("monthly_rankings").doc(monthlyId).update({
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      monthlyScore: 71,
      tournamentsPlayed: 2,
      totalDurationMillis: 1550000,
      lastSubmittedAt: nowMinus(400),
      updatedAt: nowMinus(400),
    })
  );
  // Anti-cheat: inflating +5 points without incrementing tournamentsPlayed MUST FAIL
  await assertFails(
    aliceDb.collection("monthly_rankings").doc(monthlyId).update({
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      monthlyScore: 76,
      tournamentsPlayed: 2,
      totalDurationMillis: 1650000,
      lastSubmittedAt: nowMinus(300),
      updatedAt: nowMinus(300),
    })
  );
  // First-time practice-only monthly_rankings create (+1 pt, tournamentsPlayed = 0) succeeds for Bob
  const bobMonthlyId = `${MONTH_KEY}_${BOB_UID}`;
  await assertSucceeds(
    bobDb.collection("monthly_rankings").doc(bobMonthlyId).set({
      uid: BOB_UID,
      monthKey: MONTH_KEY,
      studentName: "மாணவர் 2",
      schoolName: "அரசு பள்ளி",
      gradeLevel: "கல்லூரி",
      monthlyScore: 1,
      tournamentsPlayed: 0,
      totalDurationMillis: 120000,
      visibility: "public_leaderboard",
      lastSubmittedAt: nowMinus(500),
      createdAt: nowMinus(500),
      updatedAt: nowMinus(500),
    })
  );
  // Filtered monthly_rankings query for Top 100 succeeds; unfiltered query fails
  await assertSucceeds(
    aliceDb
      .collection("monthly_rankings")
      .where("visibility", "==", "public_leaderboard")
      .where("monthKey", "==", MONTH_KEY)
      .get()
  );
  await assertFails(aliceDb.collection("monthly_rankings").get());
});

test("Private 20-question quiz attempts and reward claims are isolated to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );

  const answers20 = Array.from({ length: 20 }, (_, idx) => (idx < 18 ? idx % 4 : -1));
  const questions20 = validDailyTournamentPayload(ALICE_UID, 20).questions;

  // Mismatched questions snapshot size (3 vs 20) MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("attempts").doc(DATE_KEY).set({
      dateKey: DATE_KEY,
      score: 14.0,
      correctCount: 15,
      wrongCount: 4,
      unansweredCount: 1,
      totalQuestions: 20,
      passed: true,
      rank: 1,
      durationMillis: 420000,
      pointsEarned: 50,
      selectedAnswers: answers20,
      questions: questions20.slice(0, 3),
      createdAt: nowMinus(1000),
    })
  );

  // Valid private attempt with 20-question shuffled snapshot succeeds
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).collection("attempts").doc(DATE_KEY).set({
      dateKey: DATE_KEY,
      score: 14.0,
      correctCount: 15,
      wrongCount: 4,
      unansweredCount: 1,
      totalQuestions: 20,
      passed: true,
      rank: 1,
      durationMillis: 420000,
      pointsEarned: 50,
      selectedAnswers: answers20,
      questions: questions20,
      createdAt: nowMinus(1000),
    })
  );

  // Overwriting same-day attempt MUST FAIL (one tournament per day)
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("attempts").doc(DATE_KEY).set({
      dateKey: DATE_KEY,
      score: 20.0,
      correctCount: 20,
      wrongCount: 0,
      unansweredCount: 0,
      totalQuestions: 20,
      passed: true,
      rank: 1,
      durationMillis: 120000,
      pointsEarned: 50,
      selectedAnswers: answers20,
      questions: questions20,
      createdAt: nowMinus(500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).collection("attempts").get()
  );
  await assertFails(
    bobDb.collection("students").doc(ALICE_UID).collection("attempts").get()
  );

  // Paid reward claim under 1,000 pts MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("reward_claims").doc("claim_low").set({
      uid: ALICE_UID,
      rewardId: "gc_amazon_10",
      rewardTitle: "₹25 புத்தகப் பரிசு அட்டை",
      rewardCategory: "gift_card",
      pointsCost: 500,
      cashValueRupees: 25,
      claimCode: "GKL-2026-LOW001",
      status: "confirmed",
      monthKey: MONTH_KEY,
      claimedAt: nowMinus(1000),
    })
  );

  // Valid >= 1,000 pt (₹50) gift card claim succeeds
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).collection("reward_claims").doc("claim_1").set({
      uid: ALICE_UID,
      rewardId: "gc_bookstore_5",
      rewardTitle: "₹50 தமிழ் & கல்வி புத்தக வவுச்சர்",
      rewardCategory: "gift_card",
      pointsCost: 1000,
      cashValueRupees: 50,
      claimCode: "GKL-2026-9AF42",
      status: "confirmed",
      monthKey: MONTH_KEY,
      claimedAt: nowMinus(1000),
    })
  );

  // Valid >= 1,000 pt (₹50) UPI cash payout claim succeeds
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).collection("reward_claims").doc("claim_cash_1").set({
      uid: ALICE_UID,
      rewardId: "cash_upi_1000",
      rewardTitle: "₹50 UPI பணப் பரிசு (Cash Payout)",
      rewardCategory: "cash_payout",
      pointsCost: 1000,
      cashValueRupees: 50,
      payoutMethod: "upi",
      payoutDestination: "alice.student@okaxis",
      claimCode: "GKL-CASH-202604-9AF42",
      status: "confirmed",
      monthKey: MONTH_KEY,
      claimedAt: nowMinus(900),
    })
  );

  // Cash payout missing UPI destination MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("reward_claims").doc("claim_cash_bad").set({
      uid: ALICE_UID,
      rewardId: "cash_upi_1000",
      rewardTitle: "₹50 UPI பணப் பரிசு",
      rewardCategory: "cash_payout",
      pointsCost: 1000,
      cashValueRupees: 50,
      payoutMethod: "upi",
      claimCode: "GKL-CASH-BAD01",
      status: "confirmed",
      monthKey: MONTH_KEY,
      claimedAt: nowMinus(850),
    })
  );

  // Cross-user read of private reward/cash claims (UPI IDs) MUST FAIL
  await assertFails(
    bobDb.collection("students").doc(ALICE_UID).collection("reward_claims").get()
  );
});

test("Tamil Nadu Class 6-12 question_bank: valid correctAnswer + 3 wrongAnswers seed, legacy upgrade & immutability", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const validQuestion = {
    standard: 10,
    subject: "அறிவியல்",
    category: "வகுப்பு 10 • அறிவியல்",
    difficulty: "நடுத்தரம்",
    prompt: "விசையின் SI அலகு எது?",
    correctAnswer: "நியூட்டன்",
    wrongAnswers: ["ஜூல்", "வாட்", "பாஸ்கல்"],
    options: ["ஜூல்", "நியூட்டன்", "வாட்", "பாஸ்கல்"],
    correctIndex: 1,
    explanation: "வகுப்பு 10 அறிவியல் பாடநூல்: விசையின் SI அலகு நியூட்டன் (N).",
    visibility: "public_question_bank",
    createdByUid: ALICE_UID,
    createdAt: nowMinus(1000),
  };

  // Unauthenticated reads and writes blocked
  await assertFails(unauthDb.collection("question_bank").doc("tn_10_01").get());
  await assertFails(unauthDb.collection("question_bank").doc("tn_10_01").set(validQuestion));

  // Create student profiles first
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("students").doc(BOB_UID).set(validStudentPayload(BOB_UID))
  );

  // Invalid standard (out of 6..12 range) blocked
  await assertFails(
    aliceDb.collection("question_bank").doc("tn_03_01").set({
      ...validQuestion,
      standard: 3,
    })
  );

  // Mismatched correctIndex vs correctAnswer blocked
  await assertFails(
    aliceDb.collection("question_bank").doc("tn_10_bad_idx").set({
      ...validQuestion,
      correctIndex: 0,
    })
  );

  // Wrong number of wrongAnswers (2 instead of 3) blocked
  await assertFails(
    aliceDb.collection("question_bank").doc("tn_10_bad_wrong").set({
      ...validQuestion,
      wrongAnswers: ["ஜூல்", "வாட்"],
    })
  );

  // Valid Class 6-12 textbook question create succeeds
  await assertSucceeds(
    aliceDb.collection("question_bank").doc("tn_10_01").set(validQuestion)
  );

  // Filtered public_question_bank list succeeds for another student; unfiltered fails
  await assertSucceeds(
    bobDb
      .collection("question_bank")
      .where("visibility", "==", "public_question_bank")
      .get()
  );
  await assertFails(bobDb.collection("question_bank").get());

  // Immutability: already upgraded doc cannot be modified or deleted
  await assertFails(
    bobDb.collection("question_bank").doc("tn_10_01").update({ correctIndex: 0 })
  );
  await assertFails(
    aliceDb.collection("question_bank").doc("tn_10_01").delete()
  );

  // Legacy doc (seeded before correctAnswer/wrongAnswers existed) allows one-time schema upgrade
  const legacyTs = nowMinus(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("question_bank").doc("tn_06_01").set({
      standard: 6,
      subject: "தமிழ்",
      category: "வகுப்பு 6 • தமிழ்",
      difficulty: "எளிது",
      prompt: "'இன்பத்தமிழ்' என்ற கவிதையை இயற்றிய கவிஞர் யார்?",
      options: ["பாரதியார்", "பாரதிதாசன்", "நாமக்கல் கவிஞர்", "கவிமணி"],
      correctIndex: 1,
      explanation: "வகுப்பு 6 தமிழ் பாடநூல்.",
      visibility: "public_question_bank",
      createdByUid: ALICE_UID,
      createdAt: legacyTs,
    });
  });

  await assertSucceeds(
    bobDb.collection("question_bank").doc("tn_06_01").update({
      correctAnswer: "பாரதிதாசன்",
      wrongAnswers: ["பாரதியார்", "நாமக்கல் கவிஞர்", "கவிமணி"],
      options: ["கவிமணி", "பாரதிதாசன்", "பாரதியார்", "நாமக்கல் கவிஞர்"],
      correctIndex: 1,
      explanation: "வகுப்பு 6 தமிழ்: இன்பத்தமிழ் பாடலைப் பாடியவர் பாரதிதாசன்.",
    })
  );

  // Second update after upgrade is strictly blocked
  await assertFails(
    bobDb.collection("question_bank").doc("tn_06_01").update({
      prompt: "Tampered",
    })
  );
});

test("Small Practice Tournament: +1 participation point unlimited plays, anti-cheat & practice_attempts isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );

  // Action E: First practice completion on legacy profile (no practiceTournamentsCompleted field yet) credits exact +1 pt
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 51,
      practiceTournamentsCompleted: 1,
      updatedAt: nowMinus(1000),
    })
  );

  // Action E: Second practice completion (unlimited plays) credits exact +1 pt again
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 52,
      practiceTournamentsCompleted: 2,
      updatedAt: nowMinus(900),
    })
  );

  // Anti-cheat: Attempting to credit +2 points via Action E MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 54,
      practiceTournamentsCompleted: 3,
      updatedAt: nowMinus(800),
    })
  );

  // Anti-cheat: Jumping practiceTournamentsCompleted by +2 MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 53,
      practiceTournamentsCompleted: 4,
      updatedAt: nowMinus(700),
    })
  );

  const validPracticeAttempt = {
    attemptId: "prac_session_01",
    uid: ALICE_UID,
    dateKey: DATE_KEY,
    modeLabel: "சிறிய பயிற்சிப் போட்டி • சமச்சீர் (6–12)",
    score: 8.0,
    correctCount: 8,
    wrongCount: 1,
    unansweredCount: 1,
    totalQuestions: 10,
    durationMillis: 240000,
    pointsEarned: 1,
    createdAt: nowMinus(600),
  };

  // Valid 10-question, 5-minute, +1-point practice attempt receipt succeeds
  await assertSucceeds(
    aliceDb
      .collection("students")
      .doc(ALICE_UID)
      .collection("practice_attempts")
      .doc("prac_session_01")
      .set(validPracticeAttempt)
  );

  // Overwriting existing practice receipt MUST FAIL (immutable / idempotent)
  await assertFails(
    aliceDb
      .collection("students")
      .doc(ALICE_UID)
      .collection("practice_attempts")
      .doc("prac_session_01")
      .set({ ...validPracticeAttempt, score: 10.0, correctCount: 10, wrongCount: 0, unansweredCount: 0 })
  );

  // Claiming pointsEarned > 1 MUST FAIL
  await assertFails(
    aliceDb
      .collection("students")
      .doc(ALICE_UID)
      .collection("practice_attempts")
      .doc("prac_bad_pts")
      .set({ ...validPracticeAttempt, attemptId: "prac_bad_pts", pointsEarned: 2 })
  );

  // Exceeding 5-minute (300,000 ms) duration limit MUST FAIL
  await assertFails(
    aliceDb
      .collection("students")
      .doc(ALICE_UID)
      .collection("practice_attempts")
      .doc("prac_bad_dur")
      .set({ ...validPracticeAttempt, attemptId: "prac_bad_dur", durationMillis: 310000 })
  );

  // Wrong question count (5 instead of 10) MUST FAIL
  await assertFails(
    aliceDb
      .collection("students")
      .doc(ALICE_UID)
      .collection("practice_attempts")
      .doc("prac_bad_q")
      .set({
        ...validPracticeAttempt,
        attemptId: "prac_bad_q",
        totalQuestions: 5,
        correctCount: 4,
        wrongCount: 1,
        unansweredCount: 0,
      })
  );

  // Owner read succeeds; cross-user read denied
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).collection("practice_attempts").get()
  );
  await assertFails(
    bobDb.collection("students").doc(ALICE_UID).collection("practice_attempts").get()
  );
});

test("Support Chat (Chat Us): private per-student messages, validation, immutability & isolation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );

  const validStudentMsg = {
    messageId: "msg_user_01",
    uid: ALICE_UID,
    senderRole: "student",
    topic: "புள்ளிகள்",
    body: "இன்றைய பயிற்சிப் போட்டிப் புள்ளி எப்போது சேரும்?",
    status: "sent",
    createdAt: nowMinus(1000),
  };

  const validSupportReply = {
    messageId: "msg_reply_01",
    uid: ALICE_UID,
    senderRole: "support",
    topic: "புள்ளிகள்",
    body: "உங்கள் செய்தி பதிவானது! பயிற்சிப் போட்டி முடிந்தவுடன் +1 புள்ளி உடனடியாகச் சேரும்.",
    status: "replied",
    createdAt: nowMinus(500),
  };

  // Unauthenticated blocked
  await assertFails(
    unauthDb.collection("students").doc(ALICE_UID).collection("support_messages").doc("msg_user_01").set(validStudentMsg)
  );

  // Owner create student message & support receipt succeeds
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).collection("support_messages").doc("msg_user_01").set(validStudentMsg)
  );
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).collection("support_messages").doc("msg_reply_01").set(validSupportReply)
  );

  // Invalid senderRole or empty body blocked
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("support_messages").doc("msg_bad_role").set({
      ...validStudentMsg,
      messageId: "msg_bad_role",
      senderRole: "admin",
    })
  );
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("support_messages").doc("msg_empty").set({
      ...validStudentMsg,
      messageId: "msg_empty",
      body: "",
    })
  );

  // Immutable: update and delete blocked
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("support_messages").doc("msg_user_01").update({ body: "Edited" })
  );
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("support_messages").doc("msg_user_01").delete()
  );

  // Owner list succeeds; cross-user read & write denied
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).collection("support_messages").get()
  );
  await assertFails(
    bobDb.collection("students").doc(ALICE_UID).collection("support_messages").get()
  );
  await assertFails(
    bobDb.collection("students").doc(ALICE_UID).collection("support_messages").doc("msg_spoof").set({
      ...validStudentMsg,
      messageId: "msg_spoof",
      uid: BOB_UID,
    })
  );
});

test("Tournament Lobby: upcoming 8:00 PM registration, public filtered list, anti-spoof & owner delete", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("students").doc(BOB_UID).set(validStudentPayload(BOB_UID))
  );

  const aliceRegId = `${DATE_KEY}_${ALICE_UID}`;
  const validAliceLobby = {
    uid: ALICE_UID,
    dateKey: DATE_KEY,
    studentName: "தமிழ் மாணவர்",
    schoolName: "அரசு மேல்நிலைப் பள்ளி",
    gradeLevel: "உயர்நிலைப் பள்ளி",
    verified: true,
    visibility: "public_lobby",
    joinedAt: nowMinus(1000),
  };

  // Unauthenticated read/write blocked
  await assertFails(unauthDb.collection("tournament_lobby").doc(aliceRegId).get());
  await assertFails(unauthDb.collection("tournament_lobby").doc(aliceRegId).set(validAliceLobby));
  await assertFails(
    unauthDb
      .collection("tournament_lobby")
      .where("visibility", "==", "public_lobby")
      .where("dateKey", "==", DATE_KEY)
      .get()
  );

  // Valid owner join succeeds
  await assertSucceeds(
    aliceDb.collection("tournament_lobby").doc(aliceRegId).set(validAliceLobby)
  );

  // Spoofing another user's registration or wrong doc ID fails
  await assertFails(
    bobDb.collection("tournament_lobby").doc(`${DATE_KEY}_${ALICE_UID}`).set({
      ...validAliceLobby,
      uid: BOB_UID,
    })
  );
  await assertFails(
    bobDb.collection("tournament_lobby").doc("wrong_doc_id").set({
      ...validAliceLobby,
      uid: BOB_UID,
    })
  );

  // Invalid visibility or future timestamp fails
  await assertFails(
    bobDb.collection("tournament_lobby").doc(`${DATE_KEY}_${BOB_UID}`).set({
      ...validAliceLobby,
      uid: BOB_UID,
      visibility: "private",
    })
  );
  await assertFails(
    bobDb.collection("tournament_lobby").doc(`${DATE_KEY}_${BOB_UID}`).set({
      ...validAliceLobby,
      uid: BOB_UID,
      joinedAt: new Date(Date.now() + 60000),
    })
  );

  // Filtered public_lobby list query matches Kotlin repository and succeeds; unfiltered fails
  await assertSucceeds(
    bobDb
      .collection("tournament_lobby")
      .where("visibility", "==", "public_lobby")
      .where("dateKey", "==", DATE_KEY)
      .get()
  );
  await assertFails(bobDb.collection("tournament_lobby").get());

  // Update is blocked; cross-user delete is blocked; owner delete succeeds
  await assertFails(
    aliceDb.collection("tournament_lobby").doc(aliceRegId).update({ studentName: "Tampered" })
  );
  await assertFails(
    bobDb.collection("tournament_lobby").doc(aliceRegId).delete()
  );
  await assertSucceeds(
    aliceDb.collection("tournament_lobby").doc(aliceRegId).delete()
  );
});

test("Admin Console RBAC: users, ban enforcement, tournament settings, question bank CRUD, lobby & reward catalog", async () => {
  const ADMIN_UID = "admin_root_1";
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "manojkumar975192@gmail.com",
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );

  // 1. Admin can list & moderate students (adjust points, verify ID, ban); non-admin cannot
  await assertSucceeds(adminDb.collection("students").get());
  await assertFails(bobDb.collection("students").get());

  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).update({
      displayName: "தமிழ் மாணவர் (திருத்தம்)",
      rewardPoints: 500,
      banned: true,
      banReason: "Multiple accounts detected",
      updatedAt: nowMinus(500),
    })
  );

  // Banned student is blocked from earning points or claiming rewards
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 501,
      practiceTournamentsCompleted: 1,
      updatedAt: nowMinus(300),
    })
  );

  // Unban restores student access
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).update({
      banned: false,
      banReason: null,
      updatedAt: nowMinus(200),
    })
  );

  // 2. Live Tournament Settings (/app_config/tournament_settings)
  const validSettings = {
    startHourIst: 20,
    startMinuteIst: 30,
    entryWindowMinutes: 20,
    totalQuestions: 25,
    timeLimitMinutes: 15,
    passMark: 15,
    paused: false,
    announcement: "இன்று இரவு 8:30 PM சிறப்பு போட்டி!",
    updatedAt: nowMinus(500),
  };
  await assertFails(
    aliceDb.collection("app_config").doc("tournament_settings").set(validSettings)
  );
  await assertSucceeds(
    adminDb.collection("app_config").doc("tournament_settings").set(validSettings)
  );
  await assertSucceeds(
    aliceDb.collection("app_config").doc("tournament_settings").get()
  );

  // 3. Question Bank Admin Create, Edit & Delete (regular student cannot edit/delete)
  const adminQuestion = {
    standard: 10,
    subject: "அறிவியல்",
    category: "வகுப்பு 10 • அறிவியல்",
    difficulty: "நடுத்தரம்",
    prompt: "ஒளியின் வேகம் எவ்வளவு?",
    correctAnswer: "3 × 10^8 மீ/வி",
    wrongAnswers: ["3 × 10^6 மீ/வி", "1.5 × 10^8 மீ/வி", "3 × 10^5 மீ/வி"],
    options: ["3 × 10^6 மீ/வி", "3 × 10^8 மீ/வி", "1.5 × 10^8 மீ/வி", "3 × 10^5 மீ/வி"],
    correctIndex: 1,
    explanation: "வெற்றிடத்தில் ஒளியின் வேகம் 3 × 10^8 மீ/வி ஆகும்.",
    visibility: "public_question_bank",
    createdByUid: ADMIN_UID,
    createdAt: nowMinus(1000),
  };
  await assertSucceeds(adminDb.collection("question_bank").doc("admin_q1").set(adminQuestion));
  await assertSucceeds(
    adminDb.collection("question_bank").doc("admin_q1").update({
      difficulty: "கடினம்",
      explanation: "வெற்றிடத்தில் ஒளியின் வேகம் வினாடிக்கு 3 லட்சம் கி.மீ.",
    })
  );
  await assertFails(aliceDb.collection("question_bank").doc("admin_q1").delete());
  await assertSucceeds(adminDb.collection("question_bank").doc("admin_q1").delete());

  // 4. Lobby Admin Remove
  const aliceLobbyId = `${DATE_KEY}_${ALICE_UID}`;
  await assertSucceeds(
    aliceDb.collection("tournament_lobby").doc(aliceLobbyId).set({
      uid: ALICE_UID,
      dateKey: DATE_KEY,
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      verified: true,
      visibility: "public_lobby",
      joinedAt: nowMinus(500),
    })
  );
  await assertSucceeds(adminDb.collection("tournament_lobby").doc(aliceLobbyId).delete());

  // 5. Reward Catalog CRUD (public read, admin-only write, min 1,000 pts for non-Top-3)
  const validReward = {
    rewardId: "gc_special_100",
    title: "₹100 Special Scholarship Voucher",
    subtitle: "Redeemable for Tamil Nadu competitive exam books",
    category: "gift_card",
    pointsCost: 2000,
    badgeText: "NEW",
    requiresMonthlyTopRank: false,
    active: true,
    sortOrder: 1,
    visibility: "public_catalog",
    createdAt: nowMinus(1000),
    updatedAt: nowMinus(1000),
  };
  await assertFails(aliceDb.collection("reward_catalog").doc("gc_special_100").set(validReward));
  await assertFails(
    adminDb.collection("reward_catalog").doc("gc_too_cheap").set({
      ...validReward,
      rewardId: "gc_too_cheap",
      pointsCost: 500,
    })
  );
  await assertSucceeds(adminDb.collection("reward_catalog").doc("gc_special_100").set(validReward));
  await assertSucceeds(
    aliceDb.collection("reward_catalog").where("visibility", "==", "public_catalog").get()
  );
  await assertSucceeds(
    adminDb.collection("reward_catalog").doc("gc_special_100").update({
      pointsCost: 1500,
      active: false,
      updatedAt: nowMinus(400),
    })
  );
  await assertSucceeds(adminDb.collection("reward_catalog").doc("gc_special_100").delete());

  // 6. Admin Reward Claims CollectionGroup Review & Fulfillment
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).collection("reward_claims").doc("claim_admin_1").set({
      uid: ALICE_UID,
      rewardId: "gc_bookstore_5",
      rewardTitle: "₹50 புத்தக வவுச்சர்",
      rewardCategory: "gift_card",
      pointsCost: 1000,
      cashValueRupees: 50,
      claimCode: "GKL-2026-ADMIN1",
      status: "confirmed",
      monthKey: MONTH_KEY,
      claimedAt: nowMinus(800),
    })
  );
  await assertFails(bobDb.collectionGroup("reward_claims").get());
  await assertSucceeds(adminDb.collectionGroup("reward_claims").get());
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).collection("reward_claims").doc("claim_admin_1").update({
      status: "issued",
    })
  );
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("reward_claims").doc("claim_admin_1").update({
      status: "issued",
    })
  );
});

test("Admin User CRUD: profile edit, monthly-synced points, ID verification, ban blocks, audit logs, and co-admins", async () => {
  const adminDb = testEnv
    .authenticatedContext("admin_owner_uid", {
      email: "manojkumar975192@gmail.com",
      email_verified: true,
    })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "co.admin.bob@example.com",
    email_verified: true,
  }).firestore();

  // Seed Alice's student profile
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );

  // 1. Admin creates initial monthly_rankings entry while adjusting points (+75 pts)
  const aliceMonthlyId = `${MONTH_KEY}_${ALICE_UID}`;
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 125,
      updatedAt: nowMinus(500),
    })
  );
  await assertSucceeds(
    adminDb.collection("monthly_rankings").doc(aliceMonthlyId).set({
      uid: ALICE_UID,
      monthKey: MONTH_KEY,
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி, சென்னை",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      monthlyScore: 75,
      tournamentsPlayed: 0,
      totalDurationMillis: 0,
      visibility: "public_leaderboard",
      lastSubmittedAt: nowMinus(500),
      createdAt: nowMinus(500),
      updatedAt: nowMinus(500),
    })
  );

  // Non-admin (Bob) CANNOT create or update Alice's monthly_rankings
  await assertFails(
    bobDb.collection("monthly_rankings").doc(aliceMonthlyId).update({
      monthlyScore: 9999,
      updatedAt: nowMinus(400),
    })
  );

  // 2. Admin edits student profile (Name, School, Grade) and syncs monthly_rankings display fields
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).update({
      displayName: "அரவிந்த் குமார்",
      schoolName: "அரசு மாதிரி மேல்நிலைப் பள்ளி, மதுரை",
      gradeLevel: "மேல்நிலைப் பள்ளி",
      updatedAt: nowMinus(400),
    })
  );
  await assertSucceeds(
    adminDb.collection("monthly_rankings").doc(aliceMonthlyId).update({
      studentName: "அரவிந்த் குமார்",
      schoolName: "அரசு மாதிரி மேல்நிலைப் பள்ளி, மதுரை",
      gradeLevel: "மேல்நிலைப் பள்ளி",
      monthlyScore: 100, // Admin also deducts/adjusts monthly score freely
      updatedAt: nowMinus(350),
    })
  );

  // 4. Admin records immutable audit log entry
  const auditId = "audit_points_001";
  const validAuditLog = {
    logId: auditId,
    actionType: "adjust_points",
    adminUid: "admin_owner_uid",
    adminEmail: "manojkumar975192@gmail.com",
    targetUid: ALICE_UID,
    targetName: "அரவிந்த் குமார்",
    summary: "Adjusted points by +75 (50 -> 125) and synced Monthly Top 100",
    reason: "District quiz tie-breaker bonus",
    pointsDelta: 75,
    previousPoints: 50,
    newPoints: 125,
    monthlySynced: true,
    createdAt: nowMinus(200),
  };
  await assertFails(aliceDb.collection("admin_audit_logs").doc(auditId).set(validAuditLog));
  await assertFails(aliceDb.collection("admin_audit_logs").get());
  await assertSucceeds(adminDb.collection("admin_audit_logs").doc(auditId).set(validAuditLog));
  await assertSucceeds(adminDb.collection("admin_audit_logs").get());

  // Audit logs MUST be immutable even for admins
  await assertFails(
    adminDb.collection("admin_audit_logs").doc(auditId).update({ reason: "Tampered" })
  );
  await assertFails(adminDb.collection("admin_audit_logs").doc(auditId).delete());

  // 5. Admin bans Alice with bannedAt timestamp; banned student writes MUST FAIL across collections
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).update({
      banned: true,
      banReason: "Repeated tournament rule violation",
      bannedAt: nowMinus(150),
      updatedAt: nowMinus(150),
    })
  );

  await assertFails(
    aliceDb.collection("tournament_lobby").doc(`${DATE_KEY}_${ALICE_UID}`).set({
      uid: ALICE_UID,
      dateKey: DATE_KEY,
      studentName: "அரவிந்த் குமார்",
      schoolName: "அரசு மாதிரி மேல்நிலைப் பள்ளி, மதுரை",
      gradeLevel: "மேல்நிலைப் பள்ளி",
      verified: true,
      visibility: "public_lobby",
      joinedAt: nowMinus(100),
    })
  );
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("practice_attempts").doc("prac_banned_1").set({
      attemptId: "prac_banned_1",
      uid: ALICE_UID,
      dateKey: DATE_KEY,
      modeLabel: "வகுப்பு 10 பயிற்சி",
      score: 8,
      correctCount: 8,
      wrongCount: 2,
      unansweredCount: 0,
      totalQuestions: 10,
      durationMillis: 90000,
      pointsEarned: 1,
      createdAt: nowMinus(100),
    })
  );
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("support_messages").doc("msg_banned_1").set({
      messageId: "msg_banned_1",
      uid: ALICE_UID,
      senderRole: "student",
      topic: "Account",
      body: "Testing banned block",
      status: "sent",
      createdAt: nowMinus(100),
    })
  );

  // Admin unbans Alice -> writes work again
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).update({
      banned: false,
      banReason: null,
      bannedAt: null,
      updatedAt: nowMinus(100),
    })
  );
  await assertSucceeds(
    aliceDb.collection("tournament_lobby").doc(`${DATE_KEY}_${ALICE_UID}`).set({
      uid: ALICE_UID,
      dateKey: DATE_KEY,
      studentName: "அரவிந்த் குமார்",
      schoolName: "அரசு மாதிரி மேல்நிலைப் பள்ளி, மதுரை",
      gradeLevel: "மேல்நிலைப் பள்ளி",
      verified: true,
      visibility: "public_lobby",
      joinedAt: nowMinus(50),
    })
  );

  // 6. Co-admin registry (/admins/{uid}) RBAC & self-delete guard
  const bobAdminPayload = {
    uid: BOB_UID,
    email: "co.admin.bob@example.com",
    displayName: "Co-Admin Bob",
    addedByUid: "admin_owner_uid",
    createdAt: nowMinus(100),
  };
  await assertFails(bobDb.collection("admins").doc(BOB_UID).set({
    ...bobAdminPayload,
    addedByUid: BOB_UID,
  }));
  await assertSucceeds(adminDb.collection("admins").doc(BOB_UID).set(bobAdminPayload));

  // Bob now has admin read/moderation permissions
  await assertSucceeds(bobDb.collection("students").get());
  await assertSucceeds(
    bobDb.collection("students").doc(ALICE_UID).update({
      schoolName: "அரசு மேல்நிலைப் பள்ளி, திருச்சி",
      updatedAt: nowMinus(40),
    })
  );

  // Bob CANNOT delete his own /admins/{bobUid} document
  await assertFails(bobDb.collection("admins").doc(BOB_UID).delete());

  // Root owner removes Bob -> Bob loses admin permissions immediately
  await assertSucceeds(adminDb.collection("admins").doc(BOB_UID).delete());
  await assertFails(bobDb.collection("students").get());
});

test("Admin Duplicate Users: create/clone/batch, tournament lobby enrollment, controlled score submission & isolation", async () => {
  const adminUid = "admin_owner_uid";
  const adminDb = testEnv
    .authenticatedContext(adminUid, {
      email: "manojkumar975192@gmail.com",
      email_verified: true,
    })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Seed real student Alice
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );

  // Real student CANNOT self-flag managedByAdmin: true
  await assertFails(
    testEnv
      .authenticatedContext(BOB_UID)
      .firestore()
      .collection("students")
      .doc(BOB_UID)
      .set({
        ...validStudentPayload(BOB_UID),
        managedByAdmin: true,
        createdByAdminUid: BOB_UID,
      })
  );

  const dupUid = "dup_tn_001";
  const dupPayload = {
    ...validStudentPayload(dupUid),
    displayName: "காவ்யா சுப்பிரமணியன்",
    schoolName: "அரசு மேல்நிலைப் பள்ளி, கோயம்புத்தூர்",
    rewardPoints: 100,
    managedByAdmin: true,
    clonedFromUid: ALICE_UID,
    createdByAdminUid: adminUid,
  };

  // Non-admin CANNOT create a duplicate user
  await assertFails(aliceDb.collection("students").doc(dupUid).set(dupPayload));

  // Admin CANNOT create a managed user without dup_ prefix
  await assertFails(
    adminDb.collection("students").doc("fake_non_dup_uid").set({
      ...dupPayload,
      uid: "fake_non_dup_uid",
    })
  );

  // Admin atomically creates dup_tn_001 AND enrolls them into tournament_lobby in one WriteBatch
  const createBatch = adminDb.batch();
  createBatch.set(adminDb.collection("students").doc(dupUid), dupPayload);
  createBatch.set(adminDb.collection("tournament_lobby").doc(`${DATE_KEY}_${dupUid}`), {
    uid: dupUid,
    dateKey: DATE_KEY,
    studentName: dupPayload.displayName,
    schoolName: dupPayload.schoolName,
    gradeLevel: dupPayload.gradeLevel,
    verified: true,
    visibility: "public_lobby",
    joinedAt: nowMinus(500),
  });
  createBatch.set(adminDb.collection("admin_audit_logs").doc("audit_dup_create_01"), {
    logId: "audit_dup_create_01",
    actionType: "create_duplicate_user",
    adminUid,
    adminEmail: "manojkumar975192@gmail.com",
    targetUid: dupUid,
    targetName: dupPayload.displayName,
    summary: "Created admin-managed duplicate user and enrolled in 8:00 PM Lobby",
    reason: null,
    pointsDelta: 0,
    previousPoints: 0,
    newPoints: 100,
    monthlySynced: false,
    createdAt: nowMinus(500),
  });
  await assertSucceeds(createBatch.commit());

  // Admin CANNOT enroll a real non-managed student (Alice) via the managed-user lobby rule
  await assertFails(
    adminDb.collection("tournament_lobby").doc(`${DATE_KEY}_${ALICE_UID}`).set({
      uid: ALICE_UID,
      dateKey: DATE_KEY,
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி, சென்னை",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      verified: true,
      visibility: "public_lobby",
      joinedAt: nowMinus(450),
    })
  );

  // Non-admin CANNOT submit a tournament score for a duplicate user
  const dupSubmissionId = `${DATE_KEY}_${dupUid}`;
  const validDupSubmission = {
    uid: dupUid,
    dateKey: DATE_KEY,
    monthKey: MONTH_KEY,
    studentName: dupPayload.displayName,
    schoolName: dupPayload.schoolName,
    gradeLevel: dupPayload.gradeLevel,
    score: 16.5,
    correctCount: 17,
    wrongCount: 2,
    unansweredCount: 1,
    totalQuestions: 20,
    passed: true,
    rank: 2,
    durationMillis: 245000,
    pointsEarned: 50,
    visibility: "public_leaderboard",
    submittedAt: nowMinus(400),
  };
  await assertFails(
    aliceDb.collection("tournament_submissions").doc(dupSubmissionId).set(validDupSubmission)
  );

  // Admin CANNOT submit a forged tournament score for real student Alice
  await assertFails(
    adminDb.collection("tournament_submissions").doc(`${DATE_KEY}_${ALICE_UID}`).set({
      ...validDupSubmission,
      uid: ALICE_UID,
    })
  );

  // Admin CAN submit controlled tournament score + monthly sync + student stats + audit log for dup_tn_001
  const scoreBatch = adminDb.batch();
  scoreBatch.set(
    adminDb.collection("tournament_submissions").doc(dupSubmissionId),
    validDupSubmission
  );
  scoreBatch.set(adminDb.collection("monthly_rankings").doc(`${MONTH_KEY}_${dupUid}`), {
    uid: dupUid,
    monthKey: MONTH_KEY,
    studentName: dupPayload.displayName,
    schoolName: dupPayload.schoolName,
    gradeLevel: dupPayload.gradeLevel,
    monthlyScore: 50,
    tournamentsPlayed: 1,
    totalDurationMillis: 245000,
    visibility: "public_leaderboard",
    lastSubmittedAt: nowMinus(400),
    createdAt: nowMinus(400),
    updatedAt: nowMinus(400),
  });
  scoreBatch.update(adminDb.collection("students").doc(dupUid), {
    rewardPoints: 150,
    totalScore: 17,
    tournamentsCompleted: 1,
    currentStreak: 1,
    bestStreak: 1,
    lastPlayedDate: DATE_KEY,
    updatedAt: nowMinus(400),
  });
  scoreBatch.set(adminDb.collection("admin_audit_logs").doc("audit_dup_score_01"), {
    logId: "audit_dup_score_01",
    actionType: "submit_duplicate_score",
    adminUid,
    adminEmail: "manojkumar975192@gmail.com",
    targetUid: dupUid,
    targetName: dupPayload.displayName,
    summary: "Posted tournament score 16.5/20 (+50 pts) to Daily & Monthly Top 100",
    reason: null,
    pointsDelta: 50,
    previousPoints: 100,
    newPoints: 150,
    monthlySynced: true,
    createdAt: nowMinus(400),
  });
  await assertSucceeds(scoreBatch.commit());

  // Students can read duplicate user seamlessly in public lobby and leaderboards
  await assertSucceeds(
    aliceDb.collection("tournament_lobby").where("visibility", "==", "public_lobby").get()
  );
  await assertSucceeds(
    aliceDb.collection("tournament_submissions").where("visibility", "==", "public_leaderboard").get()
  );

  // Admin can delete managed duplicate user and lobby entry
  await assertSucceeds(adminDb.collection("tournament_lobby").doc(`${DATE_KEY}_${dupUid}`).delete());
  await assertSucceeds(adminDb.collection("students").doc(dupUid).delete());
});

test("Referral Reward (+100 pts per qualified friend): unique codes, no self-referral, first-quiz proof, atomic settlement & anti-double-claim", async () => {
  const CHARLIE_UID = "charlie_student_3";
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const ALICE_CODE = "GKL7K4M9P";

  // Seed Alice (referrer), Bob (friend 1), and Charlie (friend 2)
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set({
      ...validStudentPayload(ALICE_UID),
      displayName: "அருண் குமார்",
      referralCode: ALICE_CODE,
    })
  );
  await assertSucceeds(
    bobDb.collection("students").doc(BOB_UID).set({
      ...validStudentPayload(BOB_UID),
      displayName: "பிரியா மாணவர்",
    })
  );
  await assertSucceeds(
    charlieDb.collection("students").doc(CHARLIE_UID).set({
      ...validStudentPayload(CHARLIE_UID),
      displayName: "கார்த்திக் மாணவர்",
    })
  );

  // Unauthenticated access to referral_codes and referrals MUST FAIL
  await assertFails(unauthDb.collection("referral_codes").doc(ALICE_CODE).get());
  await assertFails(unauthDb.collection("referrals").doc(BOB_UID).get());

  // Alice registers her unique referral code; Bob cannot list all referral codes (anti-scraping)
  await assertSucceeds(
    aliceDb.collection("referral_codes").doc(ALICE_CODE).set({
      code: ALICE_CODE,
      ownerUid: ALICE_UID,
      ownerName: "அருண் குமார்",
      createdAt: nowMinus(1000),
    })
  );
  await assertFails(bobDb.collection("referral_codes").get());
  await assertSucceeds(bobDb.collection("referral_codes").doc(ALICE_CODE).get());

  // Action G: Legacy student (Bob without referralCode) can backfill referralCode once
  await assertSucceeds(
    bobDb.collection("students").doc(BOB_UID).update({
      referralCode: "GKL9B2N4Q",
      updatedAt: nowMinus(950),
    })
  );
  // Second referralCode overwrite MUST FAIL
  await assertFails(
    bobDb.collection("students").doc(BOB_UID).update({
      referralCode: "GKL8C3P5R",
      updatedAt: nowMinus(940),
    })
  );

  // Self-referral MUST FAIL
  await assertFails(
    aliceDb.collection("referrals").doc(ALICE_UID).set({
      referredUid: ALICE_UID,
      referredName: "அருண் குமார்",
      referrerUid: ALICE_UID,
      referrerName: "அருண் குமார்",
      referralCode: ALICE_CODE,
      status: "pending",
      rewardPoints: 100,
      createdAt: nowMinus(900),
    })
  );

  // Applying a nonexistent referral code MUST FAIL
  await assertFails(
    bobDb.collection("referrals").doc(BOB_UID).set({
      referredUid: BOB_UID,
      referredName: "பிரியா மாணவர்",
      referrerUid: ALICE_UID,
      referrerName: "அருண் குமார்",
      referralCode: "GKL000000",
      status: "pending",
      rewardPoints: 100,
      createdAt: nowMinus(900),
    })
  );

  // Bob checks his own referral doc before creating (allowed even when non-existent)
  await assertSucceeds(bobDb.collection("referrals").doc(BOB_UID).get());

  // Bob applies Alice's valid code (pending)
  await assertSucceeds(
    bobDb.collection("referrals").doc(BOB_UID).set({
      referredUid: BOB_UID,
      referredName: "பிரியா மாணவர்",
      referrerUid: ALICE_UID,
      referrerName: "அருண் குமார்",
      referralCode: ALICE_CODE,
      status: "pending",
      rewardPoints: 100,
      createdAt: nowMinus(800),
    })
  );

  // Bob CANNOT qualify before completing his first quiz!
  await assertFails(
    bobDb.collection("referrals").doc(BOB_UID).update({
      status: "qualified",
      qualifiedAt: nowMinus(750),
    })
  );

  // Alice CANNOT credit points while Bob's referral is still pending!
  const prematureBatch = aliceDb.batch();
  prematureBatch.update(aliceDb.collection("referrals").doc(BOB_UID), {
    status: "credited",
    creditedAt: nowMinus(700),
  });
  prematureBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 150,
    referralCount: 1,
    referralPointsEarned: 100,
    lastCreditedReferralUid: BOB_UID,
    updatedAt: nowMinus(700),
  });
  await assertFails(prematureBatch.commit());

  // Bob completes his first Small Practice Quiz (+1 pt, practiceTournamentsCompleted = 1)
  await assertSucceeds(
    bobDb.collection("students").doc(BOB_UID).update({
      rewardPoints: 51,
      practiceTournamentsCompleted: 1,
      updatedAt: nowMinus(600),
    })
  );

  // Now Bob qualifies his pending referral!
  await assertSucceeds(
    bobDb.collection("referrals").doc(BOB_UID).update({
      status: "qualified",
      qualifiedAt: nowMinus(550),
    })
  );

  // Alice queries her referrals list (scoped to referrerUid == ALICE_UID)
  await assertSucceeds(
    aliceDb.collection("referrals").where("referrerUid", "==", ALICE_UID).get()
  );
  // Charlie cannot read Bob's referral doc or list all referrals
  await assertFails(charlieDb.collection("referrals").doc(BOB_UID).get());
  await assertFails(charlieDb.collection("referrals").get());

  // Alice CANNOT inflate points by +200 on a single referral
  const inflateBatch = aliceDb.batch();
  inflateBatch.update(aliceDb.collection("referrals").doc(BOB_UID), {
    status: "credited",
    creditedAt: nowMinus(500),
  });
  inflateBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 250,
    referralCount: 1,
    referralPointsEarned: 100,
    lastCreditedReferralUid: BOB_UID,
    updatedAt: nowMinus(500),
  });
  await assertFails(inflateBatch.commit());

  // Alice atomically credits +100 pts and marks Bob's referral credited!
  const creditBobBatch = aliceDb.batch();
  creditBobBatch.update(aliceDb.collection("referrals").doc(BOB_UID), {
    status: "credited",
    creditedAt: nowMinus(450),
  });
  creditBobBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 150,
    referralCount: 1,
    referralPointsEarned: 100,
    lastCreditedReferralUid: BOB_UID,
    updatedAt: nowMinus(450),
  });
  await assertSucceeds(creditBobBatch.commit());

  // Double-claiming Bob's already-credited referral MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 250,
      referralCount: 2,
      referralPointsEarned: 200,
      lastCreditedReferralUid: BOB_UID,
      updatedAt: nowMinus(400),
    })
  );

  // Unlimited referrals: Charlie also uses Alice's code, finishes his first quiz, and Alice earns another +100 pts (150 -> 250)!
  await assertSucceeds(
    charlieDb.collection("referrals").doc(CHARLIE_UID).set({
      referredUid: CHARLIE_UID,
      referredName: "கார்த்திக் மாணவர்",
      referrerUid: ALICE_UID,
      referrerName: "அருண் குமார்",
      referralCode: ALICE_CODE,
      status: "pending",
      rewardPoints: 100,
      createdAt: nowMinus(350),
    })
  );
  await assertSucceeds(
    charlieDb.collection("students").doc(CHARLIE_UID).update({
      rewardPoints: 51,
      practiceTournamentsCompleted: 1,
      updatedAt: nowMinus(300),
    })
  );
  await assertSucceeds(
    charlieDb.collection("referrals").doc(CHARLIE_UID).update({
      status: "qualified",
      qualifiedAt: nowMinus(250),
    })
  );
  const creditCharlieBatch = aliceDb.batch();
  creditCharlieBatch.update(aliceDb.collection("referrals").doc(CHARLIE_UID), {
    status: "credited",
    creditedAt: nowMinus(200),
  });
  creditCharlieBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 250,
    referralCount: 2,
    referralPointsEarned: 200,
    lastCreditedReferralUid: CHARLIE_UID,
    updatedAt: nowMinus(200),
  });
  await assertSucceeds(creditCharlieBatch.commit());
});




