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
        assertEquals(listOf(10L), AuctionMath.bidIncrements(10L))
    }

    @Test
    fun validateBidBlocksFullSquadOverMaxSelfOutbidAndWrongIncrement() {
        val alice = BidderEntry(bidderId = "alice", name = "Alice", amountLeft = 10L, playersOwned = 2L)
        // Strict +1 increment: against Bob's 2 Rs bid, only 3 Rs is allowed
        assertNull(AuctionMath.validateBid(3L, alice, fixedPlayersPerTeam = 5, currentBid = 2L, highestBidderId = "bob", basePrice = 1L))
        // Jumping more than +1 Rs rejected (even though maxAllowed is 8 Rs)
        assertNotNull(AuctionMath.validateBid(4L, alice, fixedPlayersPerTeam = 5, currentBid = 2L, highestBidderId = "bob", basePrice = 1L))
        assertNotNull(AuctionMath.validateBid(8L, alice, fixedPlayersPerTeam = 5, currentBid = 2L, highestBidderId = "bob", basePrice = 1L))
        // At currentBid = 7 Rs, raising by +1 to exact max (8 Rs) succeeds
        assertNull(AuctionMath.validateBid(8L, alice, fixedPlayersPerTeam = 5, currentBid = 7L, highestBidderId = "bob", basePrice = 1L))
        // At currentBid = 8 Rs, raising to 9 Rs rejected (must reserve 2 Rs)
        assertNotNull(AuctionMath.validateBid(9L, alice, fixedPlayersPerTeam = 5, currentBid = 8L, highestBidderId = "bob", basePrice = 1L))
        assertNotNull(AuctionMath.validateBid(11L, alice, fixedPlayersPerTeam = 5, currentBid = 8L, highestBidderId = "bob", basePrice = 1L))
        // Cannot outbid self or match current bid
        assertNotNull(AuctionMath.validateBid(5L, alice, fixedPlayersPerTeam = 5, currentBid = 4L, highestBidderId = "alice", basePrice = 1L))
        assertNotNull(AuctionMath.validateBid(4L, alice, fixedPlayersPerTeam = 5, currentBid = 4L, highestBidderId = "bob", basePrice = 1L))
        // Opening bid must be exactly 1 Rs
        assertNull(AuctionMath.validateBid(1L, alice, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 1L))
        assertNotNull(AuctionMath.validateBid(2L, alice, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 1L))

        // Full squad cannot bid at all even with money left
        val fullTeam = BidderEntry(bidderId = "carol", name = "Carol", amountLeft = 12L, playersOwned = 5L)
        assertNotNull(AuctionMath.validateBid(1L, fullTeam, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 1L))
        val breakdown = AuctionMath.getBreakdown(fullTeam, fixedPlayersPerTeam = 5, currentBid = 0L, hasHighestBidder = false, basePrice = 1L)
        assertTrue(breakdown.isSquadFull)
        assertFalse(breakdown.canAffordNextBid)
        assertEquals(0L, breakdown.maxAllowedBid)
    }

    @Test
    fun validateBidEnforcesScaledOpeningAndExactSingleStepForCustomPurse() {
        // 500 Rs purse -> base/scale = 10 Rs
        val raj = BidderEntry(bidderId = "raj", name = "Raj", amountLeft = 120L, playersOwned = 2L)
        // Fixed 5, owned 2 -> reserve (5 - 3) * 10 = 20 -> max allowed 100
        assertEquals(100L, AuctionMath.calculateMaxAllowedBid(120L, 2, 5, 10L))
        // Opening bid must be exactly basePrice (10)
        assertNotNull(AuctionMath.validateBid(5L, raj, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 10L))
        assertNull(AuctionMath.validateBid(10L, raj, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 10L))
        assertNotNull(AuctionMath.validateBid(20L, raj, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 10L))
        // Exact single step above currentBid (20) is +10 -> 30 (25 and 40 both rejected)
        assertNotNull(AuctionMath.validateBid(25L, raj, fixedPlayersPerTeam = 5, currentBid = 20L, highestBidderId = "bob", basePrice = 10L))
        assertNull(AuctionMath.validateBid(30L, raj, fixedPlayersPerTeam = 5, currentBid = 20L, highestBidderId = "bob", basePrice = 10L))
        assertNotNull(AuctionMath.validateBid(40L, raj, fixedPlayersPerTeam = 5, currentBid = 20L, highestBidderId = "bob", basePrice = 10L))
        // Raising from 90 to exact max allowed (100) succeeds; raising from 100 to 110 rejected
        assertNull(AuctionMath.validateBid(100L, raj, fixedPlayersPerTeam = 5, currentBid = 90L, highestBidderId = "bob", basePrice = 10L))
        assertNotNull(AuctionMath.validateBid(110L, raj, fixedPlayersPerTeam = 5, currentBid = 100L, highestBidderId = "bob", basePrice = 10L))
    }

    @Test
    fun validateBidSupportsCustomIncrementWhileKeepingBaseReserve() {
        // 50 Rs purse (base=1), host sets bidIncrement = 5
        val alice = BidderEntry(bidderId = "alice", name = "Alice", amountLeft = 20L, playersOwned = 2L)
        // Reserve still uses base price (1): fixed 5, owned 2 -> reserve (5 - 3) * 1 = 2 -> max = 18
        assertEquals(18L, AuctionMath.calculateMaxAllowedBid(20L, 2, 5, 1L))
        // Presets for base=1, purse=50 -> [1, 2, 5, 10]
        assertEquals(listOf(1L, 2L, 5L, 10L), AuctionMath.incrementPresets(1L, 50L))
        // Opening bid still equals basePrice (1), NOT bidIncrement (5)
        assertNull(AuctionMath.validateBid(1L, alice, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 1L, bidIncrement = 5L))
        assertNotNull(AuctionMath.validateBid(5L, alice, fixedPlayersPerTeam = 5, currentBid = 0L, highestBidderId = "", basePrice = 1L, bidIncrement = 5L))
        // Subsequent bids must use exact +5 increment: 1 -> 6 allowed, 1 -> 2 rejected
        assertNull(AuctionMath.validateBid(6L, alice, fixedPlayersPerTeam = 5, currentBid = 1L, highestBidderId = "bob", basePrice = 1L, bidIncrement = 5L))
        assertNotNull(AuctionMath.validateBid(2L, alice, fixedPlayersPerTeam = 5, currentBid = 1L, highestBidderId = "bob", basePrice = 1L, bidIncrement = 5L))
        assertEquals(11L, AuctionMath.calculateMinNextBid(6L, hasHighestBidder = true, basePrice = 1L, bidIncrement = 5L))
        // Breakdown reflects custom step while keeping base reserve
        val breakdown = AuctionMath.getBreakdown(alice, fixedPlayersPerTeam = 5, currentBid = 6L, hasHighestBidder = true, basePrice = 1L, bidIncrement = 5L)
        assertEquals(11L, breakdown.minNextBid)
        assertEquals(18L, breakdown.maxAllowedBid)
        assertEquals(2L, breakdown.reservedForSquad)
    }

    @Test
    fun customBasePriceOverridesReserveAndOpeningBid() {
        // Purse 50, fixed 5 -> max valid basePrice = 50 / 5 = 10
        assertEquals(10L, AuctionConstants.maxBasePriceFor(50L, 5))
        assertTrue(AuctionConstants.isValidBasePrice(5L, 50L, 5))
        assertTrue(AuctionConstants.isValidBasePrice(10L, 50L, 5))
        assertFalse(AuctionConstants.isValidBasePrice(0L, 50L, 5))
        assertFalse(AuctionConstants.isValidBasePrice(11L, 50L, 5))
        assertEquals(listOf(1L, 2L, 3L, 5L, 10L), AuctionMath.basePricePresets(50L, 5))

        // With custom basePrice = 5 (on purse 50, fixed 4, owned 1, amountLeft 30):
        // reserve = (4 - 2) * 5 = 10 -> maxAllowed = 30 - 10 = 20
        val player = BidderEntry(bidderId = "p1", name = "Asha", amountLeft = 30L, playersOwned = 1L)
        assertEquals(20L, AuctionMath.calculateMaxAllowedBid(30L, 1, 4, basePrice = 5L))
        // Opening bid must equal custom basePrice (5), not default 1
        assertNotNull(AuctionMath.validateBid(1L, player, fixedPlayersPerTeam = 4, currentBid = 0L, highestBidderId = "", basePrice = 5L))
        assertNull(AuctionMath.validateBid(5L, player, fixedPlayersPerTeam = 4, currentBid = 0L, highestBidderId = "", basePrice = 5L))
        // Custom basePrice = 5 with custom bidIncrement = 2: 5 -> 7 allowed, 5 -> 10 rejected, 20 max allowed
        assertNull(AuctionMath.validateBid(7L, player, fixedPlayersPerTeam = 4, currentBid = 5L, highestBidderId = "bob", basePrice = 5L, bidIncrement = 2L))
        assertNotNull(AuctionMath.validateBid(10L, player, fixedPlayersPerTeam = 4, currentBid = 5L, highestBidderId = "bob", basePrice = 5L, bidIncrement = 2L))
        assertNotNull(AuctionMath.validateBid(21L, player, fixedPlayersPerTeam = 4, currentBid = 19L, highestBidderId = "bob", basePrice = 5L, bidIncrement = 2L))
    }
}
