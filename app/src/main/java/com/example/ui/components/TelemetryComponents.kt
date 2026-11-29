package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FtcEventSummary
import com.example.data.model.FtcMatch
import com.example.data.model.FtcTeamSummary
import com.example.ui.theme.BlueAlliance
import com.example.ui.theme.BlueAllianceContainer
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.FirstGold
import com.example.ui.theme.RedAlliance
import com.example.ui.theme.RedAllianceContainer
import kotlin.math.max

@Composable
fun OprPhaseBreakdownBar(
    autoOpr: Double,
    dcOpr: Double,
    egOpr: Double,
    modifier: Modifier = Modifier
) {
    val safeAuto = max(0.0, autoOpr)
    val safeDc = max(0.0, dcOpr)
    val safeEg = max(0.0, egOpr)
    val total = max(1.0, safeAuto + safeDc + safeEg)

    val autoFrac by animateFloatAsState(
        targetValue = (safeAuto / total).toFloat(),
        animationSpec = tween(500),
        label = "autoFrac"
    )
    val dcFrac by animateFloatAsState(
        targetValue = (safeDc / total).toFloat(),
        animationSpec = tween(500),
        label = "dcFrac"
    )
    val egFrac by animateFloatAsState(
        targetValue = (safeEg / total).toFloat(),
        animationSpec = tween(500),
        label = "egFrac"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
        ) {
            val w = size.width
            val h = size.height
            val autoW = w * autoFrac
            val dcW = w * dcFrac
            val egW = w * egFrac

            drawRect(color = Color(0xFF1E293B), size = size)
            if (autoW > 0f) {
                drawRect(color = CyanElectric, topLeft = Offset.Zero, size = Size(autoW, h))
            }
            if (dcW > 0f) {
                drawRect(color = BlueAlliance, topLeft = Offset(autoW, 0f), size = Size(dcW, h))
            }
            if (egW > 0f) {
                drawRect(color = FirstGold, topLeft = Offset(autoW + dcW, 0f), size = Size(egW, h))
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PhaseLegendDot("Auto", autoOpr, CyanElectric)
            PhaseLegendDot("Teleop", dcOpr, BlueAlliance)
            PhaseLegendDot("Endgame", egOpr, FirstGold)
        }
    }
}

@Composable
private fun PhaseLegendDot(label: String, value: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$label ${"%.1f".format(value)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun HeadToHeadComparisonChart(
    teamANumber: Int,
    teamBNumber: Int,
    metrics: List<Triple<String, Double, Double>>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(RedAlliance))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Team #$teamANumber",
                    style = MaterialTheme.typography.labelMedium,
                    color = RedAlliance
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Team #$teamBNumber",
                    style = MaterialTheme.typography.labelMedium,
                    color = BlueAlliance
                )
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(10.dp).clip(CircleShape).background(BlueAlliance))
            }
        }

        metrics.forEach { (label, valA, valB) ->
            val maxVal = max(1.0, max(valA, valB))
            val fracA by animateFloatAsState((max(0.0, valA) / maxVal).toFloat(), tween(500), label = "a_$label")
            val fracB by animateFloatAsState((max(0.0, valB) / maxVal).toFloat(), tween(500), label = "b_$label")

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "%.1f".format(valA),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (valA >= valB) RedAlliance else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "%.1f".format(valB),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (valB >= valA) BlueAlliance else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                ) {
                    val half = size.width / 2f - 4.dp.toPx()
                    val centerLeft = size.width / 2f - 2.dp.toPx()
                    val centerRight = size.width / 2f + 2.dp.toPx()
                    val h = size.height

                    // Background tracks
                    drawRoundRect(
                        color = Color(0xFF1E293B),
                        topLeft = Offset(0f, 0f),
                        size = Size(half, h),
                        cornerRadius = CornerRadius(5.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color(0xFF1E293B),
                        topLeft = Offset(centerRight, 0f),
                        size = Size(half, h),
                        cornerRadius = CornerRadius(5.dp.toPx())
                    )

                    val lenA = half * fracA
                    val lenB = half * fracB
                    if (lenA > 0f) {
                        drawRoundRect(
                            color = RedAlliance,
                            topLeft = Offset(centerLeft - lenA, 0f),
                            size = Size(lenA, h),
                            cornerRadius = CornerRadius(5.dp.toPx())
                        )
                    }
                    if (lenB > 0f) {
                        drawRoundRect(
                            color = BlueAlliance,
                            topLeft = Offset(centerRight, 0f),
                            size = Size(lenB, h),
                            cornerRadius = CornerRadius(5.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EventCard(
    event: FtcEventSummary,
    isTracked: Boolean,
    onClick: () -> Unit,
    onToggleTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("event_card_${event.code}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(
            width = 1.dp,
            color = if (event.ongoing) EmeraldLive.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val statusColor = when {
                        event.ongoing -> EmeraldLive
                        event.finished -> MaterialTheme.colorScheme.onSurfaceVariant
                        event.started -> MaterialTheme.colorScheme.primary
                        else -> FirstGold
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (event.ongoing) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldLive)
                                )
                                Spacer(Modifier.width(5.dp))
                            }
                            Text(
                                text = event.statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = event.code,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = onToggleTrack,
                    modifier = Modifier.testTag("track_event_${event.code}")
                ) {
                    Icon(
                        imageVector = if (isTracked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = if (isTracked) "Untrack event" else "Track event",
                        tint = if (isTracked) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = event.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = event.locationDisplay.ifBlank { event.venue ?: "FTC Official Event" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (event.startDate.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = event.startDate.take(10),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun TeamCard(
    team: FtcTeamSummary,
    isStarred: Boolean,
    onClick: () -> Unit,
    onToggleStar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("team_card_${team.number}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.width(74.dp)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "#${team.number}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    team.quickStats?.tot?.let { tot ->
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${"%.0f".format(tot.value)} OPR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = team.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (team.locationDisplay.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = team.locationDisplay,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                team.quickStats?.tot?.rank?.takeIf { it > 0 }?.let { rank ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Global Rank #$rank",
                        style = MaterialTheme.typography.labelSmall,
                        color = FirstGold
                    )
                }
            }

            IconButton(
                onClick = onToggleStar,
                modifier = Modifier.testTag("star_team_${team.number}")
            ) {
                Icon(
                    imageVector = if (isStarred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = if (isStarred) "Unstar team" else "Star team",
                    tint = if (isStarred) FirstGold else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MatchScoreCard(
    match: FtcMatch,
    highlightTeamNumber: Int? = null,
    onTeamClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.description.ifBlank { "Match ${match.matchNum}" },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (match.hasBeenPlayed) "FINAL" else "SCHEDULED",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (match.hasBeenPlayed) EmeraldLive else FirstGold
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AllianceScoreBox(
                    label = "RED",
                    teams = match.redTeams,
                    score = match.redScore,
                    auto = match.redAuto,
                    dc = match.redDc,
                    eg = match.redEg,
                    isWinner = match.winnerSide == "RED",
                    accentColor = RedAlliance,
                    bgColor = RedAllianceContainer,
                    highlightTeam = highlightTeamNumber,
                    onTeamClick = onTeamClick,
                    modifier = Modifier.weight(1f)
                )
                AllianceScoreBox(
                    label = "BLUE",
                    teams = match.blueTeams,
                    score = match.blueScore,
                    auto = match.blueAuto,
                    dc = match.blueDc,
                    eg = match.blueEg,
                    isWinner = match.winnerSide == "BLUE",
                    accentColor = BlueAlliance,
                    bgColor = BlueAllianceContainer,
                    highlightTeam = highlightTeamNumber,
                    onTeamClick = onTeamClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AllianceScoreBox(
    label: String,
    teams: List<Int>,
    score: Int?,
    auto: Int?,
    dc: Int?,
    eg: Int?,
    isWinner: Boolean,
    accentColor: Color,
    bgColor: Color,
    highlightTeam: Int?,
    onTeamClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor.copy(alpha = 0.55f))
            .border(
                width = if (isWinner) 1.5.dp else 1.dp,
                color = if (isWinner) accentColor else accentColor.copy(alpha = 0.28f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isWinner) "$label WIN" else label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = score?.toString() ?: "--",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            teams.forEach { num ->
                val isHighlighted = highlightTeam == num
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isHighlighted) accentColor else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                    modifier = Modifier.clickable { onTeamClick(num) }
                ) {
                    Text(
                        text = "#$num",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isHighlighted) Color.White else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }
        }
        if (auto != null || dc != null || eg != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "A:${auto ?: "-"}  T:${dc ?: "-"}  E:${eg ?: "-"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun EmptyTelemetryState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ErrorTelemetryCard(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = "Error",
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            if (onRetry != null) {
                Spacer(Modifier.height(10.dp))
                Button(onClick = onRetry) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry")
                }
            }
        }
    }
}
