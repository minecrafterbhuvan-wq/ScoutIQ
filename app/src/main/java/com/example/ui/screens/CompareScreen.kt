package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.FtcTeamDetail
import com.example.data.model.StarredTeam
import com.example.ui.components.EmptyTelemetryState
import com.example.ui.components.ErrorTelemetryCard
import com.example.ui.components.HeadToHeadComparisonChart
import com.example.ui.theme.BlueAlliance
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.RedAlliance
import com.example.ui.viewmodel.UiState

@Composable
fun CompareScreen(
    selectedSeason: Int,
    starredTeams: List<StarredTeam>,
    teamAState: UiState<FtcTeamDetail>,
    teamBState: UiState<FtcTeamDetail>,
    verdictState: UiState<String>,
    onLoadTeam: (slot: Int, teamNumber: Int) -> Unit,
    onSwapTeams: () -> Unit,
    onRunVerdict: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val currentA = (teamAState as? UiState.Success)?.data
    val currentB = (teamBState as? UiState.Success)?.data

    var inputA by remember(currentA?.summary?.number) {
        mutableStateOf(currentA?.summary?.number?.toString() ?: "")
    }
    var inputB by remember(currentB?.summary?.number) {
        mutableStateOf(currentB?.summary?.number?.toString() ?: "")
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "HEAD-TO-HEAD ENGINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Compare & Matchup ($selectedSeason)",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }

        // Team Number Inputs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputA,
                    onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) inputA = it },
                    label = { Text("Team A #", color = RedAlliance) },
                    placeholder = { Text("19460") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        keyboard?.hide()
                        inputA.toIntOrNull()?.let { onLoadTeam(0, it) }
                    }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("compare_team_a_input")
                )
                IconButton(
                    onClick = {
                        val tmp = inputA
                        inputA = inputB
                        inputB = tmp
                        onSwapTeams()
                    },
                    modifier = Modifier.size(48.dp).testTag("swap_compare_teams_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = "Swap Team A and Team B",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = inputB,
                    onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) inputB = it },
                    label = { Text("Team B #", color = BlueAlliance) },
                    placeholder = { Text("11115") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        keyboard?.hide()
                        inputB.toIntOrNull()?.let { onLoadTeam(1, it) }
                    }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("compare_team_b_input")
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    keyboard?.hide()
                    inputA.toIntOrNull()?.let { onLoadTeam(0, it) }
                    inputB.toIntOrNull()?.let { onLoadTeam(1, it) }
                },
                enabled = inputA.toIntOrNull() != null && inputB.toIntOrNull() != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("load_compare_teams_button")
            ) {
                Icon(Icons.Filled.CompareArrows, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Fetch Telemetry")
            }
        }

        // Quick-fill from Starred Watchlist
        if (starredTeams.isNotEmpty()) {
            item {
                Text(
                    text = "Tap starred team to assign slot:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(starredTeams, key = { it.id }) { team ->
                        AssistChip(
                            onClick = {
                                val num = team.teamNumber.toInt()
                                if (inputA.isBlank() || (inputA.isNotBlank() && inputB.isNotBlank())) {
                                    inputA = num.toString()
                                    onLoadTeam(0, num)
                                } else {
                                    inputB = num.toString()
                                    onLoadTeam(1, num)
                                }
                            },
                            label = { Text("#${team.teamNumber} ${team.teamName.take(14)}") }
                        )
                    }
                }
            }
        }

        // Loading / Error states for slots
        if (teamAState is UiState.Loading || teamBState is UiState.Loading) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
        if (teamAState is UiState.Error) {
            item { ErrorTelemetryCard(message = "Team A: ${teamAState.message}") }
        }
        if (teamBState is UiState.Error) {
            item { ErrorTelemetryCard(message = "Team B: ${teamBState.message}") }
        }

        if (currentA != null && currentB != null) {
            item {
                val aQs = currentA.summary.quickStats
                val bQs = currentB.summary.quickStats
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "${currentA.summary.name} vs ${currentB.summary.name}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(14.dp))
                        HeadToHeadComparisonChart(
                            teamANumber = currentA.summary.number,
                            teamBNumber = currentB.summary.number,
                            metrics = listOf(
                                Triple("Total OPR", aQs?.tot?.value ?: 0.0, bQs?.tot?.value ?: 0.0),
                                Triple("Auto OPR", aQs?.auto?.value ?: 0.0, bQs?.auto?.value ?: 0.0),
                                Triple("Teleop OPR", aQs?.dc?.value ?: 0.0, bQs?.dc?.value ?: 0.0),
                                Triple("Endgame OPR", aQs?.eg?.value ?: 0.0, bQs?.eg?.value ?: 0.0)
                            )
                        )
                    }
                }
            }

            item {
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
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyanElectric)
                                Spacer(Modifier.width(8.dp))
                                Text("Gemini Tactical Verdict", style = MaterialTheme.typography.titleMedium)
                            }
                            Button(
                                onClick = onRunVerdict,
                                enabled = verdictState !is UiState.Loading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyanElectric,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("run_gemini_compare_button")
                            ) {
                                Text(if (verdictState is UiState.Success) "Re-run" else "Analyze")
                            }
                        }

                        when (verdictState) {
                            UiState.Idle -> {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Tap Analyze to stream a head-to-head phase verdict and alliance synergy score.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            UiState.Loading -> {
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Streaming Gemini matchup breakdown...")
                                }
                            }
                            is UiState.Error -> {
                                Spacer(Modifier.height(10.dp))
                                ErrorTelemetryCard(message = verdictState.message, onRetry = onRunVerdict)
                            }
                            is UiState.Success -> {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = verdictState.data,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        } else if (teamAState is UiState.Idle && teamBState is UiState.Idle) {
            item {
                EmptyTelemetryState(
                    icon = Icons.Filled.CompareArrows,
                    title = "Compare any two FTC teams",
                    subtitle = "Enter two team numbers above or pick from your starred watchlist to compare OPR and run a Gemini matchup analysis."
                )
            }
        }
    }
}
