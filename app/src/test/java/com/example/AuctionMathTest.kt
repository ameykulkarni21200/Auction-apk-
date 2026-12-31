package com.example

import com.example.data.AuctionConstants
import com.example.data.AuctionMath
import com.example.data.BidderEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuctionMathTest {

    @Test
    fun openingBidReservesUnitPricePerRemainingFixedPlayer() {
        // Default 50 purse (base=1), 0 owned, fixed 5 -> reserve 4 -> max 46
        assertEquals(46L, AuctionMath.calculateMaxAllowedBid(amountLeft = 50L, playersOwned = 0, fixedPlayersPerTeam = 5, basePrice = 1L))
        // Default 50 purse (base=1), 0 owned, fixed 1 -> reserve 0 -> max 50
        assertEquals(50L, AuctionMath.calculateMaxAllowedBid(amountLeft = 50L, playersOwned = 0, fixedPlayersPerTeam = 1, basePrice = 1L))
        // Scaled 500 purse (scale=10, base=10), 0 owned, fixed 5 -> reserve 40 -> max 460
        assertEquals(460L, AuctionMath.calculateMaxAllowedBid(amountLeft = 500L, playersOwned = 0, fixedPlayersPerTeam = 5, basePrice = 10L))
    }

    @Test
    fun midAuctionMaxBidFormulaAndFullSquadCap() {
        // 10 Rs left, 2 owned, fixed 5, base 1 -> reserve 2*1 -> max 8
        assertEquals(8L, AuctionMath.calculateMaxAllowedBid(amountLeft = 10L, playersOwned = 2, fixedPlayersPerTeam = 5, basePrice = 1L))
        // Scaled purse 100 (scale=2): 20 left, 2 owned, fixed 5 -> reserve 2*2=4 -> max 16
        assertEquals(16L, AuctionMath.calculateMaxAllowedBid(amountLeft = 20L, playersOwned = 2, fixedPlayersPerTeam = 5, basePrice = 2L))
        // Once fixed - 1 owned, winning this fills squad -> can spend full purse
        assertEquals(12L, AuctionMath.calculateMaxAllowedBid(amountLeft = 12L, playersOwned = 4, fixedPlayersPerTeam = 5, basePrice = 1L))
        // Once squad is FULL (owned >= fixed), max allowed is strictly 0!
        assertEquals(0L, AuctionMath.calculateMaxAllowedBid(amountLeft = 12L, playersOwned = 5, fixedPlayersPerTeam = 5, basePrice = 1L))
        assertEquals(0L, AuctionMath.calculateMaxAllowedBid(amountLeft = 100L, playersOwned = 6, fixedPlayersPerTeam = 5, basePrice = 10L))
    }

    @Test
    fun impossibleFixedSquadClampsMaxBidToZero() {
        assertEquals(0L, AuctionMath.calculateMaxAllowedBid(amountLeft = 2L, playersOwned = 0, fixedPlayersPerTeam = 5, basePrice = 1L))
        assertEquals(0L, AuctionMath.calculateMaxAllowedBid(amountLeft = 25L, playersOwned = 0, fixedPlayersPerTeam = 5, basePrice = 10L))
    }

    @Test
    fun purseValidationAndScalingHelpers() {
        assertTrue(AuctionConstants.isValidStartingPurse(50L))
        assertTrue(AuctionConstants.isValidStartingPurse(500L))
        assertTrue(AuctionConstants.isValidStartingPurse(5_000_000L))
        assertFalse(AuctionConstants.isValidStartingPurse(0L))
        assertFalse(AuctionConstants.isValidStartingPurse(75L))
        assertFalse(AuctionConstants.isValidStartingPurse(5_000_050L))
        assertEquals(1L, AuctionConstants.basePriceForPurse(50L))
        assertEquals(2L, AuctionConstants.basePriceForPurse(100L))
        assertEquals(10L, AuctionConstants.basePriceForPurse(500L))
        assertEquals(100_000L, AuctionConstants.basePriceForPurse(5_000_000L))
        assertEquals(listOf(10L, 20L, 50L), AuctionMath.bidIncrements(10L))
    }

    @Test
    fun validateBidBlocksFullSquadOverMaxSelfOutbidAndTooLow() {
        val alice = BidderEntry(bidderId = "alice", name = "Alice", amountLeft = 10L, playersOwned = 2L)
        assertNull(AuctionMath.validateBid(8L, alice, fixedPlayersPerTeam = 5, currentBid = 2L, highestBidderId = "bob", basePrice = 1L))
        assertNotNull(AuctionMath.validateBid(9L, alice, fixedPlayersPerTeam = 5, currentBid = 2L, highestBidderId = "bob", basePrice = 1L))
        assertNotNull(AuctionMath.validateBid(11L, alice, fixedPlayersPerTeam = 5, currentBid = 2L, highestBidderId = "bob", basePrice = 1L))
        assertNotNull(AuctionMath.validateBid(5L, alice, fixedPlayersPerTeam = 5, currentBid = 4L, highestBidderId = "alice", basePrice = 1L))
        assertNotNull(AuctionMath.validateBid(4L, alice, fixedPlayersPerTeam = 5, currentBid = 4L, highestBidderId = "bob", basePrice = 1L))
        assertNull(AuctionMath.validateBid(1L, alice, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 1L))

        // Full squad cannot bid at all even with money left
        val fullTeam = BidderEntry(bidderId = "carol", name = "Carol", amountLeft = 12L, playersOwned = 5L)
        assertNotNull(AuctionMath.validateBid(1L, fullTeam, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 1L))
        val breakdown = AuctionMath.getBreakdown(fullTeam, fixedPlayersPerTeam = 5, currentBid = 0L, hasHighestBidder = false, basePrice = 1L)
        assertTrue(breakdown.isSquadFull)
        assertFalse(breakdown.canAffordNextBid)
        assertEquals(0L, breakdown.maxAllowedBid)
    }

    @Test
    fun validateBidEnforcesScaledOpeningAndStepForCustomPurse() {
        // 500 Rs purse -> base/scale = 10 Rs
        val raj = BidderEntry(bidderId = "raj", name = "Raj", amountLeft = 120L, playersOwned = 2L)
        // Fixed 5, owned 2 -> reserve (5 - 3) * 10 = 20 -> max allowed 100
        assertEquals(100L, AuctionMath.calculateMaxAllowedBid(120L, 2, 5, 10L))
        // Opening bid below basePrice (10) rejected
        assertNotNull(AuctionMath.validateBid(5L, raj, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 10L))
        assertNull(AuctionMath.validateBid(10L, raj, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 10L))
        // Min step above currentBid (20) is +10 -> 30
        assertNotNull(AuctionMath.validateBid(25L, raj, fixedPlayersPerTeam = 5, currentBid = 20L, highestBidderId = "bob", basePrice = 10L))
        assertNull(AuctionMath.validateBid(30L, raj, fixedPlayersPerTeam = 5, currentBid = 20L, highestBidderId = "bob", basePrice = 10L))
        // Max allowed (100) allowed; 101 rejected
        assertNull(AuctionMath.validateBid(100L, raj, fixedPlayersPerTeam = 5, currentBid = 20L, highestBidderId = "bob", basePrice = 10L))
        assertNotNull(AuctionMath.validateBid(101L, raj, fixedPlayersPerTeam = 5, currentBid = 20L, highestBidderId = "bob", basePrice = 10L))
    }
}
