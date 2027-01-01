package com.example.data

import android.content.Context
import com.example.R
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
import java.util.UUID

class AuctionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before continuing.")

    private fun requireDisplayName(fallback: String = "Bidder"): String {
        val raw = auth.currentUser?.displayName?.trim()
        return if (!raw.isNullOrBlank()) raw.take(60) else fallback.take(60)
    }

    // --- Real-time Streams ---

    fun observeMemberships(userId: String): Flow<List<AuctionMembership>> = flow {
        val path = "users/$userId/memberships"
        emitAll(
            db.collection("users").document(userId).collection("memberships")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AuctionMembership::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAuction(roomCode: String): Flow<AuctionRoom?> = flow {
        val normalized = roomCode.trim().uppercase()
        val path = "auctions/$normalized"
        emitAll(
            db.collection("auctions").document(normalized)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        AuctionRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    // --- User Profile ---

    suspend fun ensureUserProfile(displayNameOverride: String? = null): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = (displayNameOverride?.trim()?.takeIf { it.isNotBlank() }
                ?: requireDisplayName("Player")).take(60)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Lobby Actions ---

    suspend fun createAuction(
        title: String,
        fixedPlayersPerTeam: Int,
        auctioneerName: String,
        startingPurse: Long = AuctionConstants.DEFAULT_STARTING_PURSE,
    ): Result<String> {
        var path = "auctions"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            val cleanHost = auctioneerName.trim().ifBlank { requireDisplayName("Auctioneer") }.take(60)
            require(cleanTitle.isNotEmpty()) { "Enter an auction name" }
            require(fixedPlayersPerTeam in AuctionConstants.MIN_PLAYERS_LOWER_BOUND..AuctionConstants.MIN_PLAYERS_UPPER_BOUND) {
                "Fixed players must be between ${AuctionConstants.MIN_PLAYERS_LOWER_BOUND} and ${AuctionConstants.MIN_PLAYERS_UPPER_BOUND}"
            }
            require(AuctionConstants.isValidStartingPurse(startingPurse)) {
                "Total purse must be a multiple of ₹${AuctionConstants.PURSE_MULTIPLE} between ₹${AuctionConstants.MIN_STARTING_PURSE} and ₹${AuctionConstants.MAX_STARTING_PURSE}"
            }
            val basePrice = AuctionConstants.basePriceForPurse(startingPurse)

            // Pick a guaranteed unused 6-char room code
            var roomCode = AuctionConstants.generateRoomCode()
            repeat(5) {
                val exists = db.collection("auctions").document(roomCode).get().await().exists()
                if (!exists) return@repeat
                roomCode = AuctionConstants.generateRoomCode()
            }
            path = "auctions/$roomCode"

            val auctionPayload = mapOf(
                "roomCode" to roomCode,
                "title" to cleanTitle,
                "auctioneerId" to uid,
                "auctioneerName" to cleanHost,
                "startingPurse" to startingPurse,
                "basePrice" to basePrice,
                "bidIncrement" to basePrice,
                "minPlayersPerTeam" to fixedPlayersPerTeam.toLong(),
                "status" to AuctionStatus.SETUP.name,
                "activePlayerId" to "",
                "activePlayerName" to "",
                "activePlayerRole" to "",
                "currentBid" to 0L,
                "highestBidderId" to "",
                "highestBidderName" to "",
                "highestBidderUserId" to "",
                "awaitingBidderId" to "",
                "awaitingBidderName" to "",
                "bidCount" to 0L,
                "memberUids" to listOf(uid),
                "bidders" to emptyMap<String, Any>(),
                "players" to emptyMap<String, Any>(),
                "recentBids" to emptyList<Map<String, Any>>(),
                "lastEventText" to "$cleanHost created the auction room",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val membershipPayload = mapOf(
                "userId" to uid,
                "roomCode" to roomCode,
                "title" to cleanTitle,
                "role" to MemberRole.AUCTIONEER.name,
                "auctioneerName" to cleanHost,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val batch = db.batch()
            batch.set(db.collection("auctions").document(roomCode), auctionPayload)
            batch.set(
                db.collection("users").document(uid).collection("memberships").document(roomCode),
                membershipPayload,
            )
            batch.commit().await()
            Result.success(roomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinAuctionByCode(rawCode: String, bidderNameInput: String): Result<String> {
        val code = rawCode.trim().uppercase()
        val path = "auctions/$code"
        return try {
            val uid = requireUserId()
            require(code.length == 6 && code.all { it.isLetterOrDigit() }) {
                "Enter a valid 6-character room code"
            }
            val cleanName = bidderNameInput.trim().ifBlank { requireDisplayName("Bidder") }.take(60)
            val auctionRef = db.collection("auctions").document(code)

            val roomMeta = db.runTransaction { tx ->
                val snap = tx.get(auctionRef)
                if (!snap.exists()) {
                    throw IllegalArgumentException("Room \"$code\" not found. Check the code and try again.")
                }
                val room = snap.toObject(
                    AuctionRoom::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: throw IllegalStateException("Could not read auction room.")

                val isHost = room.auctioneerId == uid
                val alreadyMember = uid in room.memberUids
                if (!isHost && !alreadyMember) {
                    if (room.parsedStatus == AuctionStatus.COMPLETED) {
                        throw IllegalStateException("This auction has already ended.")
                    }
                    if (room.bidders.size >= AuctionConstants.MAX_BIDDERS) {
                        throw IllegalStateException("This auction room is full.")
                    }
                    val colorIndex = (room.bidders.size % 8).toLong()
                    val newBidder = BidderEntry(
                        bidderId = uid,
                        name = cleanName,
                        ownerUserId = uid,
                        manualEntry = false,
                        amountLeft = room.startingPurse,
                        amountSpent = 0L,
                        playersOwned = 0L,
                        avatarColorIndex = colorIndex,
                    )
                    val updatedBidders = room.bidders.mapValues { it.value.toMap() }.toMutableMap()
                    updatedBidders[uid] = newBidder.toMap()
                    val updatedMembers = room.memberUids + uid

                    tx.update(
                        auctionRef,
                        mapOf(
                            "memberUids" to updatedMembers,
                            "bidders" to updatedBidders,
                            "lastEventText" to "$cleanName joined with ₹${room.startingPurse} purse",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                Triple(room.title, room.auctioneerName, if (isHost) MemberRole.AUCTIONEER else MemberRole.BIDDER)
            }.await()

            val membershipRef = db.collection("users").document(uid)
                .collection("memberships").document(code)
            val existingMembership = membershipRef.get().await()
            if (existingMembership.exists()) {
                membershipRef.update(
                    mapOf(
                        "title" to roomMeta.first,
                        "role" to roomMeta.third.name,
                        "auctioneerName" to roomMeta.second,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                membershipRef.set(
                    mapOf(
                        "userId" to uid,
                        "roomCode" to code,
                        "title" to roomMeta.first,
                        "role" to roomMeta.third.name,
                        "auctioneerName" to roomMeta.second,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveMembership(roomCode: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/memberships/$roomCode"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Auctioneer Setup Controls ---

    suspend fun updateFixedPlayersPerTeam(roomCode: String, newFixed: Int): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            require(newFixed in AuctionConstants.MIN_PLAYERS_LOWER_BOUND..AuctionConstants.MIN_PLAYERS_UPPER_BOUND) {
                "Fixed players must be between ${AuctionConstants.MIN_PLAYERS_LOWER_BOUND} and ${AuctionConstants.MIN_PLAYERS_UPPER_BOUND}"
            }
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can change this rule." }
                check(room.parsedStatus == AuctionStatus.SETUP) { "Fixed players per team is locked once the auction starts." }
                val base = room.effectiveBasePrice
                check(base * newFixed <= room.startingPurse) {
                    "Lower base price (currently ₹$base) or raise total purse so teams can afford $newFixed players."
                }
                tx.update(
                    ref,
                    mapOf(
                        "minPlayersPerTeam" to newFixed.toLong(),
                        "lastEventText" to "Fixed squad set to $newFixed players per team",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStartingPurse(roomCode: String, newPurse: Long): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            require(AuctionConstants.isValidStartingPurse(newPurse)) {
                "Total purse must be a multiple of ₹${AuctionConstants.PURSE_MULTIPLE} between ₹${AuctionConstants.MIN_STARTING_PURSE} and ₹${AuctionConstants.MAX_STARTING_PURSE}"
            }
            val newBase = AuctionConstants.basePriceForPurse(newPurse)
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can change the total purse." }
                check(room.parsedStatus == AuctionStatus.SETUP) { "Total purse is locked once the auction starts." }
                val updatedBidders = room.bidders.mapValues { (_, bidder) ->
                    bidder.copy(
                        amountLeft = newPurse,
                        amountSpent = 0L,
                        playersOwned = 0L,
                    ).toMap()
                }
                val updatedPlayers = room.players.mapValues { (_, player) ->
                    player.copy(basePrice = newBase).toMap()
                }
                tx.update(
                    ref,
                    mapOf(
                        "startingPurse" to newPurse,
                        "basePrice" to newBase,
                        "bidIncrement" to newBase,
                        "bidders" to updatedBidders,
                        "players" to updatedPlayers,
                        "lastEventText" to "Total purse set to ₹$newPurse (base ₹$newBase)",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBasePrice(roomCode: String, newBasePrice: Long): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            require(newBasePrice >= 1L) { "Base price must be at least ₹1." }
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the host can change the base price." }
                check(room.parsedStatus == AuctionStatus.SETUP) { "Base price is locked once the auction starts." }
                val maxBase = AuctionConstants.maxBasePriceFor(room.startingPurse, room.fixedPlayersPerTeam)
                require(newBasePrice in 1L..maxBase) {
                    "Base price must be between ₹1 and ₹$maxBase so each team can afford ${room.fixedPlayersPerTeam} players."
                }
                val oldBase = room.effectiveBasePrice
                val nextIncrement = if (room.bidIncrement <= 0L || room.bidIncrement == oldBase) {
                    newBasePrice
                } else {
                    room.bidIncrement
                }
                val updatedPlayers = room.players.mapValues { (_, player) ->
                    player.copy(basePrice = newBasePrice).toMap()
                }
                tx.update(
                    ref,
                    mapOf(
                        "basePrice" to newBasePrice,
                        "bidIncrement" to nextIncrement,
                        "players" to updatedPlayers,
                        "lastEventText" to "Common base price set to ₹$newBasePrice",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBidIncrement(roomCode: String, newIncrement: Long): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the host can change the bid increment." }
                check(room.parsedStatus != AuctionStatus.COMPLETED) { "This auction has already ended." }
                require(newIncrement in 1L..room.startingPurse) {
                    "Bid increment must be between ₹1 and ₹${room.startingPurse}."
                }
                val updates = mutableMapOf<String, Any>(
                    "bidIncrement" to newIncrement,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                var clearedNote = ""
                if (room.awaitingBidderId.isNotBlank() && room.activePlayerId.isNotBlank() && room.highestBidderId.isNotBlank()) {
                    val awaited = room.bidders[room.awaitingBidderId]
                    val nextRequired = room.currentBid + newIncrement
                    val canStillBid = awaited != null &&
                        awaited.playersOwned < room.minPlayersPerTeam &&
                        nextRequired <= AuctionMath.calculateMaxAllowedBid(
                            amountLeft = awaited.amountLeft,
                            playersOwned = awaited.playersOwned.toInt(),
                            fixedPlayersPerTeam = room.fixedPlayersPerTeam,
                            basePrice = room.effectiveBasePrice,
                        )
                    if (!canStillBid) {
                        updates["awaitingBidderId"] = ""
                        updates["awaitingBidderName"] = ""
                        clearedNote = " — floor open"
                    }
                }
                updates["lastEventText"] = "Bid increment changed to +₹$newIncrement$clearedNote".take(160)
                tx.update(ref, updates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun passCounterBidTurn(roomCode: String, byAuctioneer: Boolean = false): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.parsedStatus == AuctionStatus.LIVE && room.activePlayerId.isNotBlank()) {
                    "No active player on the block."
                }
                check(room.awaitingBidderId.isNotBlank()) {
                    "The floor is already open to all bidders."
                }
                if (byAuctioneer) {
                    check(room.auctioneerId == uid) { "Only the host can open the floor on behalf of a bidder." }
                } else {
                    check(room.awaitingBidderId == uid) { "It is not your turn to pass." }
                }
                val passedName = room.awaitingBidderName.ifBlank { "Bidder" }
                tx.update(
                    ref,
                    mapOf(
                        "awaitingBidderId" to "",
                        "awaitingBidderName" to "",
                        "lastEventText" to "$passedName passed on ${room.activePlayerName} — floor open!".take(160),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun resolveAwaitingBidder(
        room: AuctionRoom,
        prevBidderId: String?,
        nextBidAfterCurrent: Long,
    ): Pair<String, String> {
        if (room.bidders.size <= 2 || prevBidderId.isNullOrBlank()) return "" to ""
        val prev = room.bidders[prevBidderId] ?: return "" to ""
        if (prev.playersOwned >= room.minPlayersPerTeam) return "" to ""
        val maxAllowed = AuctionMath.calculateMaxAllowedBid(
            amountLeft = prev.amountLeft,
            playersOwned = prev.playersOwned.toInt(),
            fixedPlayersPerTeam = room.fixedPlayersPerTeam,
            basePrice = room.effectiveBasePrice,
        )
        return if (nextBidAfterCurrent <= maxAllowed) prev.bidderId to prev.name else "" to ""
    }

    suspend fun addPlayers(roomCode: String, rawEntries: List<Pair<String, String>>): Result<Int> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val cleaned = rawEntries
                .map { (name, role) -> name.trim().take(60) to role.trim().take(40) }
                .filter { it.first.isNotBlank() }
            require(cleaned.isNotEmpty()) { "Enter at least one player name" }

            val ref = db.collection("auctions").document(roomCode)
            val addedCount = db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can add players." }
                val availableSlots = AuctionConstants.MAX_PLAYERS - room.players.size
                check(availableSlots > 0) { "Maximum ${AuctionConstants.MAX_PLAYERS} players reached." }
                val toAdd = cleaned.take(availableSlots)
                var nextOrder = (room.players.values.maxOfOrNull { it.orderIndex } ?: -1L) + 1L
                val updatedPlayers = room.players.mapValues { it.value.toMap() }.toMutableMap()

                toAdd.forEach { (name, role) ->
                    val pid = "p_${UUID.randomUUID().toString().replace("-", "").take(10)}"
                    updatedPlayers[pid] = PlayerEntry(
                        playerId = pid,
                        name = name,
                        roleLabel = role.ifBlank { "Player" },
                        basePrice = room.effectiveBasePrice,
                        status = PlayerStatus.UPCOMING.name,
                        orderIndex = nextOrder++,
                    ).toMap()
                }
                val summary = if (toAdd.size == 1) {
                    "Added player ${toAdd.first().first}"
                } else {
                    "Added ${toAdd.size} players to the pool"
                }
                tx.update(
                    ref,
                    mapOf(
                        "players" to updatedPlayers,
                        "lastEventText" to summary.take(160),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                toAdd.size
            }.await()
            Result.success(addedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removePlayer(roomCode: String, playerId: String): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can remove players." }
                val target = room.players[playerId] ?: return@runTransaction
                check(target.parsedStatus != PlayerStatus.SOLD) { "Sold players cannot be removed." }
                check(room.activePlayerId != playerId) { "Finish or recall the live player first." }
                val updated = room.players.mapValues { it.value.toMap() }.toMutableMap()
                updated.remove(playerId)
                tx.update(
                    ref,
                    mapOf(
                        "players" to updated,
                        "lastEventText" to "Removed ${target.name}",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addManualBidder(roomCode: String, bidderName: String): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val cleanName = bidderName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Enter a bidder name" }

            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can add bidders." }
                check(room.bidders.size < AuctionConstants.MAX_BIDDERS) { "Maximum bidder limit reached." }
                val id = "m_${UUID.randomUUID().toString().replace("-", "").take(10)}"
                val updatedBidders = room.bidders.mapValues { it.value.toMap() }.toMutableMap()
                updatedBidders[id] = BidderEntry(
                    bidderId = id,
                    name = cleanName,
                    ownerUserId = uid,
                    manualEntry = true,
                    amountLeft = room.startingPurse,
                    amountSpent = 0L,
                    playersOwned = 0L,
                    avatarColorIndex = (room.bidders.size % 8).toLong(),
                ).toMap()

                tx.update(
                    ref,
                    mapOf(
                        "bidders" to updatedBidders,
                        "lastEventText" to "$cleanName added with ₹${room.startingPurse} purse",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeManualBidder(roomCode: String, bidderId: String): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can remove bidders." }
                val target = room.bidders[bidderId] ?: return@runTransaction
                check(target.playersOwned == 0L) { "Cannot remove a bidder who already owns players." }
                check(room.highestBidderId != bidderId) { "Cannot remove the current highest bidder." }
                val updated = room.bidders.mapValues { it.value.toMap() }.toMutableMap()
                updated.remove(bidderId)
                tx.update(
                    ref,
                    mapOf(
                        "bidders" to updated,
                        "lastEventText" to "Removed bidder ${target.name}",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Live Auction Controls ---

    suspend fun bringPlayerLive(roomCode: String, playerId: String? = null): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can put a player on the block." }
                check(room.bidders.isNotEmpty()) { "Add or wait for at least 1 bidder before starting." }
                check(room.activePlayerId.isBlank()) { "Sell or mark the current player unsold first." }

                val target = if (!playerId.isNullOrBlank()) {
                    room.players[playerId]
                } else {
                    room.upcomingPlayers.firstOrNull() ?: room.unsoldPlayers.firstOrNull()
                } ?: throw IllegalStateException("No players left in the pool. Add more players or end the auction.")

                check(target.parsedStatus != PlayerStatus.SOLD) { "This player is already sold." }

                val updatedPlayers = room.players.mapValues { it.value.toMap() }.toMutableMap()
                updatedPlayers[target.playerId] = target.copy(status = PlayerStatus.LIVE.name).toMap()

                tx.update(
                    ref,
                    mapOf(
                        "status" to AuctionStatus.LIVE.name,
                        "activePlayerId" to target.playerId,
                        "activePlayerName" to target.name,
                        "activePlayerRole" to target.roleLabel,
                        "currentBid" to 0L,
                        "highestBidderId" to "",
                        "highestBidderName" to "",
                        "highestBidderUserId" to "",
                        "awaitingBidderId" to "",
                        "awaitingBidderName" to "",
                        "bidCount" to 0L,
                        "players" to updatedPlayers,
                        "recentBids" to emptyList<Map<String, Any>>(),
                        "lastEventText" to "${target.name} is LIVE — Base ₹${room.effectiveBasePrice}",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomic live bid transaction.
     * - When called by a friend, bidderId == auth.uid and server rules verify max-bid math!
     * - When called by the auctioneer on behalf of a bidder, exact same client + transaction math runs!
     */
    suspend fun placeBid(
        roomCode: String,
        bidderId: String,
        bidAmount: Long,
        onBehalfOfManual: Boolean = false,
    ): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.parsedStatus == AuctionStatus.LIVE && room.activePlayerId.isNotBlank()) {
                    "No player is currently live for bidding."
                }
                val bidder = room.bidders[bidderId]
                    ?: throw IllegalStateException("Bidder not registered in this auction.")

                if (onBehalfOfManual) {
                    check(room.auctioneerId == uid) { "Only the auctioneer can place paddle bids." }
                } else {
                    check(bidderId == uid) { "You can only bid from your own paddle." }
                }

                if (room.awaitingBidderId.isNotBlank() && room.awaitingBidderId != bidderId) {
                    throw IllegalStateException("Waiting for ${room.awaitingBidderName} to counter-bid or pass first.")
                }

                val step = room.effectiveBidIncrement
                val validationError = AuctionMath.validateBid(
                    bidAmount = bidAmount,
                    bidder = bidder,
                    fixedPlayersPerTeam = room.fixedPlayersPerTeam,
                    currentBid = room.currentBid,
                    highestBidderId = room.highestBidderId,
                    basePrice = room.effectiveBasePrice,
                    bidIncrement = step,
                )
                if (validationError != null) {
                    throw IllegalArgumentException(validationError)
                }

                val (awaitId, awaitName) = resolveAwaitingBidder(
                    room = room,
                    prevBidderId = room.highestBidderId.takeIf { it.isNotBlank() },
                    nextBidAfterCurrent = bidAmount + step,
                )

                val newBidLog = BidLogEntry(
                    bidderId = bidder.bidderId,
                    bidderName = bidder.name,
                    amount = bidAmount,
                    playerId = room.activePlayerId,
                    manualBid = onBehalfOfManual,
                )
                val updatedHistory = (listOf(newBidLog) + room.recentBids)
                    .take(AuctionConstants.MAX_RECENT_BIDS)
                    .map { it.toMap() }

                val eventText = if (awaitId.isNotBlank()) {
                    "${bidder.name} bid ₹$bidAmount — asking $awaitName"
                } else {
                    "${bidder.name} bid ₹$bidAmount for ${room.activePlayerName}"
                }

                tx.update(
                    ref,
                    mapOf(
                        "currentBid" to bidAmount,
                        "highestBidderId" to bidder.bidderId,
                        "highestBidderName" to bidder.name,
                        "highestBidderUserId" to if (bidder.manualEntry) "" else bidder.ownerUserId,
                        "awaitingBidderId" to awaitId,
                        "awaitingBidderName" to awaitName,
                        "bidCount" to (room.bidCount + 1L),
                        "recentBids" to updatedHistory,
                        "lastEventText" to eventText.take(160),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sellActivePlayer(roomCode: String): Result<String> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("auctions").document(roomCode)
            val resultMessage = db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can hammer SOLD." }
                val activeId = room.activePlayerId
                check(activeId.isNotBlank()) { "No active player on the block." }
                val winnerId = room.highestBidderId
                check(winnerId.isNotBlank() && room.currentBid >= room.effectiveBasePrice) {
                    "No valid bids yet. Mark Unsold instead."
                }
                val winner = room.bidders[winnerId]
                    ?: throw IllegalStateException("Winning bidder not found.")
                val player = room.players[activeId]
                    ?: throw IllegalStateException("Active player not found.")

                // Enforce fixed squad cap
                check(winner.playersOwned < room.minPlayersPerTeam) {
                    "${winner.name}'s squad is already full (${winner.playersOwned}/${room.fixedPlayersPerTeam})."
                }

                // Final safety check on purse & fixed-squad reservation
                val maxAllowed = AuctionMath.calculateMaxAllowedBid(
                    amountLeft = winner.amountLeft,
                    playersOwned = winner.playersOwned.toInt(),
                    fixedPlayersPerTeam = room.fixedPlayersPerTeam,
                    basePrice = room.effectiveBasePrice,
                )
                check(room.currentBid <= maxAllowed) {
                    "${winner.name} can only spend up to ₹$maxAllowed to complete their squad."
                }

                val updatedWinner = winner.copy(
                    amountLeft = winner.amountLeft - room.currentBid,
                    amountSpent = winner.amountSpent + room.currentBid,
                    playersOwned = winner.playersOwned + 1L,
                )
                val updatedBidders = room.bidders.mapValues { it.value.toMap() }.toMutableMap()
                updatedBidders[winnerId] = updatedWinner.toMap()

                val updatedPlayers = room.players.mapValues { it.value.toMap() }.toMutableMap()
                updatedPlayers[activeId] = player.copy(
                    status = PlayerStatus.SOLD.name,
                    soldToBidderId = winner.bidderId,
                    soldToName = winner.name,
                    soldPrice = room.currentBid,
                ).toMap()

                val msg = "SOLD! ${player.name} → ${winner.name} for ₹${room.currentBid}"
                tx.update(
                    ref,
                    mapOf(
                        "bidders" to updatedBidders,
                        "players" to updatedPlayers,
                        "activePlayerId" to "",
                        "activePlayerName" to "",
                        "activePlayerRole" to "",
                        "currentBid" to 0L,
                        "highestBidderId" to "",
                        "highestBidderName" to "",
                        "highestBidderUserId" to "",
                        "awaitingBidderId" to "",
                        "awaitingBidderName" to "",
                        "bidCount" to 0L,
                        "recentBids" to emptyList<Map<String, Any>>(),
                        "lastEventText" to msg.take(160),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                msg
            }.await()
            Result.success(resultMessage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markActivePlayerUnsold(roomCode: String): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can mark a player unsold." }
                val activeId = room.activePlayerId
                check(activeId.isNotBlank()) { "No active player on the block." }
                val player = room.players[activeId] ?: throw IllegalStateException("Player not found")

                val updatedPlayers = room.players.mapValues { it.value.toMap() }.toMutableMap()
                updatedPlayers[activeId] = player.copy(status = PlayerStatus.UNSOLD.name).toMap()

                tx.update(
                    ref,
                    mapOf(
                        "players" to updatedPlayers,
                        "activePlayerId" to "",
                        "activePlayerName" to "",
                        "activePlayerRole" to "",
                        "currentBid" to 0L,
                        "highestBidderId" to "",
                        "highestBidderName" to "",
                        "highestBidderUserId" to "",
                        "awaitingBidderId" to "",
                        "awaitingBidderName" to "",
                        "bidCount" to 0L,
                        "recentBids" to emptyList<Map<String, Any>>(),
                        "lastEventText" to "${player.name} went UNSOLD",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun undoLastBid(roomCode: String): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can undo bids." }
                check(room.activePlayerId.isNotBlank() && room.recentBids.isNotEmpty()) {
                    "No bids to undo for this player."
                }
                val remaining = room.recentBids.drop(1)
                val prev = remaining.firstOrNull()
                val prevBidder = prev?.let { room.bidders[it.bidderId] }
                val (awaitId, awaitName) = if (prev != null && remaining.size >= 2) {
                    resolveAwaitingBidder(
                        room = room,
                        prevBidderId = remaining[1].bidderId,
                        nextBidAfterCurrent = prev.amount + room.effectiveBidIncrement,
                    )
                } else {
                    "" to ""
                }

                tx.update(
                    ref,
                    mapOf(
                        "currentBid" to (prev?.amount ?: 0L),
                        "highestBidderId" to (prev?.bidderId ?: ""),
                        "highestBidderName" to (prev?.bidderName ?: ""),
                        "highestBidderUserId" to (
                            if (prevBidder != null && !prevBidder.manualEntry) prevBidder.ownerUserId else ""
                            ),
                        "awaitingBidderId" to awaitId,
                        "awaitingBidderName" to awaitName,
                        "bidCount" to (room.bidCount - 1L).coerceAtLeast(0L),
                        "recentBids" to remaining.map { it.toMap() },
                        "lastEventText" to if (prev != null) {
                            "Bid undone — back to ${prev.bidderName} (₹${prev.amount})"
                        } else {
                            "Bid undone — back to base ₹${room.effectiveBasePrice}"
                        },
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun requeueUnsoldPlayers(roomCode: String): Result<Int> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("auctions").document(roomCode)
            val count = db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can requeue players." }
                var requeued = 0
                val updated = room.players.mapValues { (_, p) ->
                    if (p.parsedStatus == PlayerStatus.UNSOLD) {
                        requeued++
                        p.copy(status = PlayerStatus.UPCOMING.name).toMap()
                    } else {
                        p.toMap()
                    }
                }
                if (requeued > 0) {
                    tx.update(
                        ref,
                        mapOf(
                            "players" to updated,
                            "status" to AuctionStatus.LIVE.name,
                            "lastEventText" to "Re-queued $requeued unsold player${if (requeued == 1) "" else "s"}",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                requeued
            }.await()
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishAuction(roomCode: String): Result<Unit> {
        val path = "auctions/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("auctions").document(roomCode)
            db.runTransaction { tx ->
                val room = tx.get(ref).toObject(AuctionRoom::class.java)
                    ?: throw IllegalStateException("Room not found")
                check(room.auctioneerId == uid) { "Only the auctioneer can end the auction." }
                check(room.activePlayerId.isBlank()) { "Finish the active player before ending the auction." }
                tx.update(
                    ref,
                    mapOf(
                        "status" to AuctionStatus.COMPLETED.name,
                        "lastEventText" to "Auction completed! Check final squads.",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
