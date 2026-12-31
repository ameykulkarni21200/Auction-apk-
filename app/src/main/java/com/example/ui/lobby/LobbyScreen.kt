package com.example.ui.lobby

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AuctionConstants
import com.example.data.AuctionMath
import com.example.data.AuctionMembership
import com.example.data.MemberRole
import com.example.data.UiState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.DisplayFont
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Gold500
import com.example.ui.theme.MonoFont
import com.example.ui.theme.StadiumNavy800
import com.example.ui.theme.StadiumNavy850
import com.example.ui.theme.StadiumNavy900
import com.example.ui.theme.StadiumNavy950

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LobbyScreen(
    viewModel: LobbyViewModel,
    userDisplayName: String,
    onOpenRoom: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val membershipsState by viewModel.membershipsState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var showJoinDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LobbyEvent.OpenRoom -> {
                    showCreateDialog = false
                    showJoinDialog = false
                    onOpenRoom(event.roomCode)
                }
                is LobbyEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }

    val emptyPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_roster)
    } else null

    Scaffold(
        containerColor = StadiumNavy950,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = StadiumNavy900,
                                border = BorderStroke(1.dp, Gold500.copy(alpha = 0.6f)),
                                modifier = Modifier.size(44.dp),
                            ) {
                                AsyncImage(
                                    model = R.drawable.ic_bidarena_logo,
                                    contentDescription = "BidArena logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "BIDARENA",
                                    fontFamily = DisplayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp,
                                    letterSpacing = 1.2.sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "Hi, $userDisplayName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Hero action card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = StadiumNavy900,
                        border = BorderStroke(1.dp, Gold500.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AsyncImage(
                                model = R.drawable.img_auction_hero,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .matchParentSize(),
                                alpha = 0.28f,
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                StadiumNavy950.copy(alpha = 0.92f),
                                                StadiumNavy900.copy(alpha = 0.72f),
                                            )
                                        )
                                    ),
                            )

                            Column(modifier = Modifier.padding(20.dp)) {
                                StatusBadge(
                                    label = "₹50+ PURSE  •  FIXED SQUAD",
                                    color = Gold500,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "READY TO OPEN THE BIDDING?",
                                    fontFamily = DisplayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 30.sp,
                                    lineHeight = 32.sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Host an auction with your player pool, total purse & fixed squad size, or join a friend's room with their 6-character code.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(18.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Button(
                                        onClick = { showCreateDialog = true },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Gold500,
                                            contentColor = Color(0xFF1A1200),
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("host_auction_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Gavel,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Host",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { showJoinDialog = true },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.2.dp, Emerald400.copy(alpha = 0.7f)),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = Emerald400,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("join_auction_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Login,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Join Code",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Section Title
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                    ) {
                        Text(
                            text = "YOUR AUCTION ROOMS",
                            style = MaterialTheme.typography.labelMedium,
                            letterSpacing = 1.2.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Gold500,
                            )
                        }
                    }
                }

                // Memberships list states
                when (val state = membershipsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                            ) {
                                CircularProgressIndicator(color = Gold500)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = state.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        val list = state.data
                        if (list.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = StadiumNavy900,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(24.dp),
                                    ) {
                                        AsyncImage(
                                            model = R.drawable.img_empty_roster,
                                            contentDescription = "No auctions yet",
                                            placeholder = emptyPreview,
                                            error = emptyPreview,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth(0.75f)
                                                .aspectRatio(4f / 3f)
                                                .clip(RoundedCornerShape(14.dp)),
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Text(
                                            text = "No auctions yet",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Tap Host to create your first auction room or Join Code to enter a friend's live bidding table.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(list, key = { it.roomCode }) { room ->
                                MembershipCard(
                                    membership = room,
                                    onClick = { onOpenRoom(room.roomCode) },
                                    onRemove = { viewModel.removeFromList(room.roomCode) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateAuctionDialog(
            defaultHostName = userDisplayName,
            isBusy = isBusy,
            onDismiss = { showCreateDialog = false },
            onCreate = { title, fixedPlayers, hostName, startingPurse ->
                viewModel.createAuction(title, fixedPlayers, hostName, startingPurse)
            },
        )
    }

    if (showJoinDialog) {
        JoinAuctionDialog(
            defaultBidderName = userDisplayName,
            isBusy = isBusy,
            onDismiss = { showJoinDialog = false },
            onJoin = { code, name ->
                viewModel.joinAuction(code, name)
            },
        )
    }
}

@Composable
private fun MembershipCard(
    membership: AuctionMembership,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val isHost = membership.parsedRole == MemberRole.AUCTIONEER
    val accent = if (isHost) Gold500 else Emerald400

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StadiumNavy850,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("room_card_${membership.roomCode}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f)),
            ) {
                Icon(
                    imageVector = if (isHost) Icons.Rounded.Gavel else Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = membership.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    StatusBadge(
                        label = if (isHost) "HOST" else "BIDDER",
                        color = accent,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = membership.roomCode,
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.2.sp,
                        color = Gold500,
                    )
                    Text(
                        text = "  •  Host: ${membership.auctioneerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove from list",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp),
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(14.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateAuctionDialog(
    defaultHostName: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, Int, String, Long) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var hostName by rememberSaveable { mutableStateOf(defaultHostName) }
    var fixedPlayers by rememberSaveable { mutableIntStateOf(AuctionConstants.DEFAULT_FIXED_PLAYERS) }
    var purseText by rememberSaveable { mutableStateOf(AuctionConstants.DEFAULT_STARTING_PURSE.toString()) }

    val parsedPurse = purseText.toLongOrNull() ?: 0L
    val isPurseValid = AuctionConstants.isValidStartingPurse(parsedPurse)
    val effectivePurse = if (isPurseValid) parsedPurse else AuctionConstants.DEFAULT_STARTING_PURSE
    val effectiveBase = AuctionConstants.basePriceForPurse(effectivePurse)

    val openingMaxBid = AuctionMath.calculateMaxAllowedBid(
        amountLeft = effectivePurse,
        playersOwned = 0,
        fixedPlayersPerTeam = fixedPlayers,
        basePrice = effectiveBase,
    )

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = StadiumNavy900,
        title = {
            Text(
                text = "HOST NEW AUCTION",
                fontFamily = DisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text("Auction name") },
                    placeholder = { Text("e.g., Sunday Cricket League") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auction_title_input"),
                )

                OutlinedTextField(
                    value = hostName,
                    onValueChange = { if (it.length <= 60) hostName = it },
                    label = { Text("Your auctioneer name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StadiumNavy800,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Fixed Players Per Team",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Exact max squad size for every bidder",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            IconButton(
                                onClick = { if (fixedPlayers > 1) fixedPlayers-- },
                                modifier = Modifier
                                    .background(StadiumNavy900, CircleShape)
                                    .testTag("min_players_minus"),
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease fixed players", tint = Gold500)
                            }
                            Text(
                                text = "$fixedPlayers players",
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = Gold500,
                            )
                            IconButton(
                                onClick = { if (fixedPlayers < 25) fixedPlayers++ },
                                modifier = Modifier
                                    .background(StadiumNavy900, CircleShape)
                                    .testTag("min_players_plus"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase fixed players", tint = Gold500)
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StadiumNavy800,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Total Auction Purse",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Multiples of ₹50 (all values scale by Purse ÷ 50)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            AuctionConstants.PURSE_PRESETS.forEach { preset ->
                                FilterChip(
                                    selected = parsedPurse == preset,
                                    onClick = { purseText = preset.toString() },
                                    label = { Text("₹$preset", fontFamily = MonoFont, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Gold500,
                                        selectedLabelColor = Color(0xFF1A1200),
                                    ),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = purseText,
                            onValueChange = { raw -> purseText = raw.filter { it.isDigit() }.take(7) },
                            label = { Text("Custom purse (₹)") },
                            placeholder = { Text("50, 500, 5000, 5000000...") },
                            isError = purseText.isNotBlank() && !isPurseValid,
                            supportingText = {
                                if (purseText.isNotBlank() && !isPurseValid) {
                                    Text("Enter a multiple of 50 between ₹50 and ₹50,00,000")
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auction_purse_input"),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Purse: ₹$effectivePurse • Scale/Base: ₹$effectiveBase • Max Open Bid: ₹$openingMaxBid",
                            fontFamily = MonoFont,
                            fontSize = 10.sp,
                            color = Emerald400,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, fixedPlayers, hostName, parsedPurse) },
                enabled = title.isNotBlank() && isPurseValid && !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Gold500,
                    contentColor = Color(0xFF1A1200),
                ),
                modifier = Modifier.testTag("confirm_create_auction_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF1A1200))
                } else {
                    Text("Create Room")
                }
            }
        },
    )
}

@Composable
private fun JoinAuctionDialog(
    defaultBidderName: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onJoin: (String, String) -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf(defaultBidderName) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = StadiumNavy900,
        title = {
            Text(
                text = "JOIN AUCTION",
                fontFamily = DisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { input ->
                        val filtered = input.uppercase().filter { it.isLetterOrDigit() }.take(6)
                        code = filtered
                    },
                    label = { Text("6-character Room Code") },
                    placeholder = { Text("e.g., ARENA7") },
                    leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = Emerald400) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_code_input"),
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text("Your team / bidder name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bidder_name_input"),
                )
                Text(
                    text = "You will automatically receive the room's starting purse when you join.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Emerald400,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code, name) },
                enabled = code.length == 6 && !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Emerald400,
                    contentColor = Color(0xFF022015),
                ),
                modifier = Modifier.testTag("confirm_join_auction_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF022015))
                } else {
                    Text("Join Room")
                }
            }
        },
    )
}
