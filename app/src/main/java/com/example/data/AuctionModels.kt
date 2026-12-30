package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.random.Random

object AuctionConstants {
    const val STARTING_PURSE = 50L
    const val BASE_PRICE = 1L
    const val MIN_PLAYERS_LOWER_BOUND = 1
    const val MIN_PLAYERS_UPPER_BOUND = 25
    const val DEFAULT_MIN_PLAYERS = 3
    const val MAX_BIDDERS = 40
    const val MAX_PLAYERS = 150
    const val MAX_RECENT_BIDS = 30
    const val ROOM_CODE_LENGTH = 6
    private const val ROOM_CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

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
 * - Starting purse: 50 Rs
 * - Base price per player: 1 Rs
 * - Max bid for a player = Amount left - max(0, minPlayersPerTeam - (playersOwned + 1)) * BASE_PRICE
 */
data class BidLimitBreakdown(
    val amountLeft: Long,
    val playersOwned: Int,
    val minPlayersPerTeam: Int,
    val stillNeededAfterWin: Int,
    val reservedForMinSquad: Long,
    val maxAllowedBid: Long,
    val minNextBid: Long,
) {
    val canAffordNextBid: Boolean get() = maxAllowedBid >= minNextBid
    val minSquadMet: Boolean get() = playersOwned >= minPlayersPerTeam
}

object AuctionMath {
    fun calculateMaxAllowedBid(
        amountLeft: Long,
        playersOwned: Int,
        minPlayersPerTeam: Int,
        basePrice: Long = AuctionConstants.BASE_PRICE,
    ): Long {
        val ownedAfterWin = playersOwned + 1
        val remainingNeeded = (minPlayersPerTeam - ownedAfterWin).coerceAtLeast(0)
        val reservedAmount = remainingNeeded * basePrice
        return (amountLeft - reservedAmount).coerceAtLeast(0L)
    }

    fun calculateMinNextBid(
        currentBid: Long,
        hasHighestBidder: Boolean,
        basePrice: Long = AuctionConstants.BASE_PRICE,
    ): Long = if (!hasHighestBidder || currentBid <= 0L) basePrice else currentBid + 1L

    fun getBreakdown(
        bidder: BidderEntry,
        minPlayersPerTeam: Int,
        currentBid: Long,
        hasHighestBidder: Boolean,
        basePrice: Long = AuctionConstants.BASE_PRICE,
    ): BidLimitBreakdown {
        val ownedInt = bidder.playersOwned.toInt()
        val stillNeededAfterWin = (minPlayersPerTeam - (ownedInt + 1)).coerceAtLeast(0)
        val reserved = stillNeededAfterWin * basePrice
        val maxAllowed = (bidder.amountLeft - reserved).coerceAtLeast(0L)
        val minNext = calculateMinNextBid(currentBid, hasHighestBidder, basePrice)
        return BidLimitBreakdown(
            amountLeft = bidder.amountLeft,
            playersOwned = ownedInt,
            minPlayersPerTeam = minPlayersPerTeam,
            stillNeededAfterWin = stillNeededAfterWin,
            reservedForMinSquad = reserved,
            maxAllowedBid = maxAllowed,
            minNextBid = minNext,
        )
    }

    fun validateBid(
        bidAmount: Long,
        bidder: BidderEntry,
        minPlayersPerTeam: Int,
        currentBid: Long,
        highestBidderId: String,
        basePrice: Long = AuctionConstants.BASE_PRICE,
    ): String? {
        if (highestBidderId == bidder.bidderId) {
            return "You are already the highest bidder"
        }
        val minNext = calculateMinNextBid(currentBid, highestBidderId.isNotBlank(), basePrice)
        val maxAllowed = calculateMaxAllowedBid(
            amountLeft = bidder.amountLeft,
            playersOwned = bidder.playersOwned.toInt(),
            minPlayersPerTeam = minPlayersPerTeam,
            basePrice = basePrice,
        )
        if (bidAmount > bidder.amountLeft) {
            return "Cannot bid more than amount left (₹${bidder.amountLeft})"
        }
        if (bidAmount > maxAllowed) {
            val needAfter = (minPlayersPerTeam - (bidder.playersOwned.toInt() + 1)).coerceAtLeast(0)
            return "Max allowed is ₹$maxAllowed (must keep ₹$needAfter for $needAfter min player${if (needAfter == 1) "" else "s"})"
        }
        if (bidAmount < minNext) {
            return "Bid must be at least ₹$minNext"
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
    val amountLeft: Long = AuctionConstants.STARTING_PURSE,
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
    val startingPurse: Long = AuctionConstants.STARTING_PURSE,
    val basePrice: Long = AuctionConstants.BASE_PRICE,
    val minPlayersPerTeam: Long = AuctionConstants.DEFAULT_MIN_PLAYERS.toLong(),
    val status: String = AuctionStatus.SETUP.name,
    val activePlayerId: String = "",
    val activePlayerName: String = "",
    val activePlayerRole: String = "",
    val currentBid: Long = 0L,
    val highestBidderId: String = "",
    val highestBidderName: String = "",
    val highestBidderUserId: String = "",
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
