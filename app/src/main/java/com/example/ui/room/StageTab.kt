package com.example.ui.room

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AuctionConstants
import com.example.data.AuctionMath
import com.example.data.AuctionRoom
import com.example.data.AuctionStatus
import com.example.data.BidderEntry
import com.example.ui.components.BidderAvatar
import com.example.ui.components.MaxBidBreakdownCard
import com.example.ui.components.PurseBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Coral400
import com.example.ui.theme.Coral500
import com.example.ui.theme.DisplayFont
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Gold400
import com.example.ui.theme.Gold500
import com.example.ui.theme.MonoFont
import com.example.ui.theme.StadiumNavy700
import com.example.ui.theme.StadiumNavy800
import com.example.ui.theme.StadiumNavy850
import com.example.ui.theme.StadiumNavy900
import com.example.ui.theme.StadiumNavy950

@Composable
fun StageTab(
    room: AuctionRoom,
    currentUserId: String,
    isBusy: Boolean,
    onUpdateFixedPlayers: (Int) -> Unit,
    onUpdateStartingPurse: (Long) -> Unit,
    onUpdateBasePrice: (Long) -> Unit,
    onUpdateBidIncrement: (Long) -> Unit,
    onPassCounterBid: () -> Unit,
    onOpenAddPlayers: () -> Unit,
    onOpenAddBidder: () -> Unit,
    onShareCode: () -> Unit,
    onBringNextPlayer: (String?) -> Unit,
    onPlaceMyBid: (Long) -> Unit,
    onPlacePaddleBid: (String, Long) -> Unit,
    onSellPlayer: () -> Unit,
    onMarkUnsold: () -> Unit,
    onUndoBid: () -> Unit,
    onRequeueUnsold: () -> Unit,
    onFinishAuction: () -> Unit,
) {
    val isHost = room.isAuctioneer(currentUserId)
    val myBidder = room.bidders[currentUserId]

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (room.parsedStatus) {
            AuctionStatus.SETUP -> {
                item {
                    SetupStageCard(
                        room = room,
                        isHost = isHost,
                        isBusy = isBusy,
                        onUpdateFixedPlayers = onUpdateFixedPlayers,
                        onUpdateStartingPurse = onUpdateStartingPurse,
                        onUpdateBasePrice = onUpdateBasePrice,
                        onUpdateBidIncrement = onUpdateBidIncrement,
                        onOpenAddPlayers = onOpenAddPlayers,
                        onOpenAddBidder = onOpenAddBidder,
                        onShareCode = onShareCode,
                        onStartAuction = { onBringNextPlayer(null) },
                    )
                }
            }

            AuctionStatus.COMPLETED -> {
                item {
                    CompletedStageBanner(room = room)
                }
                items(room.sortedBidders, key = { it.bidderId }) { bidder ->
                    val squad = room.playersOwnedBy(bidder.bidderId)
                    CompletedTeamRow(
                        bidder = bidder,
                        fixedPlayers = room.fixedPlayersPerTeam,
                        startingPurse = room.startingPurse,
                        squadNames = squad.map { "${it.name} (₹${it.soldPrice})" },
                    )
                }
            }

            AuctionStatus.LIVE -> {
                if (room.activePlayerId.isNotBlank()) {
                    // Live Spotlight Card
                    item {
                        LiveSpotlightCard(room = room)
                    }

                    if (isHost) {
                        // Auctioneer Gavel Controls + Manual/Proxy Paddle Grid
                        item {
                            AuctioneerGavelCard(
                                room = room,
                                isBusy = isBusy,
                                onPlacePaddleBid = onPlacePaddleBid,
                                onUpdateBidIncrement = onUpdateBidIncrement,
                                onPassCounterBid = onPassCounterBid,
                                onSellPlayer = onSellPlayer,
                                onMarkUnsold = onMarkUnsold,
                                onUndoBid = onUndoBid,
                            )
                        }
                    } else if (myBidder != null) {
                        // Bidder Personal Max-Bid Gauge & Bid Controls
                        item {
                            BidderActionPanel(
                                room = room,
                                bidder = myBidder,
                                isBusy = isBusy,
                                onPlaceBid = onPlaceMyBid,
                                onPassCounterBid = onPassCounterBid,
                            )
                        }
                    }

                    // Live bid ticker history for active player
                    if (room.recentBids.isNotEmpty()) {
                        item {
                            RecentBidsCard(room = room)
                        }
                    }
                } else {
                    // Waiting between players
                    item {
                        BetweenPlayersCard(
                            room = room,
                            isHost = isHost,
                            isBusy = isBusy,
                            onBringNextPlayer = { onBringNextPlayer(null) },
                            onOpenAddPlayers = onOpenAddPlayers,
                            onRequeueUnsold = onRequeueUnsold,
                            onFinishAuction = onFinishAuction,
                        )
                    }

                    if (isHost && room.upcomingPlayers.isNotEmpty()) {
                        item {
                            Text(
                                text = "UP NEXT IN QUEUE",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 1.1.sp,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        items(room.upcomingPlayers.take(5), key = { it.playerId }) { player ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = StadiumNavy850,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = !isBusy) { onBringNextPlayer(player.playerId) },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = player.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${player.roleLabel}  •  Base ₹${player.basePrice}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    StatusBadge(label = "PUT LIVE", color = Gold500)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupStageCard(
    room: AuctionRoom,
    isHost: Boolean,
    isBusy: Boolean,
    onUpdateFixedPlayers: (Int) -> Unit,
    onUpdateStartingPurse: (Long) -> Unit,
    onUpdateBasePrice: (Long) -> Unit,
    onUpdateBidIncrement: (Long) -> Unit,
    onOpenAddPlayers: () -> Unit,
    onOpenAddBidder: () -> Unit,
    onShareCode: () -> Unit,
    onStartAuction: () -> Unit,
) {
    val fixedP = room.fixedPlayersPerTeam
    val unitPrice = room.effectiveBasePrice
    val defaultBase = AuctionConstants.basePriceForPurse(room.startingPurse)
    val maxBase = AuctionConstants.maxBasePriceFor(room.startingPurse, fixedP)
    val basePresets = AuctionMath.basePricePresets(room.startingPurse, fixedP)
    val bidStep = room.effectiveBidIncrement
    val incrementPresets = AuctionMath.incrementPresets(unitPrice, room.startingPurse)
    val openingMax = AuctionMath.calculateMaxAllowedBid(
        amountLeft = room.startingPurse,
        playersOwned = 0,
        fixedPlayersPerTeam = fixedP,
        basePrice = unitPrice,
    )
    val readyToStart = room.players.isNotEmpty() && room.bidders.isNotEmpty()
    var showCustomPurseDialog by remember { mutableStateOf(false) }
    var showCustomBaseDialog by remember { mutableStateOf(false) }
    var showCustomIncrementDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Hero setup banner
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = StadiumNavy900,
            border = BorderStroke(1.dp, Gold500.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box {
                AsyncImage(
                    model = R.drawable.img_auction_hero,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                    alpha = 0.25f,
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    StadiumNavy950.copy(alpha = 0.72f),
                                    StadiumNavy900.copy(alpha = 0.95f),
                                )
                            )
                        ),
                )
                Column(modifier = Modifier.padding(20.dp)) {
                    StatusBadge(label = "PRE-AUCTION LOBBY", color = Gold500)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = room.title.uppercase(),
                        fontFamily = DisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        lineHeight = 34.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isHost) {
                            "Set the fixed squad size and total purse, add players & bidders, then launch the first player live."
                        } else {
                            "You're in with a ₹${room.startingPurse} purse! Waiting for ${room.auctioneerName} to start the auction."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Stats strip
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        MiniStatTile("PLAYERS", "${room.players.size}", Gold500, Modifier.weight(1f))
                        MiniStatTile("BIDDERS", "${room.bidders.size}", Emerald400, Modifier.weight(1f))
                        MiniStatTile("FIXED SQUAD", "$fixedP", Color(0xFF38BDF8), Modifier.weight(1f))
                    }
                }
            }
        }

        // Rules & Fixed Players / Purse card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = StadiumNavy850,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "AUCTION RULES (LOCKED ONCE LIVE)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold500,
                    letterSpacing = 1.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Total Purse", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("₹${room.startingPurse} / bidder", fontFamily = MonoFont, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (unitPrice == defaultBase) "Base Price (default Purse ÷ 50)" else "Base Price (custom, locked live)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("₹$unitPrice / player", fontFamily = MonoFont, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Bid Increment (editable live)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("+₹$bidStep / bid", fontFamily = MonoFont, fontWeight = FontWeight.Bold, color = Gold400)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Opening Max Bid", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("₹$openingMax", fontFamily = MonoFont, fontWeight = FontWeight.Bold, color = Emerald400)
                }

                if (isHost) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StadiumNavy900,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "Fixed players / team",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (fixedP > 1) onUpdateFixedPlayers(fixedP - 1) },
                                    enabled = !isBusy && fixedP > 1,
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease fixed players", tint = Gold500)
                                }
                                Text(
                                    text = "$fixedP",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = Gold500,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                                IconButton(
                                    onClick = { if (fixedP < 25) onUpdateFixedPlayers(fixedP + 1) },
                                    enabled = !isBusy && fixedP < 25,
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase fixed players", tint = Gold500)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StadiumNavy900,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = "Total auction purse (multiples of ₹50)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                AuctionConstants.PURSE_PRESETS.forEach { preset ->
                                    FilterChip(
                                        selected = room.startingPurse == preset,
                                        onClick = { if (room.startingPurse != preset) onUpdateStartingPurse(preset) },
                                        enabled = !isBusy,
                                        label = { Text("₹$preset", fontFamily = MonoFont, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Gold500,
                                            selectedLabelColor = Color(0xFF1A1200),
                                        ),
                                    )
                                }
                                FilterChip(
                                    selected = room.startingPurse !in AuctionConstants.PURSE_PRESETS,
                                    onClick = { showCustomPurseDialog = true },
                                    enabled = !isBusy,
                                    label = {
                                        Text(
                                            if (room.startingPurse !in AuctionConstants.PURSE_PRESETS) "₹${room.startingPurse}" else "Custom",
                                            fontFamily = MonoFont,
                                            fontSize = 11.sp,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Gold500,
                                        selectedLabelColor = Color(0xFF1A1200),
                                    ),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StadiumNavy900,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = "Common base price (setup only — locked once live)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                basePresets.forEach { preset ->
                                    FilterChip(
                                        selected = unitPrice == preset,
                                        onClick = { if (unitPrice != preset) onUpdateBasePrice(preset) },
                                        enabled = !isBusy,
                                        label = { Text("₹$preset", fontFamily = MonoFont, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Gold500,
                                            selectedLabelColor = Color(0xFF1A1200),
                                        ),
                                    )
                                }
                                FilterChip(
                                    selected = unitPrice !in basePresets,
                                    onClick = { showCustomBaseDialog = true },
                                    enabled = !isBusy,
                                    label = {
                                        Text(
                                            if (unitPrice !in basePresets) "₹$unitPrice" else "Custom",
                                            fontFamily = MonoFont,
                                            fontSize = 11.sp,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Gold500,
                                        selectedLabelColor = Color(0xFF1A1200),
                                    ),
                                    modifier = Modifier.testTag("custom_base_price_chip"),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StadiumNavy900,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = "Bid increment per raise (adjustable live)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                incrementPresets.forEach { preset ->
                                    FilterChip(
                                        selected = bidStep == preset,
                                        onClick = { if (bidStep != preset) onUpdateBidIncrement(preset) },
                                        enabled = !isBusy,
                                        label = { Text("+₹$preset", fontFamily = MonoFont, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Gold500,
                                            selectedLabelColor = Color(0xFF1A1200),
                                        ),
                                    )
                                }
                                FilterChip(
                                    selected = bidStep !in incrementPresets,
                                    onClick = { showCustomIncrementDialog = true },
                                    enabled = !isBusy,
                                    label = {
                                        Text(
                                            if (bidStep !in incrementPresets) "+₹$bidStep" else "Custom",
                                            fontFamily = MonoFont,
                                            fontSize = 11.sp,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Gold500,
                                        selectedLabelColor = Color(0xFF1A1200),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showCustomBaseDialog) {
            var inputText by remember(unitPrice) { mutableStateOf(unitPrice.toString()) }
            val parsed = inputText.toLongOrNull() ?: 0L
            val valid = AuctionConstants.isValidBasePrice(parsed, room.startingPurse, fixedP)
            val previewOpeningMax = if (valid) {
                AuctionMath.calculateMaxAllowedBid(room.startingPurse, 0, fixedP, parsed)
            } else 0L
            AlertDialog(
                onDismissRequest = { showCustomBaseDialog = false },
                containerColor = StadiumNavy900,
                title = {
                    Text(
                        text = "SET BASE PRICE",
                        fontFamily = DisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Applies to all players and max-bid reserve math. Locked once the auction starts. Default is ₹$defaultBase.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { raw -> inputText = raw.filter { it.isDigit() }.take(7) },
                            label = { Text("Base price (₹)") },
                            isError = inputText.isNotBlank() && !valid,
                            supportingText = {
                                Text(
                                    if (valid) "Opening max bid: ₹$previewOpeningMax (reserves ${fixedP - 1} × ₹$parsed)"
                                    else "Enter ₹1 to ₹$maxBase (so teams can afford $fixedP players)"
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_base_price_input"),
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCustomBaseDialog = false }) { Text("Cancel") }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onUpdateBasePrice(parsed)
                            showCustomBaseDialog = false
                        },
                        enabled = valid && !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Gold500,
                            contentColor = Color(0xFF1A1200),
                        ),
                        modifier = Modifier.testTag("custom_base_price_apply_button"),
                    ) {
                        Text("Apply")
                    }
                },
            )
        }

        if (showCustomIncrementDialog) {
            BidIncrementDialog(
                currentIncrement = bidStep,
                basePrice = unitPrice,
                startingPurse = room.startingPurse,
                isBusy = isBusy,
                onDismiss = { showCustomIncrementDialog = false },
                onApply = { newStep ->
                    onUpdateBidIncrement(newStep)
                    showCustomIncrementDialog = false
                },
            )
        }

        if (showCustomPurseDialog) {
            var inputText by remember { mutableStateOf(room.startingPurse.toString()) }
            val parsed = inputText.toLongOrNull() ?: 0L
            val valid = AuctionConstants.isValidStartingPurse(parsed)
            AlertDialog(
                onDismissRequest = { showCustomPurseDialog = false },
                containerColor = StadiumNavy900,
                title = {
                    Text(
                        text = "SET TOTAL PURSE",
                        fontFamily = DisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { raw -> inputText = raw.filter { it.isDigit() }.take(7) },
                            label = { Text("Total purse (₹)") },
                            isError = inputText.isNotBlank() && !valid,
                            supportingText = {
                                Text(
                                    if (valid) "Base price & step: ₹${AuctionConstants.basePriceForPurse(parsed)}"
                                    else "Multiple of 50 between ₹50 and ₹50,00,000"
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCustomPurseDialog = false }) { Text("Cancel") }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onUpdateStartingPurse(parsed)
                            showCustomPurseDialog = false
                        },
                        enabled = valid && !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Gold500,
                            contentColor = Color(0xFF1A1200),
                        ),
                    ) {
                        Text("Apply")
                    }
                },
            )
        }

        if (isHost) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onOpenAddPlayers,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("setup_add_players_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Players")
                }
                OutlinedButton(
                    onClick = onOpenAddBidder,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("setup_add_bidder_button"),
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bidder")
                }
                OutlinedButton(
                    onClick = onShareCode,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(50.dp),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share room code", modifier = Modifier.size(18.dp))
                }
            }

            Button(
                onClick = onStartAuction,
                enabled = readyToStart && !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Gold500,
                    contentColor = Color(0xFF1A1200),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("start_auction_button"),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (readyToStart) "START AUCTION" else "ADD PLAYERS & BIDDERS FIRST",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun LiveSpotlightCard(room: AuctionRoom) {
    val hasLeader = room.highestBidderId.isNotBlank()
    val leaderBidder = room.bidders[room.highestBidderId]

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = StadiumNavy900,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (hasLeader) Gold500.copy(alpha = 0.75f) else MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Gold500.copy(alpha = if (hasLeader) 0.22f else 0.1f),
                            Color.Transparent,
                        )
                    )
                )
                .padding(20.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusBadge(label = "● ON THE BLOCK", color = Coral400)
                    StatusBadge(label = room.activePlayerRole.ifBlank { "PLAYER" }, color = Color(0xFF38BDF8))
                    StatusBadge(label = "BASE ₹${room.effectiveBasePrice}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = room.activePlayerName.uppercase(),
                    fontFamily = DisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 38.sp,
                    lineHeight = 40.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = if (hasLeader) "CURRENT HIGHEST BID" else "OPENING BID",
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                AnimatedContent(
                    targetState = if (hasLeader) "₹${room.currentBid}" else "₹${room.effectiveBasePrice}",
                    transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.86f)) togetherWith fadeOut() },
                    label = "live_bid_value",
                ) { label ->
                    Text(
                        text = label,
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 56.sp,
                        color = if (hasLeader) Gold400 else MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (hasLeader) {
                    Surface(
                        shape = CircleShape,
                        color = StadiumNavy800,
                        border = BorderStroke(1.dp, Gold500.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
                        ) {
                            BidderAvatar(
                                name = room.highestBidderName,
                                colorIndex = leaderBidder?.avatarColorIndex ?: 0L,
                                size = 28.dp,
                                highlighted = true,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = room.highestBidderName,
                                style = MaterialTheme.typography.titleSmall,
                                color = Gold400,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "  •  ${room.bidCount} bid${if (room.bidCount == 1L) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Waiting for the first ₹${room.effectiveBasePrice} bid...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BidderActionPanel(
    room: AuctionRoom,
    bidder: BidderEntry,
    isBusy: Boolean,
    onPlaceBid: (Long) -> Unit,
    onPassCounterBid: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val hasLeader = room.highestBidderId.isNotBlank()
    val isLeading = room.highestBidderId == bidder.bidderId
    val isAwaited = room.awaitingBidderId == bidder.bidderId
    val isBlockedByTurn = room.hasAwaitingBidder && !isAwaited
    val unit = room.effectiveBasePrice
    val step = room.effectiveBidIncrement
    val fixedPlayers = room.fixedPlayersPerTeam
    val breakdown = AuctionMath.getBreakdown(
        bidder = bidder,
        fixedPlayersPerTeam = fixedPlayers,
        currentBid = room.currentBid,
        hasHighestBidder = hasLeader,
        basePrice = unit,
        bidIncrement = step,
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MaxBidBreakdownCard(
            breakdown = breakdown,
            isLeading = isLeading,
            startingPurse = room.startingPurse,
        )

        if (!isLeading && isAwaited) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Gold500.copy(alpha = 0.14f),
                border = BorderStroke(1.5.dp, Gold500.copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "YOUR TURN TO COUNTER-BID",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400,
                            letterSpacing = 1.sp,
                        )
                        StatusBadge(label = "+₹$step STEP", color = Gold500)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${room.highestBidderName} outbid you. Bid ₹${breakdown.minNextBid} or pass to open the floor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPassCounterBid()
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(0.9f)
                                .height(54.dp)
                                .testTag("pass_counter_bid_button"),
                        ) {
                            Text("PASS", fontWeight = FontWeight.Bold)
                        }
                        if (breakdown.canAffordNextBid) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPlaceBid(breakdown.minNextBid)
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Gold500,
                                    contentColor = Color(0xFF1A1200),
                                ),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(54.dp)
                                    .testTag("bid_next_button"),
                            ) {
                                Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "BID ₹${breakdown.minNextBid}",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                )
                            }
                        }
                    }
                }
            }
        } else if (!isLeading && isBlockedByTurn) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = StadiumNavy850,
                border = BorderStroke(1.dp, Gold500.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = null,
                            tint = Gold400,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "WAITING ON ${room.awaitingBidderName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold400,
                            letterSpacing = 1.sp,
                        )
                    }
                    Text(
                        text = "The host is asking ${room.awaitingBidderName} to counter-bid or pass before the floor opens.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("bid_waiting_button"),
                    ) {
                        Text(
                            text = "WAITING FOR ${room.awaitingBidderName.uppercase()}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        } else if (!isLeading && breakdown.canAffordNextBid) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = StadiumNavy850,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (hasLeader) "NEXT FIXED BID" else "OPENING BID",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 1.sp,
                        )
                        StatusBadge(
                            label = if (hasLeader) "+₹$step STEP" else "BASE ₹$unit",
                            color = Gold500,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPlaceBid(breakdown.minNextBid)
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Gold500,
                            contentColor = Color(0xFF1A1200),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("bid_next_button"),
                    ) {
                        Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "BID ₹${breakdown.minNextBid}",
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (hasLeader) {
                            "Host bid increment: +₹$step per raise."
                        } else {
                            "Opening bid starts at the common base price (₹$unit)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else if (!isLeading && breakdown.isSquadFull) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Emerald500.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Emerald400.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Your squad is full (${breakdown.playersOwned}/${breakdown.fixedPlayersPerTeam} players). No further bidding allowed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Emerald400,
                    modifier = Modifier.padding(14.dp),
                    textAlign = TextAlign.Center,
                )
            }
        } else if (!isLeading) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Coral500.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Coral400.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "You cannot bid higher (max allowed ₹${breakdown.maxAllowedBid} after reserving ₹${breakdown.reservedForSquad} for ${breakdown.stillNeededAfterWin} more player${if (breakdown.stillNeededAfterWin == 1) "" else "s"} × ₹${breakdown.basePrice}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = Coral400,
                    modifier = Modifier.padding(14.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun AuctioneerGavelCard(
    room: AuctionRoom,
    isBusy: Boolean,
    onPlacePaddleBid: (String, Long) -> Unit,
    onUpdateBidIncrement: (Long) -> Unit,
    onPassCounterBid: () -> Unit,
    onSellPlayer: () -> Unit,
    onMarkUnsold: () -> Unit,
    onUndoBid: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val unit = room.effectiveBasePrice
    val step = room.effectiveBidIncrement
    val fixedPlayers = room.fixedPlayersPerTeam
    val hasLeader = room.highestBidderId.isNotBlank()
    var showIncrementDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Hammer action bar
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = onMarkUnsold,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Coral400.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Coral400),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("mark_unsold_button"),
            ) {
                Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("UNSOLD")
            }

            OutlinedButton(
                onClick = onUndoBid,
                enabled = !isBusy && room.recentBids.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("undo_bid_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo last bid", modifier = Modifier.size(18.dp))
            }

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSellPlayer()
                },
                enabled = !isBusy && hasLeader,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Emerald500,
                    contentColor = Color(0xFF022015),
                ),
                modifier = Modifier
                    .weight(1.25f)
                    .height(52.dp)
                    .testTag("hammer_sold_button"),
            ) {
                Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("SOLD!", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (room.hasAwaitingBidder) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Gold500.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Gold500.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HourglassTop,
                        contentDescription = null,
                        tint = Gold400,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Asking ${room.awaitingBidderName} to counter-bid or pass",
                            style = MaterialTheme.typography.titleSmall,
                            color = Gold400,
                        )
                        Text(
                            text = "Tap ${room.awaitingBidderName}'s paddle below or open the floor.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onPassCounterBid,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Gold500.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold400),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("host_pass_open_floor_button"),
                    ) {
                        Text("PASS / OPEN", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Paddle grid for auctioneer-side bids (works for both manually added and joined friends)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = StadiumNavy850,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "TAP PADDLE TO BID",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Gold500.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Gold500.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = !isBusy) { showIncrementDialog = true }
                            .testTag("edit_bid_increment_chip"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "+₹$step STEP",
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Gold400,
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Change bid increment",
                                tint = Gold400,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    room.sortedBidders.forEach { bidder ->
                        val isLeader = room.highestBidderId == bidder.bidderId
                        val isAwaited = room.awaitingBidderId == bidder.bidderId
                        val isBlockedByTurn = room.hasAwaitingBidder && !isAwaited && !isLeader
                        val breakdown = AuctionMath.getBreakdown(
                            bidder = bidder,
                            fixedPlayersPerTeam = fixedPlayers,
                            currentBid = room.currentBid,
                            hasHighestBidder = hasLeader,
                            basePrice = unit,
                            bidIncrement = step,
                        )
                        val proposedBid = if (!hasLeader) unit else room.currentBid + step
                        val canTap = !isLeader && !isBlockedByTurn && !isBusy && !breakdown.isSquadFull && proposedBid <= breakdown.maxAllowedBid

                        val bgColor by animateColorAsState(
                            targetValue = when {
                                isLeader -> Gold500.copy(alpha = 0.16f)
                                isAwaited -> Gold500.copy(alpha = 0.10f)
                                else -> StadiumNavy900
                            },
                            animationSpec = spring(),
                            label = "paddle_bg",
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = bgColor,
                            border = BorderStroke(
                                width = if (isLeader || isAwaited) 1.5.dp else 1.dp,
                                color = when {
                                    isLeader -> Gold500
                                    isAwaited -> Gold400.copy(alpha = 0.85f)
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = canTap) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPlacePaddleBid(bidder.bidderId, proposedBid)
                                },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                BidderAvatar(
                                    name = bidder.name,
                                    colorIndex = bidder.avatarColorIndex,
                                    size = 38.dp,
                                    highlighted = isLeader || isAwaited,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = bidder.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (canTap || isLeader || isAwaited) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (bidder.manualEntry) {
                                            StatusBadge(label = "HOST", color = Color(0xFF38BDF8))
                                        }
                                        if (isAwaited) {
                                            StatusBadge(label = "ASK", color = Gold400)
                                        }
                                    }
                                    Text(
                                        text = if (breakdown.isSquadFull) {
                                            "Left ₹${bidder.amountLeft} • Squad ${bidder.playersOwned}/$fixedPlayers • FULL"
                                        } else {
                                            "Left ₹${bidder.amountLeft} • Squad ${bidder.playersOwned}/$fixedPlayers • Max ₹${breakdown.maxAllowedBid}"
                                        },
                                        fontFamily = MonoFont,
                                        fontSize = 11.sp,
                                        color = when {
                                            breakdown.isSquadFull -> Emerald400
                                            breakdown.canAffordNextBid || isLeader -> MaterialTheme.colorScheme.onSurfaceVariant
                                            else -> Coral400
                                        },
                                    )
                                }

                                when {
                                    isLeader -> StatusBadge(label = "LEAD", color = Gold500)
                                    isBlockedByTurn -> StatusBadge(label = "WAIT", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    breakdown.isSquadFull -> StatusBadge(label = "FULL", color = Emerald400)
                                    canTap -> {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Gold500,
                                        ) {
                                            Text(
                                                text = "₹$proposedBid",
                                                fontFamily = MonoFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = Color(0xFF1A1200),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                    else -> StatusBadge(label = "CAP", color = Coral400)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showIncrementDialog) {
        BidIncrementDialog(
            currentIncrement = step,
            basePrice = unit,
            startingPurse = room.startingPurse,
            isBusy = isBusy,
            onDismiss = { showIncrementDialog = false },
            onApply = { newStep ->
                onUpdateBidIncrement(newStep)
                showIncrementDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BidIncrementDialog(
    currentIncrement: Long,
    basePrice: Long,
    startingPurse: Long,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onApply: (Long) -> Unit,
) {
    var inputText by remember(currentIncrement) { mutableStateOf(currentIncrement.toString()) }
    val presets = remember(basePrice, startingPurse) {
        AuctionMath.incrementPresets(basePrice, startingPurse)
    }
    val parsed = inputText.toLongOrNull() ?: 0L
    val valid = parsed in 1L..startingPurse

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StadiumNavy900,
        title = {
            Text(
                text = "SET BID INCREMENT",
                fontFamily = DisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose how much each raise increases the bid. Default matches the base price (+₹$basePrice).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = parsed == preset,
                            onClick = { inputText = preset.toString() },
                            enabled = !isBusy,
                            label = { Text("+₹$preset", fontFamily = MonoFont, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Gold500,
                                selectedLabelColor = Color(0xFF1A1200),
                            ),
                        )
                    }
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw -> inputText = raw.filter { it.isDigit() }.take(7) },
                    label = { Text("Increment (₹)") },
                    isError = inputText.isNotBlank() && !valid,
                    supportingText = {
                        Text(
                            if (valid) "Each raise adds +₹$parsed to the current bid"
                            else "Enter a value between ₹1 and ₹$startingPurse"
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bid_increment_input"),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = { onApply(parsed) },
                enabled = valid && !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Gold500,
                    contentColor = Color(0xFF1A1200),
                ),
                modifier = Modifier.testTag("bid_increment_apply_button"),
            ) {
                Text("Apply")
            }
        },
    )
}

@Composable
private fun BetweenPlayersCard(
    room: AuctionRoom,
    isHost: Boolean,
    isBusy: Boolean,
    onBringNextPlayer: () -> Unit,
    onOpenAddPlayers: () -> Unit,
    onRequeueUnsold: () -> Unit,
    onFinishAuction: () -> Unit,
) {
    val upcoming = room.upcomingPlayers.size
    val unsold = room.unsoldPlayers.size
    val sold = room.soldPlayers.size

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StadiumNavy900,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(22.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Gavel,
                contentDescription = null,
                tint = Gold500,
                modifier = Modifier.size(38.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (upcoming > 0) "READY FOR NEXT PLAYER" else "ALL UPCOMING PLAYERS DONE",
                fontFamily = DisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MiniStatTile("SOLD", "$sold", Emerald400, Modifier.weight(1f))
                MiniStatTile("UPCOMING", "$upcoming", Gold500, Modifier.weight(1f))
                MiniStatTile("UNSOLD", "$unsold", Coral400, Modifier.weight(1f))
            }

            if (isHost) {
                Spacer(modifier = Modifier.height(18.dp))
                if (upcoming > 0) {
                    Button(
                        onClick = onBringNextPlayer,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Gold500,
                            contentColor = Color(0xFF1A1200),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("bring_next_player_button"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("BRING NEXT PLAYER LIVE", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    if (unsold > 0) {
                        Button(
                            onClick = onRequeueUnsold,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Gold500,
                                contentColor = Color(0xFF1A1200),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("RE-QUEUE $unsold UNSOLD")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = onOpenAddPlayers,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(50.dp),
                        ) {
                            Text("Add Players")
                        }
                        Button(
                            onClick = onFinishAuction,
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Emerald500,
                                contentColor = Color(0xFF022015),
                            ),
                            modifier = Modifier.weight(1f).height(50.dp),
                        ) {
                            Text("Finish Auction")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentBidsCard(room: AuctionRoom) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StadiumNavy850,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "BID HISTORY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            room.recentBids.take(6).forEachIndexed { idx, bid ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        text = if (idx == 0) "★ ${bid.bidderName}" else bid.bidderName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (idx == 0) Gold400 else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "₹${bid.amount}",
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        color = if (idx == 0) Gold400 else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletedStageBanner(room: AuctionRoom) {
    val totalSpent = room.bidders.values.sumOf { it.amountSpent }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StadiumNavy900,
        border = BorderStroke(1.5.dp, Emerald400.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(22.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = Gold500,
                modifier = Modifier.size(44.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "AUCTION COMPLETE",
                fontFamily = DisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MiniStatTile("SOLD", "${room.soldPlayers.size}", Emerald400, Modifier.weight(1f))
                MiniStatTile("SPENT", "₹$totalSpent", Gold500, Modifier.weight(1f))
                MiniStatTile("TEAMS", "${room.bidders.size}", Color(0xFF38BDF8), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CompletedTeamRow(
    bidder: BidderEntry,
    fixedPlayers: Int,
    startingPurse: Long,
    squadNames: List<String>,
) {
    val full = bidder.playersOwned >= fixedPlayers
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StadiumNavy850,
        border = BorderStroke(1.dp, if (full) Emerald400.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BidderAvatar(name = bidder.name, colorIndex = bidder.avatarColorIndex, size = 40.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(bidder.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        if (full) Icon(Icons.Rounded.CheckCircle, contentDescription = "Squad full", tint = Emerald400, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = "${bidder.playersOwned}/$fixedPlayers players • Left ₹${bidder.amountLeft}",
                        fontFamily = MonoFont,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("₹${bidder.amountSpent}", fontFamily = MonoFont, fontWeight = FontWeight.Bold, color = Gold500)
            }
            Spacer(modifier = Modifier.height(8.dp))
            PurseBar(amountLeft = bidder.amountLeft, startingPurse = startingPurse)
            if (squadNames.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = squadNames.joinToString("  •  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MiniStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StadiumNavy800,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
        ) {
            Text(
                text = value,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
            )
        }
    }
}
