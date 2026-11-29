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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FtcTeamSummary
import com.example.data.model.StarredTeam
import com.example.ui.components.EmptyTelemetryState
import com.example.ui.components.ErrorTelemetryCard
import com.example.ui.components.TeamCard
import com.example.ui.theme.FirstGold
import com.example.ui.viewmodel.UiState

@Composable
fun TeamsScreen(
    selectedSeason: Int,
    searchQuery: String,
    starredTeamsState: UiState<List<StarredTeam>>,
    teamsSearchState: UiState<List<FtcTeamSummary>>,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onTeamClick: (Int) -> Unit,
    onToggleStar: (FtcTeamSummary, Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val starredList = (starredTeamsState as? UiState.Success)?.data.orEmpty()
    val starredNumbers = starredList.map { it.teamNumber.toInt() }.toSet()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "TEAM DIRECTORY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Scout FTC Teams ($selectedSeason)",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Starred Watchlist
        if (starredList.isNotEmpty()) {
            item {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = FirstGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Watchlist (${starredList.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(starredList, key = { it.id }) { team ->
                            Card(
                                modifier = Modifier
                                    .width(184.dp)
                                    .clickable { onTeamClick(team.teamNumber.toInt()) }
                                    .testTag("starred_team_card_${team.teamNumber}"),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                border = BorderStroke(1.dp, FirstGold.copy(alpha = 0.45f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "#${team.teamNumber}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                        team.totOpr?.let { opr ->
                                            Text(
                                                text = "${"%.0f".format(opr)} OPR",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = FirstGold
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = team.teamName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!team.location.isNullOrBlank()) {
                                        Text(
                                            text = team.location,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Team Search Field
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Enter team # (e.g. 19460, 11115) or name...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            onQueryChange("")
                            onSearchSubmit()
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    keyboard?.hide()
                    onSearchSubmit()
                }),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("team_search_input")
            )
        }

        when (teamsSearchState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    ErrorTelemetryCard(
                        message = teamsSearchState.message,
                        onRetry = onSearchSubmit
                    )
                }
            }
            is UiState.Success -> {
                val teams = teamsSearchState.data
                if (teams.isEmpty()) {
                    item {
                        EmptyTelemetryState(
                            icon = Icons.Filled.Groups,
                            title = "No teams matched",
                            subtitle = "Search any official FTC team number or team name."
                        )
                    }
                } else {
                    items(teams, key = { it.number }) { team ->
                        val isStarred = team.number in starredNumbers
                        TeamCard(
                            team = team,
                            isStarred = isStarred,
                            onClick = { onTeamClick(team.number) },
                            onToggleStar = { onToggleStar(team, selectedSeason, isStarred) }
                        )
                    }
                }
            }
            UiState.Idle -> Unit
        }
    }
}
