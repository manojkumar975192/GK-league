const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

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

function phoneHashFor(digits) {
  return crypto.createHash("sha256").update(`gk_phone_v1:${digits}`).digest("hex");
}

function phoneRegistryPayload(hash, uid, verified, ts = nowMinus(1000)) {
  return {
    phoneHash: hash,
    uid,
    verified,
    createdAt: ts,
    updatedAt: ts,
  };
}

async function seedVerifiedPhone(uid, digits = "9876543210") {
  const hash = phoneHashFor(digits);
  const ts = nowMinus(1500);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("phone_registry").doc(hash).set(phoneRegistryPayload(hash, uid, true, ts));
    await db.collection("students").doc(uid).update({
      phoneNumber: digits,
      phoneHash: hash,
      phoneVerified: true,
      phoneVerifiedAt: ts,
      updatedAt: ts,
    });
  });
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

  // Action A: Official tournament finish stats MUST be atomic with attempts/{DATE_KEY} and keep rewardPoints unchanged (settled at Result Time)
  const answers20 = Array.from({ length: 20 }, (_, idx) => (idx < 18 ? idx % 4 : -1));
  const actionABatch = aliceDb.batch();
  actionABatch.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("attempts").doc(DATE_KEY),
    {
      dateKey: DATE_KEY,
      score: 16.0,
      correctCount: 16,
      wrongCount: 0,
      unansweredCount: 4,
      totalQuestions: 20,
      passed: true,
      rank: 1,
      durationMillis: 300000,
      pointsEarned: 0,
      pointsAllocated: false,
      selectedAnswers: answers20,
      createdAt: nowMinus(1000),
    }
  );
  actionABatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 50,
    totalScore: 16,
    tournamentsCompleted: 1,
    currentStreak: 1,
    bestStreak: 1,
    lastPlayedDate: DATE_KEY,
    categoryStats: { "தமிழ் இலக்கியம்": { correct: 10, total: 12 } },
    updatedAt: nowMinus(1000),
  });
  await assertSucceeds(actionABatch.commit());

  // Action A cheating (inflating rewardPoints directly on exam submit or standalone without attempt doc) MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 100,
      totalScore: 30,
      tournamentsCompleted: 2,
      currentStreak: 2,
      bestStreak: 2,
      lastPlayedDate: "2026-11-26",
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

  // Action D: Edit Profile with optional profilePictureUrl, atomic unique phone_registry reservation, and address succeeds
  const alicePhoneHash = phoneHashFor("9876543210");
  const profileTs = nowMinus(300);
  const profileBatch = aliceDb.batch();
  profileBatch.set(
    aliceDb.collection("phone_registry").doc(alicePhoneHash),
    phoneRegistryPayload(alicePhoneHash, ALICE_UID, false, profileTs)
  );
  profileBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    displayName: "காவ்யா மாணவர்",
    schoolName: "அரசு மாதிரிப் பள்ளி, சென்னை",
    gradeLevel: "மேல்நிலைப் பள்ளி",
    phoneNumber: "9876543210",
    phoneHash: alicePhoneHash,
    address: "12, அண்ணா சாலை, தேனாம்பேட்டை, சென்னை - 600018",
    profilePictureUrl: "preset:scholar",
    updatedAt: profileTs,
  });
  await assertSucceeds(profileBatch.commit());

  // Action D with invalid short address (< 10 chars) MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      address: "Short",
      updatedAt: nowMinus(250),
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
  // Practice tournament +2 pts pass update on existing monthly_rankings succeeds
  await assertSucceeds(
    aliceDb.collection("monthly_rankings").doc(monthlyId).update({
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      monthlyScore: 72,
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
      monthlyScore: 77,
      tournamentsPlayed: 2,
      totalDurationMillis: 1650000,
      lastSubmittedAt: nowMinus(300),
      updatedAt: nowMinus(300),
    })
  );
  // First-time practice-only monthly_rankings create (+2 pts pass, tournamentsPlayed = 0) succeeds for Bob
  const bobMonthlyId = `${MONTH_KEY}_${BOB_UID}`;
  await assertSucceeds(
    bobDb.collection("monthly_rankings").doc(bobMonthlyId).set({
      uid: BOB_UID,
      monthKey: MONTH_KEY,
      studentName: "மாணவர் 2",
      schoolName: "அரசு பள்ளி",
      gradeLevel: "கல்லூரி",
      monthlyScore: 2,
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

  // Verify Alice's unique phone via SMS OTP before claiming >= 1,000 pt prizes or cash payouts
  await seedVerifiedPhone(ALICE_UID, "9876543210");

  // Valid >= 1,000 pt (₹50) gift card claim with phoneNumber and deliveryAddress succeeds
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).collection("reward_claims").doc("claim_1").set({
      uid: ALICE_UID,
      rewardId: "gc_bookstore_5",
      rewardTitle: "₹50 தமிழ் & கல்வி புத்தக வவுச்சர்",
      rewardCategory: "gift_card",
      pointsCost: 1000,
      cashValueRupees: 50,
      phoneNumber: "9876543210",
      deliveryAddress: "12, அண்ணா சாலை, தேனாம்பேட்டை, சென்னை - 600018",
      claimCode: "GKL-2026-9AF42",
      status: "confirmed",
      monthKey: MONTH_KEY,
      claimedAt: nowMinus(1000),
    })
  );

  // Valid >= 1,000 pt (₹50) UPI cash payout claim with phoneNumber and deliveryAddress succeeds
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
      phoneNumber: "9876543210",
      deliveryAddress: "12, அண்ணா சாலை, தேனாம்பேட்டை, சென்னை - 600018",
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

  // Action E: First practice completion (pass >= 6/10) MUST be atomic with practice_attempts receipt and updates dailyPointsEarned
  const passAttempt1 = {
    attemptId: "prac_pass_01",
    uid: ALICE_UID,
    dateKey: DATE_KEY,
    modeLabel: "சிறிய பயிற்சிப் போட்டி • சமச்சீர் (6–12)",
    score: 7.75,
    correctCount: 8,
    wrongCount: 1,
    unansweredCount: 1,
    totalQuestions: 10,
    passed: true,
    durationMillis: 180000,
    pointsEarned: 2,
    createdAt: nowMinus(1000),
  };
  const pracBatch1 = aliceDb.batch();
  pracBatch1.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("practice_attempts").doc("prac_pass_01"),
    passAttempt1
  );
  pracBatch1.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 52,
    practiceTournamentsCompleted: 1,
    lastPracticeAttemptId: "prac_pass_01",
    dailyPointsDate: DATE_KEY,
    dailyPointsEarned: 2,
    updatedAt: nowMinus(1000),
  });
  await assertSucceeds(pracBatch1.commit());

  // Action E: Second practice completion (fail < 6/10) credits 0 pts and increments count atomically with failed receipt
  const failAttempt2 = {
    attemptId: "prac_fail_02",
    uid: ALICE_UID,
    dateKey: DATE_KEY,
    modeLabel: "சிறிய பயிற்சிப் போட்டி • சமச்சீர் (6–12)",
    score: 3.0,
    correctCount: 4,
    wrongCount: 4,
    unansweredCount: 2,
    totalQuestions: 10,
    passed: false,
    durationMillis: 150000,
    pointsEarned: 0,
    createdAt: nowMinus(900),
  };
  const pracBatch2 = aliceDb.batch();
  pracBatch2.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("practice_attempts").doc("prac_fail_02"),
    failAttempt2
  );
  pracBatch2.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 52,
    practiceTournamentsCompleted: 2,
    lastPracticeAttemptId: "prac_fail_02",
    updatedAt: nowMinus(900),
  });
  await assertSucceeds(pracBatch2.commit());

  // Anti-cheat: Attempting to credit +5 points via Action E MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 57,
      practiceTournamentsCompleted: 3,
      lastPracticeAttemptId: "prac_cheat_03",
      dailyPointsDate: DATE_KEY,
      dailyPointsEarned: 7,
      updatedAt: nowMinus(800),
    })
  );

  // Anti-cheat: Jumping practiceTournamentsCompleted by +2 MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 54,
      practiceTournamentsCompleted: 4,
      lastPracticeAttemptId: "prac_cheat_04",
      dailyPointsDate: DATE_KEY,
      dailyPointsEarned: 4,
      updatedAt: nowMinus(700),
    })
  );

  const validPracticeAttempt = {
    attemptId: "prac_session_01",
    uid: ALICE_UID,
    dateKey: DATE_KEY,
    modeLabel: "சிறிய பயிற்சிப் போட்டி • சமச்சீர் (6–12)",
    score: 7.75,
    correctCount: 8,
    wrongCount: 1,
    unansweredCount: 1,
    totalQuestions: 10,
    passed: true,
    durationMillis: 240000,
    pointsEarned: 2,
    createdAt: nowMinus(600),
  };

  // Valid 10-question, 5-minute, pass-gated +2-point practice attempt receipt succeeds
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

  // Claiming pointsEarned > 2 MUST FAIL
  await assertFails(
    aliceDb
      .collection("students")
      .doc(ALICE_UID)
      .collection("practice_attempts")
      .doc("prac_bad_pts")
      .set({ ...validPracticeAttempt, attemptId: "prac_bad_pts", pointsEarned: 5 })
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
  await seedVerifiedPhone(ALICE_UID, "9876543210");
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

  // Bob completes his first Small Practice Quiz (+2 pts pass, atomic with practice_attempts receipt)
  const bobPracBatch = bobDb.batch();
  bobPracBatch.set(
    bobDb.collection("students").doc(BOB_UID).collection("practice_attempts").doc("bob_prac_1"),
    {
      attemptId: "bob_prac_1",
      uid: BOB_UID,
      dateKey: DATE_KEY,
      modeLabel: "சிறிய பயிற்சிப் போட்டி • சமச்சீர் (6–12)",
      score: 7.75,
      correctCount: 8,
      wrongCount: 1,
      unansweredCount: 1,
      totalQuestions: 10,
      passed: true,
      durationMillis: 160000,
      pointsEarned: 2,
      createdAt: nowMinus(600),
    }
  );
  bobPracBatch.update(bobDb.collection("students").doc(BOB_UID), {
    rewardPoints: 52,
    practiceTournamentsCompleted: 1,
    lastPracticeAttemptId: "bob_prac_1",
    dailyPointsDate: DATE_KEY,
    dailyPointsEarned: 2,
    updatedAt: nowMinus(600),
  });
  await assertSucceeds(bobPracBatch.commit());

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
    dailyPointsDate: DATE_KEY,
    dailyPointsEarned: 200,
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
    dailyPointsDate: DATE_KEY,
    dailyPointsEarned: 100,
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
      dailyPointsDate: DATE_KEY,
      dailyPointsEarned: 200,
      updatedAt: nowMinus(400),
    })
  );

  // Unlimited referrals (within 500/day cap): Charlie also uses Alice's code, finishes his first quiz, and Alice earns another +100 pts (150 -> 250)!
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
  const charliePracBatch = charlieDb.batch();
  charliePracBatch.set(
    charlieDb.collection("students").doc(CHARLIE_UID).collection("practice_attempts").doc("charlie_prac_1"),
    {
      attemptId: "charlie_prac_1",
      uid: CHARLIE_UID,
      dateKey: DATE_KEY,
      modeLabel: "சிறிய பயிற்சிப் போட்டி • சமச்சீர் (6–12)",
      score: 7.75,
      correctCount: 8,
      wrongCount: 1,
      unansweredCount: 1,
      totalQuestions: 10,
      passed: true,
      durationMillis: 160000,
      pointsEarned: 2,
      createdAt: nowMinus(300),
    }
  );
  charliePracBatch.update(charlieDb.collection("students").doc(CHARLIE_UID), {
    rewardPoints: 52,
    practiceTournamentsCompleted: 1,
    lastPracticeAttemptId: "charlie_prac_1",
    dailyPointsDate: DATE_KEY,
    dailyPointsEarned: 2,
    updatedAt: nowMinus(300),
  });
  await assertSucceeds(charliePracBatch.commit());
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
    dailyPointsDate: DATE_KEY,
    dailyPointsEarned: 200,
    updatedAt: nowMinus(200),
  });
  await assertSucceeds(creditCharlieBatch.commit());
});

test("Deferred Result-Time tournament points settlement and custom admin result time", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_owner_uid", {
      email: "manojkumar975192@gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );

  // Admin can configure custom Result Time (default 21:30 IST or custom hour/minute)
  await assertSucceeds(
    adminDb.collection("app_config").doc("tournament_settings").set({
      startHourIst: 20,
      startMinuteIst: 0,
      entryWindowMinutes: 15,
      resultHourIst: 21,
      resultMinuteIst: 30,
      totalQuestions: 20,
      timeLimitMinutes: 10,
      passMark: 12.0,
      paused: false,
      updatedAt: nowMinus(1200),
    })
  );

  const answers20 = Array.from({ length: 20 }, (_, idx) => (idx < 18 ? idx % 4 : -1));
  const questions20 = validDailyTournamentPayload(ALICE_UID, 20).questions;
  const subId = `${DATE_KEY}_${ALICE_UID}`;
  const monthlyId = `${MONTH_KEY}_${ALICE_UID}`;

  // 1. Provisional submission during tournament window records pointsEarned: 0 and pointsAllocated: false
  await assertSucceeds(
    aliceDb.collection("tournament_submissions").doc(subId).set({
      uid: ALICE_UID,
      dateKey: DATE_KEY,
      monthKey: MONTH_KEY,
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      score: 16.0,
      correctCount: 16,
      wrongCount: 0,
      unansweredCount: 4,
      totalQuestions: 20,
      passed: true,
      rank: 1,
      durationMillis: 300000,
      pointsEarned: 0,
      pointsAllocated: false,
      visibility: "public_leaderboard",
      submittedAt: nowMinus(1000),
    })
  );

  const submitBatch = aliceDb.batch();
  submitBatch.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("attempts").doc(DATE_KEY),
    {
      dateKey: DATE_KEY,
      score: 16.0,
      correctCount: 16,
      wrongCount: 0,
      unansweredCount: 4,
      totalQuestions: 20,
      passed: true,
      rank: 1,
      durationMillis: 300000,
      pointsEarned: 0,
      pointsAllocated: false,
      selectedAnswers: answers20,
      questions: questions20,
      createdAt: nowMinus(1000),
    }
  );
  submitBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 50,
    totalScore: 16,
    tournamentsCompleted: 1,
    currentStreak: 1,
    bestStreak: 1,
    lastPlayedDate: DATE_KEY,
    categoryStats: {},
    updatedAt: nowMinus(950),
  });
  await assertSucceeds(submitBatch.commit());

  await assertSucceeds(
    aliceDb.collection("monthly_rankings").doc(monthlyId).set({
      uid: ALICE_UID,
      monthKey: MONTH_KEY,
      studentName: "தமிழ் மாணவர்",
      schoolName: "அரசு மேல்நிலைப் பள்ளி",
      gradeLevel: "உயர்நிலைப் பள்ளி",
      monthlyScore: 0,
      tournamentsPlayed: 1,
      totalDurationMillis: 300000,
      visibility: "public_leaderboard",
      lastSubmittedAt: nowMinus(1000),
      createdAt: nowMinus(1000),
      updatedAt: nowMinus(1000),
    })
  );

  // 2. At Result Time (9:30 PM IST), atomic one-time settlement updates attempt, submission, student rewardPoints, dailyPointsEarned, and monthlyScore
  const settleBatch = aliceDb.batch();
  settleBatch.update(
    aliceDb.collection("students").doc(ALICE_UID).collection("attempts").doc(DATE_KEY),
    {
      rank: 1,
      pointsEarned: 50,
      pointsAllocated: true,
    }
  );
  settleBatch.update(aliceDb.collection("tournament_submissions").doc(subId), {
    rank: 1,
    pointsEarned: 50,
    pointsAllocated: true,
  });
  settleBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 100, // 50 initial + 50 tournament rank reward
    dailyPointsDate: DATE_KEY,
    dailyPointsEarned: 50,
    updatedAt: nowMinus(500),
  });
  settleBatch.update(aliceDb.collection("monthly_rankings").doc(monthlyId), {
    studentName: "தமிழ் மாணவர்",
    schoolName: "அரசு மேல்நிலைப் பள்ளி",
    gradeLevel: "உயர்நிலைப் பள்ளி",
    monthlyScore: 50,
    tournamentsPlayed: 1,
    totalDurationMillis: 300000,
    lastSubmittedAt: nowMinus(500),
    updatedAt: nowMinus(500),
  });
  await assertSucceeds(settleBatch.commit());

  // 3. Re-settling an already-allocated attempt or submission MUST FAIL for student (idempotent protection)
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("attempts").doc(DATE_KEY).update({
      rank: 1,
      pointsEarned: 50,
      pointsAllocated: true,
    })
  );
  await assertFails(
    aliceDb.collection("tournament_submissions").doc(subId).update({
      rank: 1,
      pointsEarned: 50,
      pointsAllocated: true,
    })
  );

  // 4. Student CANNOT edit their own score/correct/wrong counts after submission
  await assertFails(
    aliceDb.collection("tournament_submissions").doc(subId).update({
      score: 20.0,
      correctCount: 20,
      wrongCount: 0,
      unansweredCount: 0,
    })
  );

  // 5. Admin CAN read & edit live tournament leaderboard entry (rank, adminRankOverride, score, correct/wrong/skipped, duration, points) and sync attempt + audit log
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).collection("attempts").doc(DATE_KEY).get()
  );
  await assertSucceeds(
    adminDb.collection("tournament_submissions").doc(subId).update({
      rank: 1,
      adminRankOverride: true,
      score: 18.75,
      correctCount: 19,
      wrongCount: 1,
      unansweredCount: 0,
      totalQuestions: 20,
      passed: true,
      durationMillis: 240000,
      pointsEarned: 50,
      pointsAllocated: true,
    })
  );
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).collection("attempts").doc(DATE_KEY).update({
      rank: 1,
      adminRankOverride: true,
      score: 18.75,
      correctCount: 19,
      wrongCount: 1,
      unansweredCount: 0,
      totalQuestions: 20,
      passed: true,
      durationMillis: 240000,
      pointsEarned: 50,
      pointsAllocated: true,
    })
  );
  await assertSucceeds(
    adminDb.collection("admin_audit_logs").doc("audit_lb_edit_01").set({
      logId: "audit_lb_edit_01",
      actionType: "edit_leaderboard_entry",
      adminUid: "admin_owner_uid",
      adminEmail: "manojkumar975192@gmail.com",
      targetUid: ALICE_UID,
      targetName: "தமிழ் மாணவர்",
      summary: "Edited leaderboard entry (2026-11-25): Rank #1->#1 [PINNED], Score 16->18.75 (✓19 ✗1 ⏭0)",
      reason: "Admin answer key correction",
      pointsDelta: 0,
      previousPoints: 100,
      newPoints: 100,
      monthlySynced: true,
      createdAt: nowMinus(200),
    })
  );
});

test("Daily Streak & Milestone Bonus Tracker: atomic daily/milestone credits succeed; double-claim, spoofing, and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );

  // Day 1 atomic streak check-in (+1 daily bonus, 0 milestone bonus => +1 total, rewardPoints 50 -> 51)
  const day1 = "2026-11-25";
  const batchDay1 = aliceDb.batch();
  batchDay1.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("streak_checkins").doc(day1),
    {
      uid: ALICE_UID,
      dateKey: day1,
      streakDay: 1,
      dailyBonus: 1,
      milestoneBonus: 0,
      totalBonus: 1,
      sourceType: "practice_test",
      createdAt: nowMinus(3000),
    }
  );
  batchDay1.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 51,
    currentStreak: 1,
    bestStreak: 1,
    lastStreakDate: day1,
    streakBonusPointsEarned: 1,
    recentStreakDates: [day1],
    dailyPointsDate: day1,
    dailyPointsEarned: 1,
    updatedAt: nowMinus(3000),
  });
  await assertSucceeds(batchDay1.commit());

  // Cross-user read/write of Alice's streak_checkins MUST FAIL
  await assertFails(
    bobDb.collection("students").doc(ALICE_UID).collection("streak_checkins").doc(day1).get()
  );
  await assertFails(
    bobDb.collection("students").doc(ALICE_UID).collection("streak_checkins").get()
  );

  // Same-day double claim MUST FAIL
  const batchDup = aliceDb.batch();
  batchDup.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("streak_checkins").doc(day1),
    {
      uid: ALICE_UID,
      dateKey: day1,
      streakDay: 2,
      dailyBonus: 2,
      milestoneBonus: 0,
      totalBonus: 2,
      sourceType: "daily_exam",
      createdAt: nowMinus(2500),
    }
  );
  batchDup.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 53,
    currentStreak: 2,
    bestStreak: 2,
    lastStreakDate: day1,
    streakBonusPointsEarned: 3,
    recentStreakDates: [day1],
    dailyPointsDate: day1,
    dailyPointsEarned: 3,
    updatedAt: nowMinus(2500),
  });
  await assertFails(batchDup.commit());

  // Day 2 consecutive streak (+2 daily bonus => 51 -> 53)
  const day2 = "2026-11-26";
  const batchDay2 = aliceDb.batch();
  batchDay2.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("streak_checkins").doc(day2),
    {
      uid: ALICE_UID,
      dateKey: day2,
      streakDay: 2,
      dailyBonus: 2,
      milestoneBonus: 0,
      totalBonus: 2,
      sourceType: "daily_exam",
      createdAt: nowMinus(2000),
    }
  );
  batchDay2.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 53,
    currentStreak: 2,
    bestStreak: 2,
    lastStreakDate: day2,
    streakBonusPointsEarned: 3,
    recentStreakDates: [day1, day2],
    dailyPointsDate: day2,
    dailyPointsEarned: 2,
    updatedAt: nowMinus(2000),
  });
  await assertSucceeds(batchDay2.commit());

  // Day 3 milestone streak (+3 daily + +5 milestone = +8 total => 53 -> 61)
  const day3 = "2026-11-27";
  const batchDay3 = aliceDb.batch();
  batchDay3.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("streak_checkins").doc(day3),
    {
      uid: ALICE_UID,
      dateKey: day3,
      streakDay: 3,
      dailyBonus: 3,
      milestoneBonus: 5,
      totalBonus: 8,
      sourceType: "paid_tournament",
      createdAt: nowMinus(1500),
    }
  );
  batchDay3.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 61,
    currentStreak: 3,
    bestStreak: 3,
    lastStreakDate: day3,
    streakBonusPointsEarned: 11,
    recentStreakDates: [day1, day2, day3],
    dailyPointsDate: day3,
    dailyPointsEarned: 8,
    updatedAt: nowMinus(1500),
  });
  await assertSucceeds(batchDay3.commit());

  // Spoofing jump straight from Day 3 to Day 30 (+80 pts) MUST FAIL
  const day4 = "2026-11-28";
  const batchSpoof = aliceDb.batch();
  batchSpoof.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("streak_checkins").doc(day4),
    {
      uid: ALICE_UID,
      dateKey: day4,
      streakDay: 30,
      dailyBonus: 5,
      milestoneBonus: 75,
      totalBonus: 80,
      sourceType: "practice_test",
      createdAt: nowMinus(1000),
    }
  );
  batchSpoof.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 141,
    currentStreak: 30,
    bestStreak: 30,
    lastStreakDate: day4,
    streakBonusPointsEarned: 91,
    recentStreakDates: [day1, day2, day3, day4],
    updatedAt: nowMinus(1000),
  });
  await assertFails(batchSpoof.commit());

  // Updating or deleting an existing streak check-in receipt MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("streak_checkins").doc(day3).delete()
  );
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("streak_checkins").doc(day3).update({
      totalBonus: 999,
    })
  );
});

test("Tamil Nadu /institutions directory & optional district/institutionType profile + leaderboard sync", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext("admin_owner_uid", {
      email: "manojkumar975192@gmail.com",
      email_verified: true,
    })
    .firestore();

  // Create Alice & Bob student profiles (including optional district + institutionType on Alice)
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set({
      ...validStudentPayload(ALICE_UID),
      district: "Chennai",
      institutionType: "college",
    })
  );
  await assertSucceeds(
    bobDb.collection("students").doc(BOB_UID).set(validStudentPayload(BOB_UID))
  );

  const validInstitution = {
    institutionId: "inst_chennai_ceg_01",
    name: "College of Engineering, Guindy (Anna University)",
    type: "college",
    district: "Chennai",
    normalizedKey: "chennai::collegeofengineeringguindyannauniversity",
    verified: true,
    visibility: "public_institutions",
    createdByUid: ALICE_UID,
    createdAt: nowMinus(1000),
  };

  // Unauthenticated read/list/create blocked
  await assertFails(unauthDb.collection("institutions").doc("inst_chennai_ceg_01").get());
  await assertFails(
    unauthDb
      .collection("institutions")
      .where("visibility", "==", "public_institutions")
      .get()
  );
  await assertFails(
    unauthDb.collection("institutions").doc("inst_chennai_ceg_01").set(validInstitution)
  );

  // Authenticated student creates valid institution entry
  await assertSucceeds(
    aliceDb.collection("institutions").doc("inst_chennai_ceg_01").set(validInstitution)
  );

  // Spoofing createdByUid or invalid type MUST FAIL
  await assertFails(
    bobDb.collection("institutions").doc("inst_spoof_01").set({
      ...validInstitution,
      institutionId: "inst_spoof_01",
      createdByUid: ALICE_UID,
    })
  );
  await assertFails(
    bobDb.collection("institutions").doc("inst_bad_type").set({
      ...validInstitution,
      institutionId: "inst_bad_type",
      type: "unknown_type",
      createdByUid: BOB_UID,
    })
  );

  // Filtered public_institutions list succeeds; unfiltered list fails
  await assertSucceeds(
    bobDb
      .collection("institutions")
      .where("visibility", "==", "public_institutions")
      .get()
  );
  await assertFails(bobDb.collection("institutions").get());

  // Student cannot edit or delete directory entries; admin can
  await assertFails(
    aliceDb.collection("institutions").doc("inst_chennai_ceg_01").update({ name: "Tampered" })
  );
  await assertFails(
    bobDb.collection("institutions").doc("inst_chennai_ceg_01").delete()
  );
  await assertSucceeds(
    adminDb.collection("institutions").doc("inst_chennai_ceg_01").update({ verified: false })
  );

  // Action D profile edit with Government Exam Aspirant + Madurai district succeeds
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).update({
      displayName: "காவ்யா",
      schoolName: "அரசுத் தேர்வு பயிற்சியாளர் (Government Exam Aspirant)",
      district: "Madurai",
      institutionType: "govt_aspirant",
      gradeLevel: "அரசுத் தேர்வு",
      updatedAt: nowMinus(500),
    })
  );

  // Daily submission & Monthly ranking with district + institutionType succeed, and self display sync works
  const aliceSubId = `${DATE_KEY}_${ALICE_UID}`;
  await assertSucceeds(
    aliceDb.collection("tournament_submissions").doc(aliceSubId).set({
      uid: ALICE_UID,
      dateKey: DATE_KEY,
      monthKey: MONTH_KEY,
      studentName: "காவ்யா",
      schoolName: "அரசுத் தேர்வு பயிற்சியாளர் (Government Exam Aspirant)",
      district: "Madurai",
      institutionType: "govt_aspirant",
      gradeLevel: "அரசுத் தேர்வு",
      score: 16.0,
      correctCount: 16,
      wrongCount: 0,
      unansweredCount: 4,
      totalQuestions: 20,
      passed: true,
      rank: 1,
      durationMillis: 300000,
      pointsEarned: 50,
      visibility: "public_leaderboard",
      submittedAt: nowMinus(450),
    })
  );
  await assertSucceeds(
    aliceDb.collection("tournament_submissions").doc(aliceSubId).update({
      schoolName: "Madurai Medical College",
      district: "Madurai",
      institutionType: "college",
    })
  );
  // Tampering score during display sync MUST FAIL
  await assertFails(
    aliceDb.collection("tournament_submissions").doc(aliceSubId).update({
      schoolName: "Madurai Medical College",
      score: 20.0,
    })
  );

  const aliceMonthlyId = `${MONTH_KEY}_${ALICE_UID}`;
  await assertSucceeds(
    aliceDb.collection("monthly_rankings").doc(aliceMonthlyId).set({
      uid: ALICE_UID,
      monthKey: MONTH_KEY,
      studentName: "காவ்யா",
      schoolName: "Madurai Medical College",
      district: "Madurai",
      institutionType: "college",
      gradeLevel: "கல்லூரி",
      monthlyScore: 50,
      tournamentsPlayed: 1,
      totalDurationMillis: 300000,
      visibility: "public_leaderboard",
      lastSubmittedAt: nowMinus(400),
      createdAt: nowMinus(400),
      updatedAt: nowMinus(400),
    })
  );
  await assertSucceeds(
    aliceDb.collection("monthly_rankings").doc(aliceMonthlyId).update({
      studentName: "காவ்யா",
      schoolName: "Thiagarajar College of Engineering, Madurai",
      district: "Madurai",
      institutionType: "college",
      gradeLevel: "கல்லூரி",
      updatedAt: nowMinus(300),
    })
  );
});

test("Admin Console Upgrade: streak_settings config, styled announcements, student streak editing & new audit types", async () => {
  const adminUid = "admin_owner_uid";
  const adminDb = testEnv
    .authenticatedContext(adminUid, {
      email: "manojkumar975192@gmail.com",
      email_verified: true,
    })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Seed Alice profile
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );

  const validStreakConfig = {
    enabled: true,
    day1Bonus: 2,
    day2Bonus: 4,
    day3Bonus: 6,
    day4Bonus: 8,
    day5PlusBonus: 10,
    milestone3Bonus: 10,
    milestone7Bonus: 25,
    milestone14Bonus: 50,
    milestone30Bonus: 100,
    updatedAt: nowMinus(500),
  };

  // Unauthenticated & student writes to streak_settings MUST FAIL
  await assertFails(unauthDb.collection("app_config").doc("streak_settings").get());
  await assertFails(aliceDb.collection("app_config").doc("streak_settings").set(validStreakConfig));

  // Admin writes valid streak_settings -> succeeds; out-of-range fails
  await assertSucceeds(adminDb.collection("app_config").doc("streak_settings").set(validStreakConfig));
  await assertSucceeds(aliceDb.collection("app_config").doc("streak_settings").get());
  await assertFails(
    adminDb.collection("app_config").doc("streak_settings").set({
      ...validStreakConfig,
      day5PlusBonus: 99,
    })
  );

  // Student Action L streak check-in MUST match the live admin streak_settings (Day 1 = +2 pts)
  const checkInDate = "2026-07-01";
  const wrongDefaultBatch = aliceDb.batch();
  wrongDefaultBatch.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("streak_checkins").doc(checkInDate),
    {
      uid: ALICE_UID,
      dateKey: checkInDate,
      streakDay: 1,
      dailyBonus: 1,
      milestoneBonus: 0,
      totalBonus: 1,
      sourceType: "practice_test",
      createdAt: nowMinus(400),
    }
  );
  wrongDefaultBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 51,
    currentStreak: 1,
    bestStreak: 1,
    lastStreakDate: checkInDate,
    streakBonusPointsEarned: 1,
    recentStreakDates: [checkInDate],
    updatedAt: nowMinus(400),
  });
  await assertFails(wrongDefaultBatch.commit());

  const validCustomStreakBatch = aliceDb.batch();
  validCustomStreakBatch.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("streak_checkins").doc(checkInDate),
    {
      uid: ALICE_UID,
      dateKey: checkInDate,
      streakDay: 1,
      dailyBonus: 2,
      milestoneBonus: 0,
      totalBonus: 2,
      sourceType: "practice_test",
      createdAt: nowMinus(400),
    }
  );
  validCustomStreakBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 52,
    currentStreak: 1,
    bestStreak: 1,
    lastStreakDate: checkInDate,
    streakBonusPointsEarned: 2,
    recentStreakDates: [checkInDate],
    dailyPointsDate: checkInDate,
    dailyPointsEarned: 2,
    updatedAt: nowMinus(400),
  });
  await assertSucceeds(validCustomStreakBatch.commit());

  // Admin edits & resets Alice's streak fields directly
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).update({
      currentStreak: 5,
      bestStreak: 7,
      lastStreakDate: checkInDate,
      recentStreakDates: [checkInDate],
      updatedAt: nowMinus(300),
    })
  );
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).update({
      currentStreak: 0,
      bestStreak: 7,
      lastStreakDate: null,
      recentStreakDates: [],
      updatedAt: nowMinus(200),
    })
  );

  // Admin updates styled announcement fields in tournament_settings
  await assertSucceeds(
    adminDb.collection("app_config").doc("tournament_settings").set({
      startHourIst: 20,
      startMinuteIst: 0,
      entryWindowMinutes: 15,
      resultHourIst: 21,
      resultMinuteIst: 0,
      totalQuestions: 20,
      timeLimitMinutes: 10,
      passMark: 12,
      paused: false,
      announcementTitle: "Special Sunday Mega Cup",
      announcement: "இன்று இரவு 8 மணிக்கு 2x தொடர் போனஸ்!",
      announcementPriority: "important",
      updatedAt: nowMinus(200),
    })
  );
  await assertFails(
    adminDb.collection("app_config").doc("tournament_settings").set({
      startHourIst: 20,
      startMinuteIst: 0,
      entryWindowMinutes: 15,
      totalQuestions: 20,
      timeLimitMinutes: 10,
      passMark: 12,
      paused: false,
      announcementPriority: "invalid_priority",
      updatedAt: nowMinus(200),
    })
  );

  // New admin audit log action types succeed for admin and fail for student
  const newAuditTypes = [
    "edit_streak",
    "update_streak_settings",
    "update_announcement",
    "save_institution",
    "verify_institution",
    "delete_institution",
    "review_security_alert",
    "dismiss_security_alert",
  ];
  for (const actionType of newAuditTypes) {
    const logId = `audit_${actionType}_01`;
    const payload = {
      logId,
      actionType,
      adminUid,
      adminEmail: "manojkumar975192@gmail.com",
      targetUid: ALICE_UID,
      targetName: "Test Target",
      summary: `Executed ${actionType}`,
      reason: "Admin test",
      pointsDelta: 0,
      previousPoints: 50,
      newPoints: 50,
      monthlySynced: false,
      createdAt: nowMinus(100),
    };
    await assertSucceeds(adminDb.collection("admin_audit_logs").doc(logId).set(payload));
    await assertFails(aliceDb.collection("admin_audit_logs").doc(`${logId}_denied`).set({
      ...payload,
      logId: `${logId}_denied`,
      adminUid: ALICE_UID,
    }));
  }
});

test("Security Hardening: 500 pts/day hard cap, proof-locked rewards, immutable point_ledger & admin security_alerts", async () => {
  const adminUid = "admin_owner_uid";
  const adminDb = testEnv
    .authenticatedContext(adminUid, {
      email: "manojkumar975192@gmail.com",
      email_verified: true,
    })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Seed Alice & Bob
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("students").doc(BOB_UID).set(validStudentPayload(BOB_UID))
  );

  // 1. Practice Quiz proof-lock: crediting +2 without atomic practice_attempts doc MUST FAIL
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 52,
      practiceTournamentsCompleted: 1,
      lastPracticeAttemptId: "ghost_prac_01",
      dailyPointsDate: DATE_KEY,
      dailyPointsEarned: 2,
      updatedAt: nowMinus(900),
    })
  );

  // 2. Hard 500 pts/day ceiling: set Alice near daily cap (498 pts earned today) via admin
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).update({
      rewardPoints: 548,
      dailyPointsDate: DATE_KEY,
      dailyPointsEarned: 498,
      updatedAt: nowMinus(850),
    })
  );

  // 498 -> 500 (+2 practice) with atomic receipt SUCCEEDS
  const capReachBatch = aliceDb.batch();
  capReachBatch.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("practice_attempts").doc("prac_cap_500"),
    {
      attemptId: "prac_cap_500",
      uid: ALICE_UID,
      dateKey: DATE_KEY,
      modeLabel: "சிறிய பயிற்சிப் போட்டி • சமச்சீர் (6–12)",
      score: 8.75,
      correctCount: 9,
      wrongCount: 1,
      unansweredCount: 0,
      totalQuestions: 10,
      passed: true,
      durationMillis: 120000,
      pointsEarned: 2,
      createdAt: nowMinus(800),
    }
  );
  capReachBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 550,
    practiceTournamentsCompleted: 1,
    lastPracticeAttemptId: "prac_cap_500",
    dailyPointsDate: DATE_KEY,
    dailyPointsEarned: 500,
    updatedAt: nowMinus(800),
  });
  await assertSucceeds(capReachBatch.commit());

  // 500 -> 502 (+2 practice on SAME day) MUST FAIL hard cap!
  const overCapPracBatch = aliceDb.batch();
  overCapPracBatch.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("practice_attempts").doc("prac_over_502"),
    {
      attemptId: "prac_over_502",
      uid: ALICE_UID,
      dateKey: DATE_KEY,
      modeLabel: "சிறிய பயிற்சிப் போட்டி • சமச்சீர் (6–12)",
      score: 9.0,
      correctCount: 9,
      wrongCount: 0,
      unansweredCount: 1,
      totalQuestions: 10,
      passed: true,
      durationMillis: 120000,
      pointsEarned: 2,
      createdAt: nowMinus(750),
    }
  );
  overCapPracBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 552,
    practiceTournamentsCompleted: 2,
    lastPracticeAttemptId: "prac_over_502",
    dailyPointsDate: DATE_KEY,
    dailyPointsEarned: 502,
    updatedAt: nowMinus(750),
  });
  await assertFails(overCapPracBatch.commit());

  // Next-day reset (2026-11-26, dailyPointsEarned resets to 2) SUCCEEDS
  const nextDay = "2026-11-26";
  const nextDayPracBatch = aliceDb.batch();
  nextDayPracBatch.set(
    aliceDb.collection("students").doc(ALICE_UID).collection("practice_attempts").doc("prac_next_day"),
    {
      attemptId: "prac_next_day",
      uid: ALICE_UID,
      dateKey: nextDay,
      modeLabel: "சிறிய பயிற்சிப் போட்டி • சமச்சீர் (6–12)",
      score: 7.75,
      correctCount: 8,
      wrongCount: 1,
      unansweredCount: 1,
      totalQuestions: 10,
      passed: true,
      durationMillis: 130000,
      pointsEarned: 2,
      createdAt: nowMinus(700),
    }
  );
  nextDayPracBatch.update(aliceDb.collection("students").doc(ALICE_UID), {
    rewardPoints: 552,
    practiceTournamentsCompleted: 2,
    lastPracticeAttemptId: "prac_next_day",
    dailyPointsDate: nextDay,
    dailyPointsEarned: 2,
    updatedAt: nowMinus(700),
  });
  await assertSucceeds(nextDayPracBatch.commit());

  // 3. Action H Rank-Verified Daily Result Settlement (Rank #15 MUST receive 20 pts, claiming 50 MUST FAIL)
  const answers20 = Array.from({ length: 20 }, (_, idx) => (idx < 16 ? idx % 4 : -1));
  const examSubmitBatch = bobDb.batch();
  examSubmitBatch.set(
    bobDb.collection("students").doc(BOB_UID).collection("attempts").doc(DATE_KEY),
    {
      dateKey: DATE_KEY,
      score: 14.0,
      correctCount: 15,
      wrongCount: 4,
      unansweredCount: 1,
      totalQuestions: 20,
      passed: true,
      rank: 15,
      durationMillis: 300000,
      pointsEarned: 0,
      pointsAllocated: false,
      selectedAnswers: answers20,
      createdAt: nowMinus(650),
    }
  );
  examSubmitBatch.update(bobDb.collection("students").doc(BOB_UID), {
    rewardPoints: 50,
    totalScore: 15,
    tournamentsCompleted: 1,
    currentStreak: 1,
    bestStreak: 1,
    lastPlayedDate: DATE_KEY,
    categoryStats: {},
    updatedAt: nowMinus(650),
  });
  await assertSucceeds(examSubmitBatch.commit());

  // Claiming 50 pts for Rank #15 MUST FAIL
  const badRankSettle = bobDb.batch();
  badRankSettle.update(
    bobDb.collection("students").doc(BOB_UID).collection("attempts").doc(DATE_KEY),
    { rank: 15, pointsEarned: 50, pointsAllocated: true }
  );
  badRankSettle.update(bobDb.collection("students").doc(BOB_UID), {
    rewardPoints: 100,
    dailyPointsDate: DATE_KEY,
    dailyPointsEarned: 50,
    updatedAt: nowMinus(600),
  });
  await assertFails(badRankSettle.commit());

  // Exact Rank #15 reward (20 pts) SUCCEEDS
  const goodRankSettle = bobDb.batch();
  goodRankSettle.update(
    bobDb.collection("students").doc(BOB_UID).collection("attempts").doc(DATE_KEY),
    { rank: 15, pointsEarned: 20, pointsAllocated: true }
  );
  goodRankSettle.update(bobDb.collection("students").doc(BOB_UID), {
    rewardPoints: 70,
    dailyPointsDate: DATE_KEY,
    dailyPointsEarned: 20,
    updatedAt: nowMinus(550),
  });
  await assertSucceeds(goodRankSettle.commit());

  // 4. Immutable Append-Only Point Audit Ledger (/students/{uid}/point_ledger/{entryId})
  const validLedgerEntry = {
    entryId: "ledger_prac_001",
    uid: ALICE_UID,
    dateKey: DATE_KEY,
    source: "practice_quiz",
    delta: 2,
    balanceBefore: 548,
    balanceAfter: 550,
    referenceId: "prac_cap_500",
    note: "Practice Quiz pass (+2 pts)",
    createdAt: nowMinus(500),
  };
  await assertSucceeds(
    aliceDb.collection("students").doc(ALICE_UID).collection("point_ledger").doc("ledger_prac_001").set(validLedgerEntry)
  );
  // Owner & Admin read succeed; cross-user & unauth read fail
  await assertSucceeds(aliceDb.collection("students").doc(ALICE_UID).collection("point_ledger").get());
  await assertSucceeds(adminDb.collection("students").doc(ALICE_UID).collection("point_ledger").get());
  await assertFails(bobDb.collection("students").doc(ALICE_UID).collection("point_ledger").get());
  await assertFails(unauthDb.collection("students").doc(ALICE_UID).collection("point_ledger").get());

  // Student CANNOT spoof admin_adjust or corrupt balanceAfter math
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("point_ledger").doc("ledger_spoof_admin").set({
      ...validLedgerEntry,
      entryId: "ledger_spoof_admin",
      source: "admin_adjust",
    })
  );
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("point_ledger").doc("ledger_bad_math").set({
      ...validLedgerEntry,
      entryId: "ledger_bad_math",
      balanceAfter: 999,
    })
  );
  // Admin CAN append admin_adjust ledger entry
  await assertSucceeds(
    adminDb.collection("students").doc(ALICE_UID).collection("point_ledger").doc("ledger_admin_001").set({
      ...validLedgerEntry,
      entryId: "ledger_admin_001",
      source: "admin_adjust",
      delta: -50,
      balanceBefore: 552,
      balanceAfter: 502,
      referenceId: "audit_adj_01",
      note: "Admin correction (-50 pts)",
    })
  );
  // Ledger entries are strictly immutable (no update or delete even by admin)
  await assertFails(
    aliceDb.collection("students").doc(ALICE_UID).collection("point_ledger").doc("ledger_prac_001").update({ delta: 999 })
  );
  await assertFails(
    adminDb.collection("students").doc(ALICE_UID).collection("point_ledger").doc("ledger_prac_001").delete()
  );

  // 5. Real-Time Security & Fraud Alerts (/security_alerts/{alertId})
  const capAlertId = "alert_cap_001";
  const validCapAlert = {
    alertId: capAlertId,
    uid: ALICE_UID,
    studentName: "தமிழ் மாணவர்",
    schoolName: "அரசு மேல்நிலைப் பள்ளி",
    district: "Chennai",
    alertType: "daily_points_cap_exceeded",
    severity: "high",
    status: "open",
    summary: "Daily 500-point cap exceeded attempt blocked (+2 pts from Practice Quiz)",
    details: "Already earned 500 pts today; attempted 502 pts.",
    dailyPointsSnapshot: 500,
    totalPointsSnapshot: 550,
    dateKey: DATE_KEY,
    createdAt: nowMinus(400),
  };

  // Student self-reporting an open alert SUCCEEDS
  await assertSucceeds(aliceDb.collection("security_alerts").doc(capAlertId).set(validCapAlert));

  // Student CANNOT create an already-reviewed alert or report under another user's UID
  await assertFails(
    aliceDb.collection("security_alerts").doc("alert_bad_status").set({
      ...validCapAlert,
      alertId: "alert_bad_status",
      status: "reviewed",
    })
  );
  await assertFails(
    bobDb.collection("security_alerts").doc("alert_spoof_uid").set({
      ...validCapAlert,
      alertId: "alert_spoof_uid",
      uid: ALICE_UID,
    })
  );

  // Students and unauthenticated users CANNOT read, list, update, or delete security_alerts
  await assertFails(aliceDb.collection("security_alerts").doc(capAlertId).get());
  await assertFails(aliceDb.collection("security_alerts").get());
  await assertFails(unauthDb.collection("security_alerts").get());
  await assertFails(aliceDb.collection("security_alerts").doc(capAlertId).update({ status: "dismissed" }));

  // Admin CAN list, get, and triage (review / dismiss) security alerts, but CANNOT delete them
  await assertSucceeds(adminDb.collection("security_alerts").get());
  await assertSucceeds(
    adminDb.collection("security_alerts").doc(capAlertId).update({
      status: "reviewed",
      reviewedByUid: adminUid,
      reviewedAt: nowMinus(200),
      resolutionNote: "Verified ledger; cap blocked excess points cleanly.",
    })
  );
  await assertFails(adminDb.collection("security_alerts").doc(capAlertId).delete());
});

test("Strict Gmail/Outlook allowlist, unique phone_registry lock & SMS OTP verification on cash/prize claims", async () => {
  const adminDb = testEnv
    .authenticatedContext("admin_owner_uid", {
      email: "manojkumar975192@gmail.com",
      email_verified: true,
    })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // 1. Strict @gmail.com & @outlook.com Email Allowlist on student profile creation
  const gmailAliceDb = testEnv
    .authenticatedContext(ALICE_UID, { email: "alice.tn@gmail.com", email_verified: true })
    .firestore();
  const outlookBobDb = testEnv
    .authenticatedContext(BOB_UID, { email: "bob.student@outlook.com", email_verified: true })
    .firestore();
  const tempMailDb = testEnv
    .authenticatedContext("temp_user_1", { email: "hacker@tempmail.com", email_verified: true })
    .firestore();
  const yopMailDb = testEnv
    .authenticatedContext("temp_user_2", { email: "bot@yopmail.com", email_verified: true })
    .firestore();
  const yahooDb = testEnv
    .authenticatedContext("yahoo_user_1", { email: "student@yahoo.com", email_verified: true })
    .firestore();
  const plusAliasDb = testEnv
    .authenticatedContext("alias_user_1", { email: "alice+multi1@gmail.com", email_verified: true })
    .firestore();

  await assertSucceeds(gmailAliceDb.collection("students").doc(ALICE_UID).set(validStudentPayload(ALICE_UID)));
  await assertSucceeds(outlookBobDb.collection("students").doc(BOB_UID).set(validStudentPayload(BOB_UID)));
  await assertFails(tempMailDb.collection("students").doc("temp_user_1").set(validStudentPayload("temp_user_1")));
  await assertFails(yopMailDb.collection("students").doc("temp_user_2").set(validStudentPayload("temp_user_2")));
  await assertFails(yahooDb.collection("students").doc("yahoo_user_1").set(validStudentPayload("yahoo_user_1")));
  await assertFails(plusAliasDb.collection("students").doc("alias_user_1").set(validStudentPayload("alias_user_1")));

  // 2. One-phone-number-per-account enforcement on Profile save (/phone_registry/{phoneHash})
  const phone1 = "9876543210";
  const hash1 = phoneHashFor(phone1);
  const phone2 = "9123456789";
  const hash2 = phoneHashFor(phone2);

  // Alice cannot set phoneNumber without atomically claiming /phone_registry/{hash1}
  await assertFails(
    gmailAliceDb.collection("students").doc(ALICE_UID).update({
      phoneNumber: phone1,
      phoneHash: hash1,
      updatedAt: nowMinus(1000),
    })
  );

  // Alice atomically reserves phone1 + updates profile -> SUCCEEDS
  const aliceReserveBatch = gmailAliceDb.batch();
  aliceReserveBatch.set(
    gmailAliceDb.collection("phone_registry").doc(hash1),
    phoneRegistryPayload(hash1, ALICE_UID, false, nowMinus(950))
  );
  aliceReserveBatch.update(gmailAliceDb.collection("students").doc(ALICE_UID), {
    phoneNumber: phone1,
    phoneHash: hash1,
    address: "12, அண்ணா சாலை, தேனாம்பேட்டை, சென்னை - 600018",
    updatedAt: nowMinus(950),
  });
  await assertSucceeds(aliceReserveBatch.commit());

  // Bob CANNOT hijack phone1 in /phone_registry or save phone1 on his profile
  await assertFails(
    outlookBobDb.collection("phone_registry").doc(hash1).set(
      phoneRegistryPayload(hash1, BOB_UID, false, nowMinus(900))
    )
  );
  await assertFails(
    outlookBobDb.collection("students").doc(BOB_UID).update({
      phoneNumber: phone1,
      phoneHash: hash1,
      updatedAt: nowMinus(900),
    })
  );

  // Non-admin cannot list /phone_registry; unauth cannot get; admin can list
  await assertFails(unauthDb.collection("phone_registry").doc(hash1).get());
  await assertFails(outlookBobDb.collection("phone_registry").get());
  await assertSucceeds(outlookBobDb.collection("phone_registry").doc(hash1).get());
  await assertSucceeds(adminDb.collection("phone_registry").get());

  // 3. Paid cash/prize claim BLOCKED before SMS OTP verification
  const validCashClaim = {
    uid: ALICE_UID,
    rewardId: "cash_upi_1000",
    rewardTitle: "₹50 UPI பணப் பரிசு (Cash Payout)",
    rewardCategory: "cash_payout",
    pointsCost: 1000,
    cashValueRupees: 50,
    payoutMethod: "upi",
    payoutDestination: "alice.tn@okaxis",
    phoneNumber: phone1,
    deliveryAddress: "12, அண்ணா சாலை, தேனாம்பேட்டை, சென்னை - 600018",
    claimCode: "GKL-CASH-OTP01",
    status: "confirmed",
    monthKey: MONTH_KEY,
    claimedAt: nowMinus(850),
  };
  await assertFails(
    gmailAliceDb.collection("students").doc(ALICE_UID).collection("reward_claims").doc("claim_unverified").set(validCashClaim)
  );

  // 4. Forging phoneVerified=true WITHOUT Firebase Auth token phone_number MUST FAIL
  const forgeOtpBatch = gmailAliceDb.batch();
  forgeOtpBatch.update(gmailAliceDb.collection("phone_registry").doc(hash1), {
    verified: true,
    updatedAt: nowMinus(800),
  });
  forgeOtpBatch.update(gmailAliceDb.collection("students").doc(ALICE_UID), {
    phoneNumber: phone1,
    phoneHash: hash1,
    phoneVerified: true,
    phoneVerifiedAt: nowMinus(800),
    updatedAt: nowMinus(800),
  });
  await assertFails(forgeOtpBatch.commit());

  // 5. Completing Action M WITH matching Firebase Auth token phone_number="+919876543210" SUCCEEDS
  const alicePhoneAuthedDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice.tn@gmail.com",
      email_verified: true,
      phone_number: `+91${phone1}`,
    })
    .firestore();

  const verifyOtpBatch = alicePhoneAuthedDb.batch();
  verifyOtpBatch.update(alicePhoneAuthedDb.collection("phone_registry").doc(hash1), {
    verified: true,
    updatedAt: nowMinus(750),
  });
  verifyOtpBatch.update(alicePhoneAuthedDb.collection("students").doc(ALICE_UID), {
    phoneNumber: phone1,
    phoneHash: hash1,
    phoneVerified: true,
    phoneVerifiedAt: nowMinus(750),
    updatedAt: nowMinus(750),
  });
  await assertSucceeds(verifyOtpBatch.commit());

  // Now paid UPI cash payout claim SUCCEEDS!
  await assertSucceeds(
    alicePhoneAuthedDb.collection("students").doc(ALICE_UID).collection("reward_claims").doc("claim_verified_cash").set(validCashClaim)
  );

  // 6. Once verified, Alice CANNOT overwrite phoneNumber via regular Action D profile edit
  await assertFails(
    alicePhoneAuthedDb.collection("students").doc(ALICE_UID).update({
      phoneNumber: phone2,
      phoneHash: hash2,
      updatedAt: nowMinus(700),
    })
  );

  // 7. Alice CAN change to a new unique number (phone2) via Action M after verifying +919123456789 via OTP
  const aliceNewPhoneAuthedDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice.tn@gmail.com",
      email_verified: true,
      phone_number: `+91${phone2}`,
    })
    .firestore();

  const changePhoneBatch = aliceNewPhoneAuthedDb.batch();
  changePhoneBatch.delete(aliceNewPhoneAuthedDb.collection("phone_registry").doc(hash1));
  changePhoneBatch.set(
    aliceNewPhoneAuthedDb.collection("phone_registry").doc(hash2),
    phoneRegistryPayload(hash2, ALICE_UID, true, nowMinus(650))
  );
  changePhoneBatch.update(aliceNewPhoneAuthedDb.collection("students").doc(ALICE_UID), {
    phoneNumber: phone2,
    phoneHash: hash2,
    phoneVerified: true,
    phoneVerifiedAt: nowMinus(650),
    updatedAt: nowMinus(650),
  });
  await assertSucceeds(changePhoneBatch.commit());

  // Released old phone1 can now be claimed by Bob!
  const bobClaimOldBatch = outlookBobDb.batch();
  bobClaimOldBatch.set(
    outlookBobDb.collection("phone_registry").doc(hash1),
    phoneRegistryPayload(hash1, BOB_UID, false, nowMinus(600))
  );
  bobClaimOldBatch.update(outlookBobDb.collection("students").doc(BOB_UID), {
    phoneNumber: phone1,
    phoneHash: hash1,
    updatedAt: nowMinus(600),
  });
  await assertSucceeds(bobClaimOldBatch.commit());
});





