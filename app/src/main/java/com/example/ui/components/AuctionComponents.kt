package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuctionConstants
import com.example.data.BidLimitBreakdown
import com.example.ui.theme.BidderAvatarPalette
import com.example.ui.theme.Coral400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Gold500
import com.example.ui.theme.MonoFont
import com.example.ui.theme.StadiumNavy800
import com.example.ui.theme.StadiumNavy900

fun avatarColorFor(index: Long): Color {
    val safeIndex = ((index % BidderAvatarPalette.size) + BidderAvatarPalette.size) % BidderAvatarPalette.size
    return BidderAvatarPalette[safeIndex.toInt()]
}

fun initialsFor(name: String): String {
    val parts = name.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "${parts[0].first()}${parts[1].first()}".uppercase()
    }
}

@Composable
fun BidderAvatar(
    name: String,
    colorIndex: Long,
    size: Dp = 40.dp,
    highlighted: Boolean = false,
) {
    val accent = avatarColorFor(colorIndex)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.2f))
            .border(
                width = if (highlighted) 2.5.dp else 1.5.dp,
                color = if (highlighted) Gold500 else accent.copy(alpha = 0.75f),
                shape = CircleShape,
            ),
    ) {
        Text(
            text = initialsFor(name),
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.36f).sp,
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
fun RoomCodePill(
    roomCode: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StadiumNavy800,
        border = BorderStroke(1.dp, Gold500.copy(alpha = 0.45f)),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onCopy),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            Text(
                text = "CODE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = roomCode,
                fontFamily = MonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                letterSpacing = 1.5.sp,
                color = Gold500,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy room code",
                tint = Gold500,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
fun StatusBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = modifier,
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun PurseBar(
    amountLeft: Long,
    startingPurse: Long = AuctionConstants.STARTING_PURSE,
    modifier: Modifier = Modifier,
) {
    val target = (amountLeft.toFloat() / startingPurse.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(),
        label = "purse_progress",
    )
    val tint = when {
        target > 0.45f -> Emerald500
        target > 0.2f -> Gold500
        else -> Coral400
    }
    LinearProgressIndicator(
        progress = { animatedProgress },
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp)),
        color = tint,
        trackColor = StadiumNavy800,
        strokeCap = StrokeCap.Round,
    )
}

@Composable
fun MaxBidBreakdownCard(
    breakdown: BidLimitBreakdown,
    isLeading: Boolean,
    startingPurse: Long = AuctionConstants.DEFAULT_STARTING_PURSE,
    modifier: Modifier = Modifier,
) {
    val accent = when {
        breakdown.isSquadFull -> Emerald400
        isLeading -> Emerald400
        breakdown.canAffordNextBid -> Gold500
        else -> Coral400
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StadiumNavy900,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = when {
                            breakdown.isSquadFull || isLeading -> Icons.Rounded.CheckCircle
                            breakdown.canAffordNextBid -> Icons.Rounded.Shield
                            else -> Icons.Rounded.WarningAmber
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            breakdown.isSquadFull -> "SQUAD FULL"
                            isLeading -> "YOU ARE LEADING"
                            else -> "YOUR MAX BID LIMIT"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                }
                Text(
                    text = "Squad ${breakdown.playersOwned}/${breakdown.fixedPlayersPerTeam}",
                    fontFamily = MonoFont,
                    fontSize = 12.sp,
                    color = if (breakdown.isSquadFull) Emerald400 else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MetricMiniColumn(label = "Left", value = "₹${breakdown.amountLeft}", valueColor = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = "−",
                    fontFamily = MonoFont,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Bottom).padding(bottom = 2.dp),
                )
                MetricMiniColumn(
                    label = if (breakdown.isSquadFull) {
                        "Slots left"
                    } else {
                        "Reserve (${breakdown.stillNeededAfterWin} × ₹${breakdown.basePrice})"
                    },
                    value = if (breakdown.isSquadFull) "0" else "₹${breakdown.reservedForSquad}",
                    valueColor = if (!breakdown.isSquadFull && breakdown.reservedForSquad > 0) Coral400 else Emerald400,
                )
                Text(
                    text = "=",
                    fontFamily = MonoFont,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Bottom).padding(bottom = 2.dp),
                )
                MetricMiniColumn(
                    label = "Max Bid",
                    value = if (breakdown.isSquadFull) "FULL" else "₹${breakdown.maxAllowedBid}",
                    valueColor = accent,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            PurseBar(amountLeft = breakdown.amountLeft, startingPurse = startingPurse)
        }
    }
}

@Composable
private fun MetricMiniColumn(
    label: String,
    value: String,
    valueColor: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            maxLines = 1,
        )
        Text(
            text = value,
            fontFamily = MonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = valueColor,
        )
    }
}
