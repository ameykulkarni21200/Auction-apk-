package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.random.Random

object AuctionConstants {
    const val DEFAULT_STARTING_PURSE = 50L
    const val STARTING_PURSE = 50L
    const val MIN_STARTING_PURSE = 50L
    const val MAX_STARTING_PURSE = 5_000_000L
    const val PURSE_MULTIPLE = 50L
    const val BASE_PRICE = 1L
    const val MIN_PLAYERS_LOWER_BOUND = 1
    const val MIN_PLAYERS_UPPER_BOUND = 25
    const val DEFAULT_FIXED_PLAYERS = 3
    const val MAX_BIDDERS = 40
    const val MAX_PLAYERS = 150
    const val MAX_RECENT_BIDS = 30
    const val ROOM_CODE_LENGTH = 6
    private const val ROOM_CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    val PURSE_PRESETS = listOf(50L, 100L, 250L, 500L, 1000L)

    fun basePriceForPurse(startingPurse: Long): Long =
        (startingPurse / PURSE_MULTIPLE).coerceAtLeast(1L)

    fun isValidStartingPurse(amount: Long): Boolean =
        amount in MIN_STARTING_PURSE..MAX_STARTING_PURSE && amount % PURSE_MULTIPLE == 0L

    fun maxBasePriceFor(startingPurse: Long, fixedPlayersPerTeam: Int): Long =
        (startingPurse / fixedPlayersPerTeam.coerceAtLeast(1)).coerceAtLeast(1L)

    fun isValidBasePrice(basePrice: Long, startingPurse: Long, fixedPlayersPerTeam: Int): Boolean =
        basePrice in 1L..maxBasePriceFor(startingPurse, fixedPlayersPerTeam)

    fun generateRoomCode(): String = buildString {
        repeat(ROOM_CODE_LENGTH) {
            append(ROOM_CODE_CHARS[Random.nextInt(ROOM_CODE_CHARS.length)])
        }
    }

    val DEFAULT_PLAYER_ROLES = listOf(
        "Batsman",
        "Bowler",
        "All-Rounder",
        "Wicket-Keeper",
        "Forward",
        "Midfielder",
        "Defender",
        "Goalkeeper",
    )
}

enum class AuctionStatus {
    SETUP,
    LIVE,
    COMPLETED;

    companion object {
        fun fromRaw(raw: String): AuctionStatus =
            entries.firstOrNull { it.name == raw } ?: SETUP
    }
}

enum class PlayerStatus {
    UPCOMING,
    LIVE,
    SOLD,
    UNSOLD;

    companion object {
        fun fromRaw(raw: String): PlayerStatus =
            entries.firstOrNull { it.name == raw } ?: UPCOMING
    }
}

enum class MemberRole {
    AUCTIONEER,
    BIDDER;

    companion object {
        fun fromRaw(raw: String): MemberRole =
            entries.firstOrNull { it.name == raw } ?: BIDDER
    }
}

/**
 * Exact auction financial rules:
 * - Host sets Fixed Players Per Team (exact max squad size; bidders cannot exceed it)
 * - Host sets Total Starting Purse (default ₹50, multiples of 50)
 * - Unit scale = totalAuctionValue / 50 (also equals Base Price per player)
 * - If squad is already full (playersOwned >= fixedPlayersPerTeam): maxAllowedBid = 0
 * - Otherwise: maxAllowedBid = Amount left - (fixedPlayersPerTeam - (playersOwned + 1)) * (totalAuctionValue / 50)
 */
data class BidLimitBreakdown(
    val amountLeft: Long,
    val playersOwned: Int,
    val fixedPlayersPerTeam: Int,
    val basePrice: Long,
    val stillNeededAfterWin: Int,
    val reservedForSquad: Long,
    val maxAllowedBid: Long,
    val minNextBid: Long,
) {
    val isSquadFull: Boolean get() = playersOwned >= fixedPlayersPerTeam
    val canAffordNextBid: Boolean get() = !isSquadFull && maxAllowedBid >= minNextBid
}

object AuctionMath {
    fun scaleForPurse(startingPurse: Long): Long =
        AuctionConstants.basePriceForPurse(startingPurse)

    fun bidIncrements(basePrice: Long): List<Long> {
        val unit = basePrice.coerceAtLeast(1L)
        return listOf(unit)
    }

    fun incrementPresets(basePrice: Long, startingPurse: Long): List<Long> {
        val unit = basePrice.coerceAtLeast(1L)
        return listOf(1L, 2L, 5L, 10L)
            .map { it * unit }
            .filter { it in 1L..startingPurse }
            .distinct()
    }

    fun basePricePresets(startingPurse: Long, fixedPlayersPerTeam: Int): List<Long> {
        val defaultBase = AuctionConstants.basePriceForPurse(startingPurse)
        val maxAllowed = AuctionConstants.maxBasePriceFor(startingPurse, fixedPlayersPerTeam)
        return listOf(1L, 2L, 3L, 5L, 10L)
            .map { it * defaultBase }
            .filter { it in 1L..maxAllowed }
            .distinct()
            .ifEmpty { listOf(1L) }
    }

    fun calculateMaxAllowedBid(
        amountLeft: Long,
        playersOwned: Int,
        fixedPlayersPerTeam: Int,
        basePrice: Long = AuctionConstants.BASE_PRICE,
    ): Long {
        if (playersOwned >= fixedPlayersPerTeam) return 0L
        val unit = basePrice.coerceAtLeast(1L)
        val ownedAfterWin = playersOwned + 1
        val remainingNeeded = (fixedPlayersPerTeam - ownedAfterWin).coerceAtLeast(0)
        val reservedAmount = remainingNeeded * unit
        return (amountLeft - reservedAmount).coerceAtLeast(0L)
    }

    fun calculateMinNextBid(
        currentBid: Long,
        hasHighestBidder: Boolean,
        basePrice: Long = AuctionConstants.BASE_PRICE,
        bidIncrement: Long = basePrice,
    ): Long {
        val opening = basePrice.coerceAtLeast(1L)
        val step = if (bidIncrement > 0L) bidIncrement else opening
        return if (!hasHighestBidder || currentBid <= 0L) opening else currentBid + step
    }

    fun getBreakdown(
        bidder: BidderEntry,
        fixedPlayersPerTeam: Int,
        currentBid: Long,
        hasHighestBidder: Boolean,
        basePrice: Long = AuctionConstants.BASE_PRICE,
        bidIncrement: Long = basePrice,
    ): BidLimitBreakdown {
        val unit = basePrice.coerceAtLeast(1L)
        val ownedInt = bidder.playersOwned.toInt()
        val isFull = ownedInt >= fixedPlayersPerTeam
        val stillNeededAfterWin = if (isFull) 0 else (fixedPlayersPerTeam - (ownedInt + 1)).coerceAtLeast(0)
        val reserved = stillNeededAfterWin * unit
        val maxAllowed = if (isFull) 0L else (bidder.amountLeft - reserved).coerceAtLeast(0L)
        val minNext = calculateMinNextBid(currentBid, hasHighestBidder, unit, bidIncrement)
        return BidLimitBreakdown(
            amountLeft = bidder.amountLeft,
            playersOwned = ownedInt,
            fixedPlayersPerTeam = fixedPlayersPerTeam,
            basePrice = unit,
            stillNeededAfterWin = stillNeededAfterWin,
            reservedForSquad = reserved,
            maxAllowedBid = maxAllowed,
            minNextBid = minNext,
        )
    }

    fun validateBid(
        bidAmount: Long,
        bidder: BidderEntry,
        fixedPlayersPerTeam: Int,
        currentBid: Long,
        highestBidderId: String,
        basePrice: Long = AuctionConstants.BASE_PRICE,
        bidIncrement: Long = basePrice,
    ): String? {
        val unit = basePrice.coerceAtLeast(1L)
        val step = if (bidIncrement > 0L) bidIncrement else unit
        if (bidder.playersOwned >= fixedPlayersPerTeam) {
            return "${bidder.name}'s squad is already full (${bidder.playersOwned}/$fixedPlayersPerTeam players)"
        }
        if (highestBidderId == bidder.bidderId) {
            return "You are already the highest bidder"
        }
        val minNext = calculateMinNextBid(currentBid, highestBidderId.isNotBlank(), unit, step)
        val maxAllowed = calculateMaxAllowedBid(
            amountLeft = bidder.amountLeft,
            playersOwned = bidder.playersOwned.toInt(),
            fixedPlayersPerTeam = fixedPlayersPerTeam,
            basePrice = unit,
        )
        if (bidAmount > bidder.amountLeft) {
            return "Cannot bid more than amount left (₹${bidder.amountLeft})"
        }
        if (bidAmount > maxAllowed) {
            val needAfter = (fixedPlayersPerTeam - (bidder.playersOwned.toInt() + 1)).coerceAtLeast(0)
            val reserve = needAfter * unit
            return "Max allowed is ₹$maxAllowed (must keep ₹$reserve for $needAfter more player${if (needAfter == 1) "" else "s"} × ₹$unit)"
        }
        if (bidAmount != minNext) {
            return if (highestBidderId.isBlank() || currentBid <= 0L) {
                "Opening bid must be exactly ₹$minNext"
            } else {
                "Bid must be exactly ₹$minNext (+₹$step increment)"
            }
        }
        return null
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuctionMembership(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomCode: String = "",
    val title: String = "",
    val role: String = MemberRole.BIDDER.name,
    val auctioneerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: MemberRole get() = MemberRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class BidderEntry(
    val bidderId: String = "",
    val name: String = "",
    val ownerUserId: String = "",
    val manualEntry: Boolean = false,
    val amountLeft: Long = AuctionConstants.DEFAULT_STARTING_PURSE,
    val amountSpent: Long = 0L,
    val playersOwned: Long = 0L,
    val avatarColorIndex: Long = 0L,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "bidderId" to bidderId,
        "name" to name,
        "ownerUserId" to ownerUserId,
        "manualEntry" to manualEntry,
        "amountLeft" to amountLeft,
        "amountSpent" to amountSpent,
        "playersOwned" to playersOwned,
        "avatarColorIndex" to avatarColorIndex,
    )
}

@Keep
@IgnoreExtraProperties
data class PlayerEntry(
    val playerId: String = "",
    val name: String = "",
    val roleLabel: String = "",
    val basePrice: Long = AuctionConstants.BASE_PRICE,
    val status: String = PlayerStatus.UPCOMING.name,
    val soldToBidderId: String = "",
    val soldToName: String = "",
    val soldPrice: Long = 0L,
    val orderIndex: Long = 0L,
) {
    val parsedStatus: PlayerStatus get() = PlayerStatus.fromRaw(status)

    fun toMap(): Map<String, Any> = mapOf(
        "playerId" to playerId,
        "name" to name,
        "roleLabel" to roleLabel,
        "basePrice" to basePrice,
        "status" to status,
        "soldToBidderId" to soldToBidderId,
        "soldToName" to soldToName,
        "soldPrice" to soldPrice,
        "orderIndex" to orderIndex,
    )
}

@Keep
@IgnoreExtraProperties
data class BidLogEntry(
    val bidderId: String = "",
    val bidderName: String = "",
    val amount: Long = 0L,
    val playerId: String = "",
    val manualBid: Boolean = false,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "bidderId" to bidderId,
        "bidderName" to bidderName,
        "amount" to amount,
        "playerId" to playerId,
        "manualBid" to manualBid,
    )
}

@Keep
@IgnoreExtraProperties
data class AuctionRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val title: String = "",
    val auctioneerId: String = "",
    val auctioneerName: String = "",
    val startingPurse: Long = AuctionConstants.DEFAULT_STARTING_PURSE,
    val basePrice: Long = AuctionConstants.BASE_PRICE,
    val bidIncrement: Long = 0L,
    val minPlayersPerTeam: Long = AuctionConstants.DEFAULT_FIXED_PLAYERS.toLong(),
    val status: String = AuctionStatus.SETUP.name,
    val activePlayerId: String = "",
    val activePlayerName: String = "",
    val activePlayerRole: String = "",
    val currentBid: Long = 0L,
    val highestBidderId: String = "",
    val highestBidderName: String = "",
    val highestBidderUserId: String = "",
    val awaitingBidderId: String = "",
    val awaitingBidderName: String = "",
    val bidCount: Long = 0L,
    val memberUids: List<String> = emptyList(),
    val bidders: Map<String, BidderEntry> = emptyMap(),
    val players: Map<String, PlayerEntry> = emptyMap(),
    val recentBids: List<BidLogEntry> = emptyList(),
    val lastEventText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: AuctionStatus get() = AuctionStatus.fromRaw(status)

    /** Kept backed by `minPlayersPerTeam` field for seamless compatibility with existing rooms. */
    val fixedPlayersPerTeam: Int get() = minPlayersPerTeam.toInt()

    val effectiveBasePrice: Long
        get() = if (basePrice > 0L) basePrice else AuctionConstants.basePriceForPurse(startingPurse)

    val effectiveBidIncrement: Long
        get() = if (bidIncrement > 0L) bidIncrement else effectiveBasePrice

    val hasAwaitingBidder: Boolean
        get() = awaitingBidderId.isNotBlank()

    val sortedPlayers: List<PlayerEntry>
        get() = players.values.sortedBy { it.orderIndex }

    val sortedBidders: List<BidderEntry>
        get() = bidders.values.sortedWith(
            compareByDescending<BidderEntry> { it.playersOwned }
                .thenByDescending { it.amountLeft }
                .thenBy { it.name.lowercase() }
        )

    val upcomingPlayers: List<PlayerEntry>
        get() = sortedPlayers.filter { it.parsedStatus == PlayerStatus.UPCOMING }

    val soldPlayers: List<PlayerEntry>
        get() = sortedPlayers.filter { it.parsedStatus == PlayerStatus.SOLD }

    val unsoldPlayers: List<PlayerEntry>
        get() = sortedPlayers.filter { it.parsedStatus == PlayerStatus.UNSOLD }

    fun playersOwnedBy(bidderId: String): List<PlayerEntry> =
        sortedPlayers.filter { it.parsedStatus == PlayerStatus.SOLD && it.soldToBidderId == bidderId }

    fun isAuctioneer(userId: String): Boolean = auctioneerId == userId
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
