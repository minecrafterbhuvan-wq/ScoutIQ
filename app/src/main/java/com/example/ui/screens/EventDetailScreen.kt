package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsScore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EventTeamStat
import com.example.data.model.FtcEventDetail
import com.example.data.model.FtcEventSummary
import com.example.data.model.FtcTeamSummary
import com.example.data.model.GeminiAlliancePlan
import com.example.data.model.QuickStats
import com.example.data.model.StatValue
import com.example.ui.components.EmptyTelemetryState
import com.example.ui.components.ErrorTelemetryCard
import com.example.ui.components.MatchScoreCard
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.FirstGold
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailScreen(
    season: Int,
    eventCode: String,
    eventDetailState: UiState<FtcEventDetail>,
    alliancePlanState: UiState<GeminiAlliancePlan>,
    isTracked: Boolean,
    starredTeamNumbers: Set<Int>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleTrack: (FtcEventSummary, Boolean) -> Unit,
    onTeamClick: (Int) -> Unit,
    onToggleStarTeam: (FtcTeamSummary, Int, Boolean) -> Unit,
    onGenerateAlliancePlan: (FtcEventDetail) -> Unit,
    onAskCopilot: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAdvisorSheet by remember { mutableStateOf(false) }

    val detail = (eventDetailState as? UiState.Success)?.data

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = detail?.summary?.name ?: eventCode,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "$season • $eventCode",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("detail_refresh_event_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh event data",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (detail != null) {
                        IconButton(
                            onClick = { onToggleTrack(detail.summary, isTracked) },
                            modifier = Modifier.testTag("detail_track_event_button")
                        ) {
                            Icon(
                                imageVector = if (isTracked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = if (isTracked) "Untrack event" else "Track event",
                                tint = if (isTracked) FirstGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (eventDetailState) {
                is UiState.Loading, UiState.Idle -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.padding(16.dp)) {
                        ErrorTelemetryCard(message = eventDetailState.message, onRetry = onRetry)
                    }
                }
                is UiState.Success -> {
                    val event = eventDetailState.data

                    // Gemini Alliance Selection Advisor CTA Banner
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${event.teams.size} Teams • ${event.matches.size} Matches",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = event.summary.locationDisplay.ifBlank { "FTC Competition Telemetry" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    onAskCopilot("Give me a quick strategic breakdown and top alliance contenders for ${event.summary.name} (${event.summary.code}).")
                                },
                                modifier = Modifier.testTag("event_ask_copilot_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "Ask Gemini Copilot about this event",
                                    tint = CyanElectric
                                )
                            }
                            Button(
                                onClick = {
                                    showAdvisorSheet = true
                                    if (alliancePlanState is UiState.Idle || alliancePlanState is UiState.Error) {
                                        onGenerateAlliancePlan(event)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyanElectric,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("gemini_alliance_advisor_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("AI Picks")
                            }
                        }
                    }

                    val tabs = listOf("Rankings (${event.teams.size})", "Matches (${event.matches.size})", "Awards (${event.awards.size})")
                    TabRow(selectedTabIndex = selectedTab) {
                        tabs.forEachIndexed { idx, title ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }

                    when (selectedTab) {
                        0 -> EventRankingsList(
                            teams = event.teams,
                            season = event.summary.season,
                            starredTeamNumbers = starredTeamNumbers,
                            onTeamClick = onTeamClick,
                            onToggleStarTeam = onToggleStarTeam
                        )
                        1 -> EventMatchesList(
                            matches = event.matches,
                            onTeamClick = onTeamClick
                        )
                        2 -> EventAwardsList(
                            awards = event.awards,
                            onTeamClick = onTeamClick
                        )
                    }
                }
            }
        }
    }

    if (showAdvisorSheet && detail != null) {
        ModalBottomSheet(onDismissRequest = { showAdvisorSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyanElectric)
                    Text(
                        text = "Gemini Alliance Selection Advisor",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(12.dp))

                when (alliancePlanState) {
                    is UiState.Loading, UiState.Idle -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Analyzing OPR splits, rankings & pit notes...")
                        }
                    }
                    is UiState.Error -> {
                        ErrorTelemetryCard(
                            message = alliancePlanState.message,
                            onRetry = { onGenerateAlliancePlan(detail) }
                        )
                    }
                    is UiState.Success -> {
                        val plan = alliancePlanState.data
                        Text(
                            text = plan.eventSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = "FIRST PICK TARGETS",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanElectric
                        )
                        Spacer(Modifier.height(8.dp))
                        plan.firstPickTargets.forEach { rec ->
                            RecommendationCard(
                                tier = rec.tier,
                                teamNumber = rec.teamNumber,
                                reason = rec.reason,
                                onClick = {
                                    showAdvisorSheet = false
                                    onTeamClick(rec.teamNumber)
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "SECOND PICK SLEEPERS",
                            style = MaterialTheme.typography.labelMedium,
                            color = FirstGold
                        )
                        Spacer(Modifier.height(8.dp))
                        plan.secondPickSleepers.forEach { rec ->
                            RecommendationCard(
                                tier = rec.tier,
                                teamNumber = rec.teamNumber,
                                reason = rec.reason,
                                onClick = {
                                    showAdvisorSheet = false
                                    onTeamClick(rec.teamNumber)
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                        }

                        Spacer(Modifier.height(8.dp))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "PLAYOFF GAMEPLAN",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldLive
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = plan.eliminationStrategy,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    tier: String,
    teamNumber: Int,
    reason: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "#$teamNumber",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = tier,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EventRankingsList(
    teams: List<EventTeamStat>,
    season: Int,
    starredTeamNumbers: Set<Int>,
    onTeamClick: (Int) -> Unit,
    onToggleStarTeam: (FtcTeamSummary, Int, Boolean) -> Unit
) {
    if (teams.isEmpty()) {
        EmptyTelemetryState(
            icon = Icons.Filled.EmojiEvents,
            title = "Rankings not posted yet",
            subtitle = "Check back once qualification matches begin."
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(teams, key = { it.teamNumber }) { stat ->
            val starred = stat.teamNumber in starredTeamNumbers
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTeamClick(stat.teamNumber) },
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if ((stat.rank ?: 99) <= 4) FirstGold.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.width(46.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stat.rank?.let { "#$it" } ?: "--",
                                style = MaterialTheme.typography.labelMedium,
                                color = if ((stat.rank ?: 99) <= 4) FirstGold
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "#${stat.teamNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stat.teamName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "W-L-T ${stat.recordDisplay}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            stat.totOpr?.let { opr ->
                                Text(
                                    text = "OPR ${"%.1f".format(opr)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldLive
                                )
                            }
                            stat.autoOpr?.let { auto ->
                                Text(
                                    text = "A ${"%.1f".format(auto)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanElectric
                                )
                            }
                        }
                    }
                    IconButton(onClick = {
                        val summary = FtcTeamSummary(
                            number = stat.teamNumber,
                            name = stat.teamName,
                            quickStats = QuickStats(
                                season = season,
                                tot = stat.totOpr?.let { StatValue(it, stat.rank ?: 0) },
                                auto = stat.autoOpr?.let { StatValue(it, 0) },
                                dc = stat.dcOpr?.let { StatValue(it, 0) },
                                eg = stat.egOpr?.let { StatValue(it, 0) }
                            )
                        )
                        onToggleStarTeam(summary, season, starred)
                    }) {
                        Icon(
                            imageVector = if (starred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = if (starred) "Unstar team" else "Star team",
                            tint = if (starred) FirstGold else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EventMatchesList(
    matches: List<com.example.data.model.FtcMatch>,
    onTeamClick: (Int) -> Unit
) {
    if (matches.isEmpty()) {
        EmptyTelemetryState(
            icon = Icons.Filled.SportsScore,
            title = "No matches published yet",
            subtitle = "Match schedules and scores appear here once generated."
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(matches, key = { "${it.id}_${it.matchNum}" }) { match ->
            MatchScoreCard(match = match, onTeamClick = onTeamClick)
        }
    }
}

@Composable
private fun EventAwardsList(
    awards: List<com.example.data.model.FtcAward>,
    onTeamClick: (Int) -> Unit
) {
    if (awards.isEmpty()) {
        EmptyTelemetryState(
            icon = Icons.Filled.EmojiEvents,
            title = "No awards posted yet",
            subtitle = "Competition awards will appear after the closing ceremony."
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(awards) { award ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { if (award.teamNumber > 0) onTeamClick(award.teamNumber) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, FirstGold.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = FirstGold)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(award.name, style = MaterialTheme.typography.titleSmall, color = FirstGold)
                        Text(
                            "#${award.teamNumber} ${award.teamName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
