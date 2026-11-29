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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FtcTeamDetail
import com.example.data.model.FtcTeamSummary
import com.example.data.model.GeminiTeamReport
import com.example.data.model.ScoutingNote
import com.example.ui.components.ErrorTelemetryCard
import com.example.ui.components.MatchScoreCard
import com.example.ui.components.OprPhaseBreakdownBar
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.FirstGold
import com.example.ui.theme.RedAlliance
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamDetailScreen(
    teamNumber: Int,
    season: Int,
    teamDetailState: UiState<FtcTeamDetail>,
    teamReportState: UiState<GeminiTeamReport>,
    teamNotes: List<ScoutingNote>,
    isStarred: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleStar: (FtcTeamSummary, Int, Boolean) -> Unit,
    onAnalyzeWithGemini: (FtcTeamDetail) -> Unit,
    onCompareTeam: (Int) -> Unit,
    onOpenEvent: (Int, String) -> Unit,
    onOpenTeam: (Int) -> Unit,
    onAddNoteForTeam: (Int, String) -> Unit,
    onAskCopilot: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val detail = (teamDetailState as? UiState.Success)?.data

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = detail?.summary?.name ?: "Team #$teamNumber",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "FTC #$teamNumber • Season $season",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("team_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("detail_refresh_team_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh team data",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (detail != null) {
                        IconButton(
                            onClick = { onToggleStar(detail.summary, season, isStarred) },
                            modifier = Modifier.testTag("detail_star_team_button")
                        ) {
                            Icon(
                                imageVector = if (isStarred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = if (isStarred) "Unstar team" else "Star team",
                                tint = if (isStarred) FirstGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        when (teamDetailState) {
            is UiState.Loading, UiState.Idle -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp)
                ) {
                    ErrorTelemetryCard(message = teamDetailState.message, onRetry = onRetry)
                }
            }
            is UiState.Success -> {
                val team = teamDetailState.data
                val summary = team.summary
                val qs = summary.quickStats

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Identity & Action Row
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "FTC #${summary.number}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                    summary.rookieYear?.let { year ->
                                        Text(
                                            text = "Rookie $year",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = summary.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (summary.locationDisplay.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = summary.locationDisplay,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                summary.schoolName?.takeIf { it.isNotBlank() }?.let { school ->
                                    Text(
                                        text = school,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onCompareTeam(summary.number) },
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("team_compare_button")
                                    ) {
                                        Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Compare", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onAskCopilot("Analyze FTC Team #${summary.number} (${summary.name}) for Season $season — strengths, ideal partner, and how to beat them.")
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("team_ask_copilot_button")
                                    ) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Ask AI", maxLines = 1)
                                    }
                                    Button(
                                        onClick = { onAddNoteForTeam(summary.number, summary.name) },
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("team_add_note_button")
                                    ) {
                                        Icon(Icons.Filled.AddComment, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Note", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    // OPR Telemetry & Canvas Breakdown
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "FTCSCOUT QUICKSTATS ($season)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(12.dp))
                                if (qs == null || qs.tot == null) {
                                    Text(
                                        text = "No season QuickStats published yet for Team #${summary.number} in $season.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        KpiTile(
                                            label = "TOT OPR",
                                            value = "%.1f".format(qs.tot.value),
                                            sub = if (qs.tot.rank > 0) "Rank #${qs.tot.rank}" else "",
                                            accent = EmeraldLive,
                                            modifier = Modifier.weight(1f)
                                        )
                                        KpiTile(
                                            label = "AUTO",
                                            value = qs.auto?.let { "%.1f".format(it.value) } ?: "--",
                                            sub = qs.auto?.rank?.takeIf { it > 0 }?.let { "#$it" } ?: "",
                                            accent = CyanElectric,
                                            modifier = Modifier.weight(1f)
                                        )
                                        KpiTile(
                                            label = "TELEOP",
                                            value = qs.dc?.let { "%.1f".format(it.value) } ?: "--",
                                            sub = qs.dc?.rank?.takeIf { it > 0 }?.let { "#$it" } ?: "",
                                            accent = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        KpiTile(
                                            label = "ENDGAME",
                                            value = qs.eg?.let { "%.1f".format(it.value) } ?: "--",
                                            sub = qs.eg?.rank?.takeIf { it > 0 }?.let { "#$it" } ?: "",
                                            accent = FirstGold,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    OprPhaseBreakdownBar(
                                        autoOpr = qs.auto?.value ?: 0.0,
                                        dcOpr = qs.dc?.value ?: 0.0,
                                        egOpr = qs.eg?.value ?: 0.0
                                    )
                                }
                            }
                        }
                    }

                    // Gemini AI Team Dossier Card
                    item {
                        GeminiTeamDossierCard(
                            team = team,
                            reportState = teamReportState,
                            onAnalyze = { onAnalyzeWithGemini(team) }
                        )
                    }

                    // User Scouting Notes for Team
                    if (teamNotes.isNotEmpty()) {
                        item {
                            Text(
                                text = "Your Scouting Notes (${teamNotes.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(teamNotes, key = { it.id }) { note ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${note.parsedType.label} • ${note.drivetrain}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "${"★".repeat(note.rating.toInt())}${"☆".repeat((5 - note.rating.toInt()).coerceAtLeast(0))}",
                                            color = FirstGold,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(note.notes, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }

                    // Event Participations
                    if (team.events.isNotEmpty()) {
                        item {
                            Text(
                                text = "Competitions (${team.events.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(team.events, key = { it.eventCode }) { ev ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenEvent(ev.season, ev.eventCode) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = ev.eventName,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = ev.rank?.let { "Rank #$it" } ?: ev.eventCode,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = FirstGold
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Record ${ev.wins}-${ev.losses}-${ev.ties} • OPR ${ev.totOpr?.let { "%.1f".format(it) } ?: "N/A"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (ev.awards.isNotEmpty()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = ev.awards.joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FirstGold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Recent Matches
                    if (team.matches.isNotEmpty()) {
                        item {
                            Text(
                                text = "Recent Matches (${team.matches.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(team.matches.take(15), key = { "${it.id}_${it.matchNum}" }) { match ->
                            MatchScoreCard(
                                match = match,
                                highlightTeamNumber = summary.number,
                                onTeamClick = onOpenTeam
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
            if (sub.isNotBlank()) {
                Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun GeminiTeamDossierCard(
    team: FtcTeamDetail,
    reportState: UiState<GeminiTeamReport>,
    onAnalyze: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)),
        border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Gemini AI Scouting Dossier", style = MaterialTheme.typography.titleMedium)
                }
                if (reportState is UiState.Idle || reportState is UiState.Error) {
                    Button(
                        onClick = onAnalyze,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.testTag("analyze_team_gemini_button")
                    ) {
                        Text("Analyze")
                    }
                }
            }

            when (reportState) {
                UiState.Idle -> {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Generate an AI scouting report combining FTCScout OPR metrics, match history, and your pit notes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                UiState.Loading -> {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Gemini is synthesizing team telemetry...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is UiState.Error -> {
                    Spacer(Modifier.height(10.dp))
                    ErrorTelemetryCard(message = reportState.message, onRetry = onAnalyze)
                }
                is UiState.Success -> {
                    val r = reportState.data
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(6.dp), color = CyanElectric.copy(alpha = 0.2f)) {
                            Text(r.playStyle, style = MaterialTheme.typography.labelSmall, color = CyanElectric, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                        Surface(shape = RoundedCornerShape(6.dp), color = EmeraldLive.copy(alpha = 0.2f)) {
                            Text("${r.scoutingConfidence} Confidence", style = MaterialTheme.typography.labelSmall, color = EmeraldLive, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(r.headline, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    Text("STRENGTHS", style = MaterialTheme.typography.labelSmall, color = EmeraldLive)
                    r.strengths.forEach { s ->
                        Text("• $s", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("WATCHOUTS", style = MaterialTheme.typography.labelSmall, color = RedAlliance)
                    r.watchouts.forEach { w ->
                        Text("• $w", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("IDEAL ALLIANCE PARTNER", style = MaterialTheme.typography.labelSmall, color = FirstGold)
                    Text(r.idealPartnerProfile, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("MATCH STRATEGY", style = MaterialTheme.typography.labelSmall, color = CyanElectric)
                    Text(r.matchStrategyTip, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}
