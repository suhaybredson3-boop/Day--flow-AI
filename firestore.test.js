const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user cannot read or write any user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_1")
      .set({
        userId: ALICE_UID,
        title: "Unauthorized",
        category: "DAILY",
        dateKey: "2026-12-15",
        completed: false,
        aiSuggested: false,
        createdAt: ts,
        updatedAt: ts,
      })
  );
});

test("User profile create, partial update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      language: "en",
      themeMode: "light",
      dailyStepGoal: 8000,
      dailyWaterGoalMl: 2500,
      aiMemoryNotes: ["Prefers morning workouts"],
      aiMemoryEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "so",
      themeMode: "dark",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow update with ghost field must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Tasks, habits, workouts, and workout_plans CRUD and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Valid Task create (NO `id` field)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_1")
      .set({
        userId: ALICE_UID,
        title: "Study Biology",
        notes: "Chapter 3 review",
        category: "STUDY",
        dateKey: "2026-12-15",
        timeLabel: "09:00",
        completed: false,
        aiSuggested: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Valid Task partial update
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_1")
      .update({
        completed: true,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject extra `id` field matching @DocumentId trap
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_2")
      .set({
        id: "task_2",
        userId: ALICE_UID,
        title: "Bad Task",
        category: "DAILY",
        dateKey: "2026-12-15",
        completed: false,
        aiSuggested: false,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Future timestamp tampered rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_3")
      .set({
        userId: ALICE_UID,
        title: "Future Task",
        category: "DAILY",
        dateKey: "2026-12-15",
        completed: false,
        aiSuggested: false,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Subcollection list succeeds for owner (including empty collection) and fails for Bob
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );

  // Valid Habit create & update
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("habits")
      .doc("habit_1")
      .set({
        userId: ALICE_UID,
        title: "Drink water",
        cue: "After waking up",
        frequency: "DAILY",
        currentStreak: 3,
        bestStreak: 5,
        completedDates: ["2026-12-13", "2026-12-14", "2026-12-15"],
        graceDaysUsed: 0,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Valid Workout log & plan
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("workouts")
      .doc("workout_1")
      .set({
        userId: ALICE_UID,
        exerciseName: "Push-ups",
        difficulty: "BEGINNER",
        repsCompleted: 15,
        durationSeconds: 180,
        restSeconds: 45,
        dateKey: "2026-12-15",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("workout_plans")
      .doc("plan_1")
      .set({
        userId: ALICE_UID,
        title: "Morning Strength",
        dayOfWeek: "Monday",
        exercises: ["Push-ups", "Squats", "Planks"],
        difficulty: "BEGINNER",
        restSeconds: 60,
        createdAt: ts,
        updatedAt: ts,
      })
  );
});

test("Health logs, Food logs, Walk sessions, and Scanned docs parity & bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Health log keyed by YYYY-MM-DD
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("health_logs")
      .doc("2026-12-15")
      .set({
        userId: ALICE_UID,
        dateKey: "2026-12-15",
        waterMl: 1250,
        sleepHours: 7.5,
        sleepSource: "MANUAL",
        sensorSteps: 4200,
        manualSteps: 0,
        wellnessNote: "Feeling energized",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Food log
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("food_logs")
      .doc("food_1")
      .set({
        userId: ALICE_UID,
        foodName: "Grilled Chicken Salad",
        confirmedByUser: true,
        portionSize: "1 medium bowl",
        ingredients: ["chicken breast", "spinach", "olive oil"],
        estimatedCalories: 420,
        estimatedProteinG: 38,
        estimatedCarbsG: 18,
        estimatedFatsG: 20,
        notableNutrients: ["Iron", "Vitamin A"],
        benefits: "Balanced lean protein and leafy greens.",
        mealSuggestion: "Pair with whole grain bread or fruit.",
        dateKey: "2026-12-15",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Walk session
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("walk_sessions")
      .doc("walk_1")
      .set({
        userId: ALICE_UID,
        mode: "WALK",
        distanceKm: 2.45,
        durationSeconds: 1800,
        avgSpeedKmh: 4.9,
        maxSpeedKmh: 6.2,
        routePoints: ["51.5074,-0.1278", "51.5080,-0.1285"],
        dateKey: "2026-12-15",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Scanned doc
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("scanned_docs")
      .doc("doc_1")
      .set({
        userId: ALICE_UID,
        title: "Lecture Notes",
        category: "STUDY",
        extractedText: "Mitochondria generate most cellular ATP.",
        aiSummary: "Summary of cellular respiration.",
        dateKey: "2026-12-15",
        createdAt: ts,
        updatedAt: ts,
      })
  );
});
