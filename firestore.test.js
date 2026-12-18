const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_dj_123";
const BOB_UID = "bob_dj_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTrackPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Neon Horizon",
    artist: "DeckFlow Studio",
    genre: "Melodic Techno",
    sourceType: "BUILTIN_STEM",
    builtinAssetId: "stem_neon_horizon",
    artworkKey: "cover_1",
    vjPreset: "CYBER_TUNNEL",
    durationMs: 180000,
    bpm: 126.0,
    musicalKey: "A minor",
    camelotCode: "8A",
    beatGridOffsetMs: 120,
    autoGainDb: -1.5,
    waveformBands: "a1b2c3d4e5f6",
    hotCues: [
      { index: 0, positionMs: 120, label: "INTRO", colorHex: "#00E5FF" },
    ],
    savedLoops: [
      { index: 0, startMs: 16000, endMs: 23619, beats: 16, label: "BUILD" },
    ],
    playCount: 0,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validPlaylistPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    name: "Peak Hour Crate",
    description: "126-132 BPM melodic weapons",
    trackIds: ["track_1", "track_2"],
    automixEnabled: true,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validMixPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Late Night Rooftop Set",
    durationMs: 245000,
    averageBpm: 127.5,
    trackTitles: ["Neon Horizon", "Solar Drift"],
    localWavPath: "/data/user/0/app/files/mix_01.wav",
    createdAt: past,
    updatedAt: past,
    ...overrides,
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

test("Unauthenticated users cannot read or write any tracks, playlists, or mixes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tracks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tracks").doc("t1").set(validTrackPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("mixes").get());
});

test("Owner can create, list, update cues/playCount, and delete tracks with strict rule parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tracksCol = aliceDb.collection("users").doc(ALICE_UID).collection("tracks");

  await assertSucceeds(tracksCol.doc("track_1").set(validTrackPayload(ALICE_UID)));
  await assertSucceeds(tracksCol.get());

  // Partial update: hotCues + savedLoops + updatedAt
  await assertSucceeds(
    tracksCol.doc("track_1").update({
      hotCues: [
        { index: 0, positionMs: 120, label: "INTRO", colorHex: "#00E5FF" },
        { index: 1, positionMs: 32000, label: "DROP", colorHex: "#FF5E3A" },
      ],
      savedLoops: [],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update: playCount increment
  await assertSucceeds(
    tracksCol.doc("track_1").update({
      playCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field ("shadow update")
  await assertFails(
    tracksCol.doc("track_1").update({
      playCount: 2,
      isAdmin: true,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    tracksCol.doc("track_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject @DocumentId "id" key in document payload
  await assertFails(
    tracksCol.doc("track_2").set(validTrackPayload(ALICE_UID, { id: "track_2" }))
  );

  // Reject future timestamp (> request.time)
  await assertFails(
    tracksCol.doc("track_3").set(validTrackPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject invalid BPM bounds
  await assertFails(
    tracksCol.doc("track_4").set(validTrackPayload(ALICE_UID, { bpm: 999.0 }))
  );

  await assertSucceeds(tracksCol.doc("track_1").delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's library", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("tracks").doc("t_alice").set(validTrackPayload(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).collection("playlists").doc("p_alice").set(validPlaylistPayload(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).collection("mixes").doc("m_alice").set(validMixPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tracks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tracks").doc("t_alice").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tracks").doc("t_alice").update({
      playCount: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("mixes").get());
});

test("Playlists and Mixes allow valid owner writes and reject invalid payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const playlistsCol = aliceDb.collection("users").doc(ALICE_UID).collection("playlists");
  const mixesCol = aliceDb.collection("users").doc(ALICE_UID).collection("mixes");

  await assertSucceeds(playlistsCol.doc("crate_1").set(validPlaylistPayload(ALICE_UID)));
  await assertSucceeds(
    playlistsCol.doc("crate_1").update({
      trackIds: ["track_1", "track_2", "track_3"],
      automixEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(playlistsCol.doc("crate_bad").set(validPlaylistPayload(ALICE_UID, { name: "" })));

  await assertSucceeds(mixesCol.doc("mix_1").set(validMixPayload(ALICE_UID)));
  await assertSucceeds(
    mixesCol.doc("mix_1").update({
      title: "Sunset Terrace Mix",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(mixesCol.doc("mix_bad").set(validMixPayload(ALICE_UID, { averageBpm: 15.0 })));
});
