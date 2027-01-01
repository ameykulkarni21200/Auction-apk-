package com.example.ui.room

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuctionConstants
import com.example.data.AuctionMath
import com.example.data.AuctionRoom
import com.example.data.BidderEntry
import com.example.data.PlayerEntry
import com.example.data.PlayerStatus
import com.example.ui.components.BidderAvatar
import com.example.ui.components.PurseBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Coral400
import com.example.ui.theme.DisplayFont
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Gold500
import com.example.ui.theme.MonoFont
import com.example.ui.theme.StadiumNavy800
import com.example.ui.theme.StadiumNavy850
import com.example.ui.theme.StadiumNavy900

private enum class PlayerFilter(val label: String) {
    ALL("All"),
    UPCOMING("Upcoming"),
    SOLD("Sold"),
    UNSOLD("Unsold"),
}

@Composable
fun PlayersTab(
    room: AuctionRoom,
    isHost: Boolean,
    isBusy: Boolean,
    onBringLive: (String) -> Unit,
    onDeletePlayer: (String) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf(PlayerFilter.ALL) }
    val filtered = remember(room.sortedPlayers, filter) {
        when (filter) {
            PlayerFilter.ALL -> room.sortedPlayers
            PlayerFilter.UPCOMING -> room.sortedPlayers.filter { it.parsedStatus == PlayerStatus.UPCOMING || it.parsedStatus == PlayerStatus.LIVE }
            PlayerFilter.SOLD -> room.sortedPlayers.filter { it.parsedStatus == PlayerStatus.SOLD }
            PlayerFilter.UNSOLD -> room.sortedPlayers.filter { it.parsedStatus == PlayerStatus.UNSOLD }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PlayerFilter.entries.forEach { option ->
                    val count = when (option) {
                        PlayerFilter.ALL -> room.players.size
                        PlayerFilter.UPCOMING -> room.upcomingPlayers.size + if (room.activePlayerId.isNotBlank()) 1 else 0
                        PlayerFilter.SOLD -> room.soldPlayers.size
                        PlayerFilter.UNSOLD -> room.unsoldPlayers.size
                    }
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text("${option.label} ($count)", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Gold500,
                            selectedLabelColor = Color(0xFF1A1200),
                        ),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StadiumNavy850,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isHost) "No players here yet. Tap + Add Players below to build your pool." else "No players in this list yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        } else {
            items(filtered, key = { it.playerId }) { player ->
                PlayerRowCard(
                    player = player,
                    isHost = isHost,
                    canPutLive = isHost && room.activePlayerId.isBlank() &&
                        (player.parsedStatus == PlayerStatus.UPCOMING || player.parsedStatus == PlayerStatus.UNSOLD),
                    isBusy = isBusy,
                    onPutLive = { onBringLive(player.playerId) },
                    onDelete = { onDeletePlayer(player.playerId) },
                )
            }
        }
    }
}

@Composable
private fun PlayerRowCard(
    player: PlayerEntry,
    isHost: Boolean,
    canPutLive: Boolean,
    isBusy: Boolean,
    onPutLive: () -> Unit,
    onDelete: () -> Unit,
) {
    val badgeColor = when (player.parsedStatus) {
        PlayerStatus.LIVE -> Coral400
        PlayerStatus.SOLD -> Emerald400
        PlayerStatus.UNSOLD -> MaterialTheme.colorScheme.onSurfaceVariant
        PlayerStatus.UPCOMING -> Gold500
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StadiumNavy850,
        border = BorderStroke(
            1.dp,
            if (player.parsedStatus == PlayerStatus.LIVE) Coral400.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = player.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    StatusBadge(label = player.parsedStatus.name, color = badgeColor)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (player.parsedStatus == PlayerStatus.SOLD) {
                        "${player.roleLabel}  •  Sold to ${player.soldToName} for ₹${player.soldPrice}"
                    } else {
                        "${player.roleLabel}  •  Base ₹${player.basePrice}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (player.parsedStatus == PlayerStatus.SOLD) Emerald400 else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (canPutLive) {
                IconButton(onClick = onPutLive, enabled = !isBusy) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Put player live", tint = Gold500)
                }
            }
            if (isHost && player.parsedStatus != PlayerStatus.SOLD && player.parsedStatus != PlayerStatus.LIVE) {
                IconButton(onClick = onDelete, enabled = !isBusy) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove player",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun TeamsTab(
    room: AuctionRoom,
    currentUserId: String,
    isHost: Boolean,
    isBusy: Boolean,
    onRemoveBidder: (String) -> Unit,
) {
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    val fixedPlayers = room.fixedPlayersPerTeam
    val unitPrice = room.effectiveBasePrice

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StadiumNavy800,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(10.dp),
                ) {
                    Text(
                        text = "Max bid formula: Amount Left − ($fixedPlayers − (Owned + 1)) × ₹$unitPrice",
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = Gold500,
                        textAlign = TextAlign.Center,
                    )
                    val defaultBase = AuctionConstants.basePriceForPurse(room.startingPurse)
                    if (room.startingPurse != AuctionConstants.DEFAULT_STARTING_PURSE || unitPrice != defaultBase) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (unitPrice == defaultBase) {
                                "Scale: ₹${room.startingPurse} ÷ 50 = ₹$unitPrice • Fixed squad: $fixedPlayers players"
                            } else {
                                "Base price: ₹$unitPrice (default ₹$defaultBase) • Fixed squad: $fixedPlayers players"
                            },
                            fontFamily = MonoFont,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        if (room.sortedBidders.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StadiumNavy850,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No bidders yet. Share code ${room.roomCode} with friends or tap + Add Bidder to add one manually.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
        } else {
            items(room.sortedBidders, key = { it.bidderId }) { bidder ->
                val isExpanded = expandedId == bidder.bidderId
                val squad = room.playersOwnedBy(bidder.bidderId)
                val maxAllowed = AuctionMath.calculateMaxAllowedBid(
                    amountLeft = bidder.amountLeft,
                    playersOwned = bidder.playersOwned.toInt(),
                    fixedPlayersPerTeam = fixedPlayers,
                    basePrice = unitPrice,
                )
                TeamLeaderboardCard(
                    bidder = bidder,
                    fixedPlayers = fixedPlayers,
                    startingPurse = room.startingPurse,
                    maxAllowed = maxAllowed,
                    squad = squad,
                    isMe = bidder.bidderId == currentUserId,
                    isExpanded = isExpanded,
                    canRemove = isHost && bidder.playersOwned == 0L && room.highestBidderId != bidder.bidderId && !isBusy,
                    onToggle = { expandedId = if (isExpanded) null else bidder.bidderId },
                    onRemove = { onRemoveBidder(bidder.bidderId) },
                )
            }
        }
    }
}

@Composable
private fun TeamLeaderboardCard(
    bidder: BidderEntry,
    fixedPlayers: Int,
    startingPurse: Long,
    maxAllowed: Long,
    squad: List<PlayerEntry>,
    isMe: Boolean,
    isExpanded: Boolean,
    canRemove: Boolean,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    val isFull = bidder.playersOwned >= fixedPlayers
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StadiumNavy850,
        border = BorderStroke(
            width = if (isMe) 1.5.dp else 1.dp,
            color = if (isMe) Emerald400.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggle),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BidderAvatar(
                    name = bidder.name,
                    colorIndex = bidder.avatarColorIndex,
                    size = 44.dp,
                    highlighted = isMe,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (isMe) "${bidder.name} (You)" else bidder.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (bidder.manualEntry) {
                            StatusBadge(label = "MANUAL", color = Color(0xFF38BDF8))
                        }
                        if (isFull) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Squad full", tint = Emerald400, modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isFull) {
                            "Squad ${bidder.playersOwned}/$fixedPlayers  •  FULL"
                        } else {
                            "Squad ${bidder.playersOwned}/$fixedPlayers  •  Max Bid ₹$maxAllowed"
                        },
                        fontFamily = MonoFont,
                        fontSize = 11.sp,
                        color = if (isFull) Emerald400 else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "₹${bidder.amountLeft}",
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Gold500,
                    )
                    Text(
                        text = "Spent ₹${bidder.amountSpent}",
                        fontFamily = MonoFont,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse squad" else "Expand squad",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            PurseBar(amountLeft = bidder.amountLeft, startingPurse = startingPurse)

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (squad.isEmpty()) {
                        Text(
                            text = "No players bought yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        squad.forEach { p ->
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "${p.name} (${p.roleLabel})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "₹${p.soldPrice}",
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Emerald400,
                                )
                            }
                        }
                    }

                    if (canRemove) {
                        TextButton(
                            onClick = onRemove,
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Coral400, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remove bidder", color = Coral400)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddPlayersDialog(
    basePrice: Long,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
) {
    var namesInput by rememberSaveable { mutableStateOf("") }
    var selectedRole by rememberSaveable { mutableStateOf(AuctionConstants.DEFAULT_PLAYER_ROLES.first()) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = StadiumNavy900,
        title = {
            Text(
                text = "ADD PLAYERS",
                fontFamily = DisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = namesInput,
                    onValueChange = { namesInput = it },
                    label = { Text("Player name(s)") },
                    placeholder = { Text("One per line or comma-separated\ne.g. Virat - Batsman\nJasprit - Bowler") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_players_input"),
                )
                Text(
                    text = "Default role (all start at ₹$basePrice base price):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AuctionConstants.DEFAULT_PLAYER_ROLES.take(6).forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Gold500,
                                selectedLabelColor = Color(0xFF1A1200),
                            ),
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(namesInput, selectedRole) },
                enabled = namesInput.isNotBlank() && !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Gold500,
                    contentColor = Color(0xFF1A1200),
                ),
                modifier = Modifier.testTag("confirm_add_players_button"),
            ) {
                Text("Add to Pool")
            }
        },
    )
}

@Composable
fun AddBidderDialog(
    startingPurse: Long,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = StadiumNavy900,
        title = {
            Text(
                text = "ADD BIDDER",
                fontFamily = DisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("Person / Team name") },
                    placeholder = { Text("e.g., Rohan's XI") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_bidder_name_input"),
                )
                Text(
                    text = "Added bidders start with ₹$startingPurse purse. Friends with the APK can also join directly using the room code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Emerald400,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name) },
                enabled = name.isNotBlank() && !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Emerald400,
                    contentColor = Color(0xFF022015),
                ),
                modifier = Modifier.testTag("confirm_add_bidder_button"),
            ) {
                Text("Add Bidder")
            }
        },
    )
}
