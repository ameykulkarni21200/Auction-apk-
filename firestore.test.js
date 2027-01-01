const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const AUCTIONEER_UID = "auctioneer_1";
const ALICE_UID = "alice_bidder_2";
const BOB_UID = "bob_bidder_3";
const ROOM_CODE = "ARENA7";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function baseAuctionPayload(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    roomCode: ROOM_CODE,
    title: "Sunday Cricket Auction",
    auctioneerId: AUCTIONEER_UID,
    auctioneerName: "Host Raj",
    startingPurse: 50,
    basePrice: 1,
    minPlayersPerTeam: 4,
    status: "SETUP",
    activePlayerId: "",
    activePlayerName: "",
    activePlayerRole: "",
    currentBid: 0,
    highestBidderId: "",
    highestBidderName: "",
    highestBidderUserId: "",
    bidCount: 0,
    memberUids: [AUCTIONEER_UID],
    bidders: {},
    players: {},
    recentBids: [],
    lastEventText: "Auction room created",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function bidderEntry(uid, name, overrides = {}) {
  return {
    bidderId: uid,
    name,
    ownerUserId: uid,
    manualEntry: false,
    amountLeft: 50,
    amountSpent: 0,
    playersOwned: 0,
    avatarColorIndex: 1,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("auctions").doc(ROOM_CODE).get());
  await assertFails(db.collection("auctions").doc(ROOM_CODE).set(baseAuctionPayload()));
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("memberships").get());
});

test("User profile and memberships are isolated per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memberships").doc(ROOM_CODE).set({
      userId: ALICE_UID,
      roomCode: ROOM_CODE,
      title: "Sunday Cricket Auction",
      role: "BIDDER",
      auctioneerName: "Host Raj",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's profile or memberships
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memberships").get());

  // Alice can list her own memberships
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("memberships").get());
});

test("Auctioneer creates room, adds players, and locks minPlayersPerTeam once LIVE", async () => {
  const hostDb = testEnv.authenticatedContext(AUCTIONEER_UID).firestore();
  const payload = baseAuctionPayload();

  // Reject ghost field / @DocumentId 'id'
  await assertFails(hostDb.collection("auctions").doc(ROOM_CODE).set({ ...payload, id: ROOM_CODE }));
  // Reject non-multiple-of-50 starting purse
  await assertFails(hostDb.collection("auctions").doc(ROOM_CODE).set({ ...payload, startingPurse: 120, basePrice: 2 }));
  // Reject above max starting purse (50,00,000)
  await assertFails(hostDb.collection("auctions").doc(ROOM_CODE).set({ ...payload, startingPurse: 5000050, basePrice: 100001 }));
  // Reject invalid basePrice (0 or above startingPurse)
  await assertFails(hostDb.collection("auctions").doc(ROOM_CODE).set({ ...payload, startingPurse: 500, basePrice: 0 }));
  await assertFails(hostDb.collection("auctions").doc(ROOM_CODE).set({ ...payload, startingPurse: 500, basePrice: 501 }));
  // Allow exact max starting purse (50,00,000 -> base 1,00,000)
  await assertSucceeds(hostDb.collection("auctions").doc("MAX50L").set({ ...payload, roomCode: "MAX50L", startingPurse: 5000000, basePrice: 100000 }));
  // Reject future timestamp
  await assertFails(
    hostDb.collection("auctions").doc(ROOM_CODE).set({ ...payload, createdAt: new Date(Date.now() + 60000) })
  );

  // Valid create succeeds
  await assertSucceeds(hostDb.collection("auctions").doc(ROOM_CODE).set(payload));

  // Unfiltered list fails; member-scoped list succeeds
  await assertFails(hostDb.collection("auctions").get());
  await assertSucceeds(hostDb.collection("auctions").where("auctioneerId", "==", AUCTIONEER_UID).get());

  // Can update minPlayersPerTeam in SETUP
  await assertSucceeds(
    hostDb.collection("auctions").doc(ROOM_CODE).update({
      minPlayersPerTeam: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Go LIVE with a player
  await assertSucceeds(
    hostDb.collection("auctions").doc(ROOM_CODE).update({
      status: "LIVE",
      activePlayerId: "p_1",
      activePlayerName: "Virat K",
      activePlayerRole: "Batsman",
      players: {
        p_1: {
          playerId: "p_1",
          name: "Virat K",
          roleLabel: "Batsman",
          basePrice: 1,
          status: "LIVE",
          soldToBidderId: "",
          soldToName: "",
          soldPrice: 0,
          orderIndex: 0,
        },
      },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Once LIVE, minPlayersPerTeam, startingPurse, and basePrice cannot change
  await assertFails(
    hostDb.collection("auctions").doc(ROOM_CODE).update({
      minPlayersPerTeam: 2,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    hostDb.collection("auctions").doc(ROOM_CODE).update({
      basePrice: 5,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    hostDb.collection("auctions").doc(ROOM_CODE).update({
      startingPurse: 500,
      basePrice: 10,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Friend can join room with 50 Rs purse and cannot tamper with other bidders", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("auctions").doc(ROOM_CODE).set(
      baseAuctionPayload({
        memberUids: [AUCTIONEER_UID, BOB_UID],
        bidders: { [BOB_UID]: bidderEntry(BOB_UID, "Bob") },
      })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("auctions").doc(ROOM_CODE);

  // Reject joining with hacked purse (55 Rs instead of 50 Rs)
  await assertFails(
    docRef.update({
      memberUids: [AUCTIONEER_UID, BOB_UID, ALICE_UID],
      bidders: {
        [BOB_UID]: bidderEntry(BOB_UID, "Bob"),
        [ALICE_UID]: bidderEntry(ALICE_UID, "Alice", { amountLeft: 55 }),
      },
      lastEventText: "Alice joined",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampering with Bob's purse while joining
  await assertFails(
    docRef.update({
      memberUids: [AUCTIONEER_UID, BOB_UID, ALICE_UID],
      bidders: {
        [BOB_UID]: bidderEntry(BOB_UID, "Bob", { amountLeft: 10 }),
        [ALICE_UID]: bidderEntry(ALICE_UID, "Alice"),
      },
      lastEventText: "Alice joined",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid join succeeds
  await assertSucceeds(
    docRef.update({
      memberUids: [AUCTIONEER_UID, BOB_UID, ALICE_UID],
      bidders: {
        [BOB_UID]: bidderEntry(BOB_UID, "Bob"),
        [ALICE_UID]: bidderEntry(ALICE_UID, "Alice"),
      },
      lastEventText: "Alice joined the auction",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Server-side max-bid formula enforced strictly on live friend bids", async () => {
  // minPlayersPerTeam = 5, Alice has amountLeft = 10, playersOwned = 2
  // If Alice wins this player -> owned becomes 3 -> still needs 2 more -> must reserve 2 Rs
  // MAX ALLOWED BID FOR ALICE = 10 - 2 = 8 Rs
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("auctions").doc(ROOM_CODE).set(
      baseAuctionPayload({
        status: "LIVE",
        minPlayersPerTeam: 5,
        activePlayerId: "p_1",
        activePlayerName: "Rohit S",
        activePlayerRole: "Opener",
        currentBid: 7,
        highestBidderId: BOB_UID,
        highestBidderName: "Bob",
        highestBidderUserId: BOB_UID,
        bidCount: 1,
        memberUids: [AUCTIONEER_UID, ALICE_UID, BOB_UID],
        bidders: {
          [ALICE_UID]: bidderEntry(ALICE_UID, "Alice", { amountLeft: 10, amountSpent: 40, playersOwned: 2 }),
          [BOB_UID]: bidderEntry(BOB_UID, "Bob", { amountLeft: 40, amountSpent: 10, playersOwned: 1 }),
        },
      })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const docRefAlice = aliceDb.collection("auctions").doc(ROOM_CODE);

  // Alice tries to jump from 7 -> 9 Rs (exceeds both +1 step and max allowed 8 Rs!)
  await assertFails(
    docRefAlice.update({
      currentBid: 9,
      highestBidderId: ALICE_UID,
      highestBidderName: "Alice",
      highestBidderUserId: ALICE_UID,
      bidCount: 2,
      recentBids: [{ bidderName: "Alice", amount: 9, playerId: "p_1" }],
      lastEventText: "Alice bid Rs 9",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob tries to outbid himself (currently leading)
  await assertFails(
    bobDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 8,
      highestBidderId: BOB_UID,
      highestBidderName: "Bob",
      highestBidderUserId: BOB_UID,
      bidCount: 2,
      recentBids: [{ bidderName: "Bob", amount: 8, playerId: "p_1" }],
      lastEventText: "Bob bid Rs 8",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice bids exactly 8 Rs (+1 increment and her max allowed) -> SUCCEEDS!
  await assertSucceeds(
    docRefAlice.update({
      currentBid: 8,
      highestBidderId: ALICE_UID,
      highestBidderName: "Alice",
      highestBidderUserId: ALICE_UID,
      bidCount: 2,
      recentBids: [{ bidderName: "Alice", amount: 8, playerId: "p_1" }],
      lastEventText: "Alice bid Rs 8",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Full squad bidder is strictly blocked from bidding even with money left", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("auctions").doc(ROOM_CODE).set(
      baseAuctionPayload({
        status: "LIVE",
        minPlayersPerTeam: 5,
        activePlayerId: "p_11",
        activePlayerName: "Jasprit B",
        activePlayerRole: "Bowler",
        currentBid: 1,
        highestBidderId: BOB_UID,
        highestBidderName: "Bob",
        highestBidderUserId: BOB_UID,
        bidCount: 1,
        memberUids: [AUCTIONEER_UID, ALICE_UID, BOB_UID],
        bidders: {
          [ALICE_UID]: bidderEntry(ALICE_UID, "Alice", { amountLeft: 12, amountSpent: 38, playersOwned: 5 }),
          [BOB_UID]: bidderEntry(BOB_UID, "Bob", { amountLeft: 30, amountSpent: 20, playersOwned: 3 }),
        },
      })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 2,
      highestBidderId: ALICE_UID,
      highestBidderName: "Alice",
      highestBidderUserId: ALICE_UID,
      bidCount: 2,
      recentBids: [{ bidderName: "Alice", amount: 2, playerId: "p_11" }],
      lastEventText: "Alice bid Rs 2",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Custom scaled purse (500 -> base 10) enforces exact purse on join, lock on LIVE, and scaled max-bid", async () => {
  const hostDb = testEnv.authenticatedContext(AUCTIONEER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Host creates room with 50 purse then updates to 500 (basePrice 10) in SETUP
  await assertSucceeds(hostDb.collection("auctions").doc(ROOM_CODE).set(baseAuctionPayload()));
  await assertSucceeds(
    hostDb.collection("auctions").doc(ROOM_CODE).update({
      startingPurse: 500,
      basePrice: 10,
      minPlayersPerTeam: 5,
      lastEventText: "Total purse set to Rs 500",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Friend cannot join with old 50 purse on a 500 room
  await assertFails(
    aliceDb.collection("auctions").doc(ROOM_CODE).update({
      memberUids: [AUCTIONEER_UID, ALICE_UID],
      bidders: {
        [ALICE_UID]: bidderEntry(ALICE_UID, "Alice", { amountLeft: 50 }),
      },
      lastEventText: "Alice joined",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Friend joins with matching 500 purse -> SUCCEEDS
  await assertSucceeds(
    aliceDb.collection("auctions").doc(ROOM_CODE).update({
      memberUids: [AUCTIONEER_UID, ALICE_UID],
      bidders: {
        [ALICE_UID]: bidderEntry(ALICE_UID, "Alice", { amountLeft: 500 }),
      },
      lastEventText: "Alice joined",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Seed LIVE scaled state: fixed=5, basePrice=10, Alice has 120 left & 2 owned -> max = 120 - (5 - 3)*10 = 100
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("auctions").doc(ROOM_CODE).set(
      baseAuctionPayload({
        startingPurse: 500,
        basePrice: 10,
        minPlayersPerTeam: 5,
        status: "LIVE",
        activePlayerId: "p_2",
        activePlayerName: "Shubman G",
        activePlayerRole: "Batsman",
        currentBid: 90,
        highestBidderId: BOB_UID,
        highestBidderName: "Bob",
        highestBidderUserId: BOB_UID,
        bidCount: 1,
        memberUids: [AUCTIONEER_UID, ALICE_UID, BOB_UID],
        bidders: {
          [ALICE_UID]: bidderEntry(ALICE_UID, "Alice", { amountLeft: 120, amountSpent: 380, playersOwned: 2 }),
          [BOB_UID]: bidderEntry(BOB_UID, "Bob", { amountLeft: 400, amountSpent: 100, playersOwned: 1 }),
        },
      })
    );
  });

  // Jumping more than +10 (90 -> 110) denied
  await assertFails(
    aliceDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 110,
      highestBidderId: ALICE_UID,
      highestBidderName: "Alice",
      highestBidderUserId: ALICE_UID,
      bidCount: 2,
      recentBids: [{ bidderName: "Alice", amount: 110, playerId: "p_2" }],
      lastEventText: "Alice bid Rs 110",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Wrong increment (90 -> 95) denied
  await assertFails(
    aliceDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 95,
      highestBidderId: ALICE_UID,
      highestBidderName: "Alice",
      highestBidderUserId: ALICE_UID,
      bidCount: 2,
      recentBids: [{ bidderName: "Alice", amount: 95, playerId: "p_2" }],
      lastEventText: "Alice bid Rs 95",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Exact +10 step to max allowed (90 -> 100) allowed
  await assertSucceeds(
    aliceDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 100,
      highestBidderId: ALICE_UID,
      highestBidderName: "Alice",
      highestBidderUserId: ALICE_UID,
      bidCount: 2,
      recentBids: [{ bidderName: "Alice", amount: 100, playerId: "p_2" }],
      lastEventText: "Alice bid Rs 100",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Host can adjust bidIncrement live and counter-bid turn works with 3+ bidders", async () => {
  const CAROL_UID = "carol_bidder_4";
  const hostDb = testEnv.authenticatedContext(AUCTIONEER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("auctions").doc(ROOM_CODE).set(
      baseAuctionPayload({
        status: "LIVE",
        bidIncrement: 1,
        minPlayersPerTeam: 4,
        activePlayerId: "p_3",
        activePlayerName: "MS Dhoni",
        activePlayerRole: "Wicket-Keeper",
        currentBid: 1,
        highestBidderId: ALICE_UID,
        highestBidderName: "Alice",
        highestBidderUserId: ALICE_UID,
        awaitingBidderId: "",
        awaitingBidderName: "",
        bidCount: 1,
        memberUids: [AUCTIONEER_UID, ALICE_UID, BOB_UID, CAROL_UID],
        bidders: {
          [ALICE_UID]: bidderEntry(ALICE_UID, "Alice", { amountLeft: 50, playersOwned: 0 }),
          [BOB_UID]: bidderEntry(BOB_UID, "Bob", { amountLeft: 50, playersOwned: 0 }),
          [CAROL_UID]: bidderEntry(CAROL_UID, "Carol", { amountLeft: 50, playersOwned: 0 }),
        },
      })
    );
  });

  // Friend cannot change bidIncrement
  await assertFails(
    aliceDb.collection("auctions").doc(ROOM_CODE).update({
      bidIncrement: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Host changes bidIncrement live from 1 -> 5 -> SUCCEEDS
  await assertSucceeds(
    hostDb.collection("auctions").doc(ROOM_CODE).update({
      bidIncrement: 5,
      lastEventText: "Bid increment changed to +Rs 5",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob tries old +1 step (1 -> 2) -> DENIED
  await assertFails(
    bobDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 2,
      highestBidderId: BOB_UID,
      highestBidderName: "Bob",
      highestBidderUserId: BOB_UID,
      awaitingBidderId: ALICE_UID,
      awaitingBidderName: "Alice",
      bidCount: 2,
      recentBids: [{ bidderName: "Bob", amount: 2, playerId: "p_3" }],
      lastEventText: "Bob bid Rs 2",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Bob tries skipping awaitingBidderId when >2 bidders and Alice is eligible -> DENIED
  await assertFails(
    bobDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 6,
      highestBidderId: BOB_UID,
      highestBidderName: "Bob",
      highestBidderUserId: BOB_UID,
      awaitingBidderId: "",
      awaitingBidderName: "",
      bidCount: 2,
      recentBids: [{ bidderName: "Bob", amount: 6, playerId: "p_3" }],
      lastEventText: "Bob bid Rs 6",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Bob bids +5 (1 -> 6) and sets awaitingBidderId = Alice -> SUCCEEDS
  await assertSucceeds(
    bobDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 6,
      highestBidderId: BOB_UID,
      highestBidderName: "Bob",
      highestBidderUserId: BOB_UID,
      awaitingBidderId: ALICE_UID,
      awaitingBidderName: "Alice",
      bidCount: 2,
      recentBids: [{ bidderName: "Bob", amount: 6, playerId: "p_3" }],
      lastEventText: "Bob bid Rs 6 — asking Alice",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Carol cannot cut in while Alice is asked to counter-bid
  await assertFails(
    carolDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 11,
      highestBidderId: CAROL_UID,
      highestBidderName: "Carol",
      highestBidderUserId: CAROL_UID,
      awaitingBidderId: BOB_UID,
      awaitingBidderName: "Bob",
      bidCount: 3,
      recentBids: [{ bidderName: "Carol", amount: 11, playerId: "p_3" }],
      lastEventText: "Carol bid Rs 11",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Carol cannot pass on Alice's behalf
  await assertFails(
    carolDb.collection("auctions").doc(ROOM_CODE).update({
      awaitingBidderId: "",
      awaitingBidderName: "",
      lastEventText: "Carol tried to pass",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Alice passes -> opens the floor
  await assertSucceeds(
    aliceDb.collection("auctions").doc(ROOM_CODE).update({
      awaitingBidderId: "",
      awaitingBidderName: "",
      lastEventText: "Alice passed — floor open!",
      updatedAt: new Date(Date.now() - 250),
    })
  );

  // Now Carol can bid +5 (6 -> 11), asking Bob!
  await assertSucceeds(
    carolDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 11,
      highestBidderId: CAROL_UID,
      highestBidderName: "Carol",
      highestBidderUserId: CAROL_UID,
      awaitingBidderId: BOB_UID,
      awaitingBidderName: "Bob",
      bidCount: 3,
      recentBids: [{ bidderName: "Carol", amount: 11, playerId: "p_3" }],
      lastEventText: "Carol bid Rs 11 — asking Bob",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Custom setup basePrice is locked once LIVE and governs live opening bid and reserve formula", async () => {
  const hostDb = testEnv.authenticatedContext(AUCTIONEER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(hostDb.collection("auctions").doc(ROOM_CODE).set(baseAuctionPayload()));

  // Host sets custom basePrice = 5 (on 50 purse) in SETUP -> SUCCEEDS
  await assertSucceeds(
    hostDb.collection("auctions").doc(ROOM_CODE).update({
      basePrice: 5,
      bidIncrement: 5,
      lastEventText: "Common base price set to Rs 5",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Seed LIVE state with custom basePrice=5, fixed=4, Alice has 20 left & 1 owned -> reserve (4-2)*5=10 -> max=10
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("auctions").doc(ROOM_CODE).set(
      baseAuctionPayload({
        startingPurse: 50,
        basePrice: 5,
        bidIncrement: 5,
        minPlayersPerTeam: 4,
        status: "LIVE",
        activePlayerId: "p_9",
        activePlayerName: "K L Rahul",
        activePlayerRole: "Batsman",
        currentBid: 0,
        highestBidderId: "",
        highestBidderName: "",
        highestBidderUserId: "",
        bidCount: 0,
        memberUids: [AUCTIONEER_UID, ALICE_UID, BOB_UID],
        bidders: {
          [ALICE_UID]: bidderEntry(ALICE_UID, "Alice", { amountLeft: 20, amountSpent: 30, playersOwned: 1 }),
          [BOB_UID]: bidderEntry(BOB_UID, "Bob", { amountLeft: 50, amountSpent: 0, playersOwned: 0 }),
        },
      })
    );
  });

  // Host cannot change basePrice mid-auction
  await assertFails(
    hostDb.collection("auctions").doc(ROOM_CODE).update({
      basePrice: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Opening bid of 1 (old default) is DENIED; exact custom basePrice (5) SUCCEEDS
  await assertFails(
    aliceDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 1,
      highestBidderId: ALICE_UID,
      highestBidderName: "Alice",
      highestBidderUserId: ALICE_UID,
      awaitingBidderId: "",
      awaitingBidderName: "",
      bidCount: 1,
      recentBids: [{ bidderName: "Alice", amount: 1, playerId: "p_9" }],
      lastEventText: "Alice bid Rs 1",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 5,
      highestBidderId: ALICE_UID,
      highestBidderName: "Alice",
      highestBidderUserId: ALICE_UID,
      awaitingBidderId: "",
      awaitingBidderName: "",
      bidCount: 1,
      recentBids: [{ bidderName: "Alice", amount: 5, playerId: "p_9" }],
      lastEventText: "Alice bid Rs 5",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob raises to 10 (still reserving for squad) -> SUCCEEDS; Alice now tries 15 (exceeds max=10 under basePrice=5 reserve!) -> DENIED
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bobDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 10,
      highestBidderId: BOB_UID,
      highestBidderName: "Bob",
      highestBidderUserId: BOB_UID,
      awaitingBidderId: "",
      awaitingBidderName: "",
      bidCount: 2,
      recentBids: [{ bidderName: "Bob", amount: 10, playerId: "p_9" }],
      lastEventText: "Bob bid Rs 10",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    aliceDb.collection("auctions").doc(ROOM_CODE).update({
      currentBid: 15,
      highestBidderId: ALICE_UID,
      highestBidderName: "Alice",
      highestBidderUserId: ALICE_UID,
      awaitingBidderId: "",
      awaitingBidderName: "",
      bidCount: 3,
      recentBids: [{ bidderName: "Alice", amount: 15, playerId: "p_9" }],
      lastEventText: "Alice bid Rs 15",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});
