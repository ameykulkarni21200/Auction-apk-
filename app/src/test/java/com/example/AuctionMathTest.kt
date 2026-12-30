package com.example

import com.example.data.AuctionMath
import com.example.data.BidderEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AuctionMathTest {

    @Test
    fun openingBidReservesOneRupeePerRemainingMinPlayer() {
        // 50 Rs purse, 0 owned, min 5 -> if won, owns 1, needs 4 more -> reserve 4 -> max 46
        assertEquals(46L, AuctionMath.calculateMaxAllowedBid(amountLeft = 50L, playersOwned = 0, minPlayersPerTeam = 5))
        // 50 Rs purse, 0 owned, min 1 -> if won, owns 1, needs 0 more -> max 50
        assertEquals(50L, AuctionMath.calculateMaxAllowedBid(amountLeft = 50L, playersOwned = 0, minPlayersPerTeam = 1))
    }

    @Test
    fun midAuctionMaxBidFormulaMatchesExactRequirement() {
        // 10 Rs left, 2 owned, min 5 -> if won, owns 3, needs 2 more -> reserve 2 -> max 8
        assertEquals(8L, AuctionMath.calculateMaxAllowedBid(amountLeft = 10L, playersOwned = 2, minPlayersPerTeam = 5))
        // Once min - 1 players owned, winning this hits min -> can spend full purse
        assertEquals(12L, AuctionMath.calculateMaxAllowedBid(amountLeft = 12L, playersOwned = 4, minPlayersPerTeam = 5))
        // Already met min -> can spend full remaining purse
        assertEquals(7L, AuctionMath.calculateMaxAllowedBid(amountLeft = 7L, playersOwned = 6, minPlayersPerTeam = 5))
    }

    @Test
    fun impossibleMinSquadClampsMaxBidToZero() {
        assertEquals(0L, AuctionMath.calculateMaxAllowedBid(amountLeft = 2L, playersOwned = 0, minPlayersPerTeam = 5))
    }

    @Test
    fun validateBidBlocksOverMaxSelfOutbidAndTooLow() {
        val alice = BidderEntry(bidderId = "alice", name = "Alice", amountLeft = 10L, playersOwned = 2L)

        // Exact max (8 Rs) allowed against Bob's 2 Rs bid
        assertNull(AuctionMath.validateBid(8L, alice, minPlayersPerTeam = 5, currentBid = 2L, highestBidderId = "bob"))
        // 9 Rs rejected (must reserve 2 Rs)
        assertNotNull(AuctionMath.validateBid(9L, alice, minPlayersPerTeam = 5, currentBid = 2L, highestBidderId = "bob"))
        // 11 Rs rejected (exceeds amountLeft)
        assertNotNull(AuctionMath.validateBid(11L, alice, minPlayersPerTeam = 5, currentBid = 2L, highestBidderId = "bob"))
        // Cannot outbid self
        assertNotNull(AuctionMath.validateBid(5L, alice, minPlayersPerTeam = 5, currentBid = 4L, highestBidderId = "alice"))
        // Cannot match current bid
        assertNotNull(AuctionMath.validateBid(4L, alice, minPlayersPerTeam = 5, currentBid = 4L, highestBidderId = "bob"))
        // Opening bid starts at 1 Rs
        assertNull(AuctionMath.validateBid(1L, alice, minPlayersPerTeam = 5, currentBid = 0L, highestBidderId = ""))
    }
}
