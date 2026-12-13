const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_jee_1";
const BOB_UID = "bob_jee_2";
const CHARLIE_UID = "charlie_jee_3";
const ADMIN_UID = "admin_jee_9";
const ADMIN_EMAIL = "xtreamsaurabh777@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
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

function sampleUserProfile(uid, username = "alice_jee") {
  const now = pastDate(5000);
  return {
    userId: uid,
    email: `${username}@example.com`,
    username,
    fullName: "Alice Sharma",
    studentClass: "12th",
    examTarget: "Both",
    targetYear: 2027,
    coachingName: "Allen Kota",
    dailyGoalMinutes: 360,
    weeklyGoalMinutes: 2520,
    monthlyGoalMinutes: 10800,
    physicsGoalMinutes: 120,
    chemistryGoalMinutes: 120,
    mathsGoalMinutes: 120,
    showOnLeaderboard: true,
    suspended: false,
    createdAt: now,
    updatedAt: now,
  };
}

function samplePublicProfile(uid, username = "alice_jee", showOnLeaderboard = true) {
  const now = pastDate(5000);
  return {
    userId: uid,
    username,
    displayName: "Alice Sharma",
    studentClass: "12th",
    examTarget: "Both",
    targetYear: 2027,
    dailyStudyMinutes: 240,
    weeklyStudyMinutes: 1400,
    monthlyStudyMinutes: 5200,
    completedTasksCount: 18,
    streakDays: 9,
    consistencyScore: 86,
    showOnLeaderboard,
    suspended: false,
    createdAt: now,
    updatedAt: now,
  };
}

function sampleStudySession(uid) {
  const now = pastDate(4000);
  return {
    userId: uid,
    subject: "PHYSICS",
    chapter: "Electrostatics",
    durationSeconds: 3600,
    breakSeconds: 300,
    mode: "POMODORO",
    notes: "Solved 25 HC Verma numericals",
    dateKey: "2026-12-13",
    startedAtMillis: Date.now() - 4000000,
    endedAtMillis: Date.now() - 400000,
    createdAt: now,
    updatedAt: now,
  };
}

function sampleStudyTask(uid) {
  const now = pastDate(4000);
  return {
    userId: uid,
    title: "Complete Electrostatics notes",
    description: "Revise Gauss law applications",
    subject: "PHYSICS",
    chapter: "Electrostatics",
    priority: "HIGH",
    dueDateKey: "2026-12-13",
    completed: false,
    createdAt: now,
    updatedAt: now,
  };
}

function sampleGroup(creatorId, memberUids = [creatorId], requiresApproval = false) {
  const now = pastDate(5000);
  return {
    name: "IIT Bombay 2027 Squad",
    description: "Daily 8-hour JEE Advanced grind and doubt solving",
    inviteCode: "IIT2027A",
    rulesText: "Stay focused and respectful",
    creatorId,
    adminIds: [creatorId],
    memberUids,
    memberCount: memberUids.length,
    requiresApproval,
    searchable: true,
    totalWeeklyMinutes: 0,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("groups").where("searchable", "==", true).get());
  await assertFails(unauthDb.collection("publicProfiles").where("showOnLeaderboard", "==", true).get());
  await assertFails(unauthDb.collection("reports").get());
});

test("User profile PII isolation, owner updates, and self-suspension guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(sampleUserProfile(ALICE_UID))
  );

  // Bob cannot read Alice's private profile (PII isolation)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Alice can update her own study goal
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 420,
      updatedAt: pastDate(1000),
    })
  );

  // Alice cannot inject ghost field or self-suspend
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      suspended: true,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 480,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Public profiles respect leaderboard opt-out privacy", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("publicProfiles").doc(ALICE_UID).set(
      samplePublicProfile(ALICE_UID, "alice_jee", true)
    );
    await ctx.firestore().collection("publicProfiles").doc(BOB_UID).set(
      samplePublicProfile(BOB_UID, "bob_private", false)
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Alice can read visible profiles and query visible leaderboard
  await assertSucceeds(
    aliceDb.collection("publicProfiles").where("showOnLeaderboard", "==", true).get()
  );
  // Alice cannot read Bob's hidden profile
  await assertFails(aliceDb.collection("publicProfiles").doc(BOB_UID).get());
  // Bob can still read his own hidden profile
  await assertSucceeds(bobDb.collection("publicProfiles").doc(BOB_UID).get());
  // Unfiltered list fails for regular student
  await assertFails(aliceDb.collection("publicProfiles").get());
});

test("Study sessions & tasks: owner-scoped CRUD and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Create session with deterministic client UUID
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studySessions").doc("sess_uuid_1").set(
      sampleStudySession(ALICE_UID)
    )
  );
  // List own subcollection works even when empty or populated
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studySessions").get()
  );
  // Bob denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("studySessions").get()
  );

  // Create & update task
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_uuid_1").set(
      sampleStudyTask(ALICE_UID)
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_uuid_1").update({
      completed: true,
      completedAtMillis: Date.now(),
      updatedAt: pastDate(1000),
    })
  );
  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_uuid_1").update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  // Reject @DocumentId 'id' in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_uuid_2").set({
      ...sampleStudyTask(ALICE_UID),
      id: "task_uuid_2",
    })
  );
});

test("Study groups: creation, open join, 50-member hard limit, and member-only chat", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Alice creates a free group
  await assertSucceeds(
    aliceDb.collection("groups").doc("grp_1").set(sampleGroup(ALICE_UID))
  );

  // Discover searchable groups
  await assertSucceeds(
    bobDb.collection("groups").where("searchable", "==", true).get()
  );
  // Joined groups query
  await assertSucceeds(
    aliceDb.collection("groups").where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Non-member Charlie cannot read private group messages
  await assertFails(
    charlieDb.collection("groups").doc("grp_1").collection("messages").get()
  );

  // Bob self-joins open group
  await assertSucceeds(
    bobDb.collection("groups").doc("grp_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Bob (member) can send chat & doubt messages, but NOT admin announcements
  await assertSucceeds(
    bobDb.collection("groups").doc("grp_1").collection("messages").doc("msg_1").set({
      groupId: "grp_1",
      senderId: BOB_UID,
      senderName: "Bob Verma",
      senderUsername: "bob_jee",
      text: "How to solve rotational inertia for a hollow cone?",
      channel: "DOUBTS",
      subjectTag: "PHYSICS",
      attachmentType: "NONE",
      pinned: false,
      reactionUids: [],
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    bobDb.collection("groups").doc("grp_1").collection("messages").doc("msg_ann").set({
      groupId: "grp_1",
      senderId: BOB_UID,
      senderName: "Bob Verma",
      senderUsername: "bob_jee",
      text: "Fake announcement",
      channel: "ANNOUNCEMENT",
      attachmentType: "NONE",
      pinned: false,
      reactionUids: [],
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Alice (group admin) CAN send announcements and pin messages
  await assertSucceeds(
    aliceDb.collection("groups").doc("grp_1").collection("messages").doc("msg_ann_ok").set({
      groupId: "grp_1",
      senderId: ALICE_UID,
      senderName: "Alice Sharma",
      senderUsername: "alice_jee",
      text: "Sunday Full Syllabus Mock Test at 9 AM!",
      channel: "ANNOUNCEMENT",
      attachmentType: "NONE",
      pinned: true,
      reactionUids: [],
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Test strict 50-member limit enforcement on server
  const fiftyMembers = Array.from({ length: 50 }, (_, i) => `member_${i}`);
  fiftyMembers[0] = ALICE_UID;
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("groups").doc("grp_full").set(
      sampleGroup(ALICE_UID, fiftyMembers, false)
    );
  });

  // 51st member MUST be rejected by rules
  await assertFails(
    charlieDb.collection("groups").doc("grp_full").update({
      memberUids: [...fiftyMembers, CHARLIE_UID],
      memberCount: 51,
      updatedAt: pastDate(1000),
    })
  );
});

test("Admin RBAC & Email Spoofing Protection", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(sampleUserProfile(BOB_UID, "bob_jee"));
    await ctx.firestore().collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      reporterUsername: "alice_jee",
      targetUserId: BOB_UID,
      reason: "Spamming links in group",
      status: "OPEN",
      createdAt: pastDate(3000),
      updatedAt: pastDate(3000),
    });
  });

  // Spoofed admin email with email_verified: false MUST fail
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofedAdminDb.collection("reports").get());
  await assertFails(spoofedAdminDb.collection("users").doc(BOB_UID).update({
    suspended: true,
    updatedAt: pastDate(1000),
  }));

  // Verified bootstrapped admin succeeds
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(realAdminDb.collection("reports").get());
  await assertSucceeds(realAdminDb.collection("users").get());
  await assertSucceeds(
    realAdminDb.collection("users").doc(BOB_UID).update({
      suspended: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    realAdminDb.collection("reports").doc("rep_1").update({
      status: "RESOLVED",
      updatedAt: pastDate(1000),
    })
  );
});
