package com.example.ui.room

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AuctionRoom
import com.example.data.AuctionStatus
import com.example.data.UiState
import com.example.ui.components.RoomCodePill
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Coral400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Gold500
import com.example.ui.theme.StadiumNavy800
import com.example.ui.theme.StadiumNavy900
import com.example.ui.theme.StadiumNavy950
import kotlinx.coroutines.launch

private enum class RoomTab(val label: String) {
    STAGE("Stage"),
    PLAYERS("Players"),
    TEAMS("Teams"),
}

@Composable
fun AuctionRoomScreen(
    viewModel: AuctionRoomViewModel,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableStateOf(RoomTab.STAGE) }
    var showAddPlayersDialog by rememberSaveable { mutableStateOf(false) }
    var showAddBidderDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is RoomEvent.Toast -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    val currentRoom = (roomState as? UiState.Success)?.data
    val isHost = currentRoom?.isAuctioneer(viewModel.currentUserId) == true

    fun copyRoomCode(code: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("BidArena Room Code", code))
        scope.launch { snackbarHostState.showSnackbar("Room code $code copied!") }
    }

    fun shareRoomCode(room: AuctionRoom) {
        val text = "Join my BidArena auction \"${room.title}\"!\n" +
            "Room Code: ${room.roomCode}\n" +
            "Rules: ₹${room.startingPurse} purse • ₹${room.effectiveBasePrice} base price • Fixed ${room.fixedPlayersPerTeam} players/team"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Auction Invite"))
    }

    Scaffold(
        containerColor = StadiumNavy950,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.navigationBars,
        floatingActionButton = {
            if (isHost && currentRoom != null) {
                when (selectedTab) {
                    RoomTab.PLAYERS -> ExtendedFloatingActionButton(
                        onClick = { showAddPlayersDialog = true },
                        containerColor = Gold500,
                        contentColor = Color(0xFF1A1200),
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Add Players") },
                        modifier = Modifier.testTag("fab_add_players"),
                    )
                    RoomTab.TEAMS -> ExtendedFloatingActionButton(
                        onClick = { showAddBidderDialog = true },
                        containerColor = Emerald400,
                        contentColor = Color(0xFF022015),
                        icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
                        text = { Text("Add Bidder") },
                        modifier = Modifier.testTag("fab_add_bidder"),
                    )
                    RoomTab.STAGE -> Unit
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = StadiumNavy900,
                tonalElevation = 0.dp,
            ) {
                NavigationBarItem(
                    selected = selectedTab == RoomTab.STAGE,
                    onClick = { selectedTab = RoomTab.STAGE },
                    icon = { Icon(Icons.Rounded.Gavel, contentDescription = "Live Stage") },
                    label = { Text(RoomTab.STAGE.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Gold500,
                        selectedTextColor = Gold500,
                        indicatorColor = Gold500.copy(alpha = 0.16f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("tab_stage"),
                )
                NavigationBarItem(
                    selected = selectedTab == RoomTab.PLAYERS,
                    onClick = { selectedTab = RoomTab.PLAYERS },
                    icon = { Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, contentDescription = "Players") },
                    label = {
                        Text(
                            if (currentRoom != null) "Players (${currentRoom.players.size})"
                            else RoomTab.PLAYERS.label
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Gold500,
                        selectedTextColor = Gold500,
                        indicatorColor = Gold500.copy(alpha = 0.16f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("tab_players"),
                )
                NavigationBarItem(
                    selected = selectedTab == RoomTab.TEAMS,
                    onClick = { selectedTab = RoomTab.TEAMS },
                    icon = {
                        Icon(
                            if (selectedTab == RoomTab.TEAMS) Icons.Rounded.Groups else Icons.Outlined.Groups,
                            contentDescription = "Teams and purses",
                        )
                    },
                    label = {
                        Text(
                            if (currentRoom != null) "Teams (${currentRoom.bidders.size})"
                            else RoomTab.TEAMS.label
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Gold500,
                        selectedTextColor = Gold500,
                        indicatorColor = Gold500.copy(alpha = 0.16f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("tab_teams"),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("back_to_lobby_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to lobby",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentRoom?.title ?: viewModel.roomCode,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (currentRoom != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val (statusText, statusColor) = when (currentRoom.parsedStatus) {
                                AuctionStatus.SETUP -> "SETUP" to Gold500
                                AuctionStatus.LIVE -> "● LIVE" to Coral400
                                AuctionStatus.COMPLETED -> "ENDED" to Emerald400
                            }
                            StatusBadge(label = statusText, color = statusColor)
                            Text(
                                text = "Fixed ${currentRoom.fixedPlayersPerTeam} • ₹${currentRoom.startingPurse}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }

                RoomCodePill(
                    roomCode = viewModel.roomCode,
                    onCopy = { copyRoomCode(viewModel.roomCode) },
                )

                if (currentRoom != null) {
                    IconButton(onClick = { shareRoomCode(currentRoom) }) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share room invite",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Live event ticker
            AnimatedVisibility(visible = currentRoom != null && currentRoom.lastEventText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(0.dp),
                    color = StadiumNavy800,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = currentRoom?.lastEventText ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Gold500,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
            }

            // Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                contentAlignment = Alignment.Center,
            ) {
                when (val state = roomState) {
                    is UiState.Loading -> CircularProgressIndicator(color = Gold500)
                    is UiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.padding(20.dp),
                        ) {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                    is UiState.Success -> {
                        val room = state.data
                        when (selectedTab) {
                            RoomTab.STAGE -> StageTab(
                                room = room,
                                currentUserId = viewModel.currentUserId,
                                isBusy = isBusy,
                                onUpdateFixedPlayers = viewModel::updateFixedPlayers,
                                onUpdateStartingPurse = viewModel::updateStartingPurse,
                                onUpdateBasePrice = viewModel::updateBasePrice,
                                onUpdateBidIncrement = viewModel::updateBidIncrement,
                                onPassCounterBid = { viewModel.passCounterBid(byAuctioneer = isHost) },
                                onOpenAddPlayers = { showAddPlayersDialog = true },
                                onOpenAddBidder = { showAddBidderDialog = true },
                                onShareCode = { shareRoomCode(room) },
                                onBringNextPlayer = viewModel::bringPlayerLive,
                                onPlaceMyBid = viewModel::placeMyBid,
                                onPlacePaddleBid = viewModel::placeAuctioneerPaddleBid,
                                onSellPlayer = viewModel::sellActivePlayer,
                                onMarkUnsold = viewModel::markUnsold,
                                onUndoBid = viewModel::undoLastBid,
                                onRequeueUnsold = viewModel::requeueUnsold,
                                onFinishAuction = viewModel::finishAuction,
                            )
                            RoomTab.PLAYERS -> PlayersTab(
                                room = room,
                                isHost = isHost,
                                isBusy = isBusy,
                                onBringLive = { pid ->
                                    viewModel.bringPlayerLive(pid)
                                    selectedTab = RoomTab.STAGE
                                },
                                onDeletePlayer = viewModel::removePlayer,
                            )
                            RoomTab.TEAMS -> TeamsTab(
                                room = room,
                                currentUserId = viewModel.currentUserId,
                                isHost = isHost,
                                isBusy = isBusy,
                                onRemoveBidder = viewModel::removeBidder,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddPlayersDialog) {
        AddPlayersDialog(
            basePrice = currentRoom?.effectiveBasePrice ?: 1L,
            isBusy = isBusy,
            onDismiss = { showAddPlayersDialog = false },
            onAdd = { names, role ->
                viewModel.addPlayersBatch(names, role)
                showAddPlayersDialog = false
            },
        )
    }

    if (showAddBidderDialog) {
        AddBidderDialog(
            startingPurse = currentRoom?.startingPurse ?: 50L,
            isBusy = isBusy,
            onDismiss = { showAddBidderDialog = false },
            onAdd = { name ->
                viewModel.addManualBidder(name)
                showAddBidderDialog = false
            },
        )
    }
}
