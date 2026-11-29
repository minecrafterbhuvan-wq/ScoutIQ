package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FTC_SEASONS
import com.example.data.model.FtcEventSummary
import com.example.data.model.TrackedEvent
import com.example.ui.components.EmptyTelemetryState
import com.example.ui.components.ErrorTelemetryCard
import com.example.ui.components.EventCard
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.FirstGold
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompetitionsScreen(
    selectedSeason: Int,
    searchQuery: String,
    trackedEventsState: UiState<List<TrackedEvent>>,
    eventsFeedState: UiState<List<FtcEventSummary>>,
    onSelectSeason: (Int) -> Unit,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onRefresh: () -> Unit,
    onEventClick: (Int, String) -> Unit,
    onToggleTrack: (FtcEventSummary, Boolean) -> Unit,
    onUntrackSaved: (TrackedEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val trackedList = (trackedEventsState as? UiState.Success)?.data.orEmpty()
    val trackedKeys = trackedList.map { "${it.season}_${it.eventCode}" }.toSet()
    var liveOnly by remember { mutableStateOf(false) }
    val activeSeasonName = FTC_SEASONS.firstOrNull { it.year == selectedSeason }?.name ?: "$selectedSeason"

    PullToRefreshBox(
        isRefreshing = eventsFeedState is UiState.Loading,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        // Hero Telemetry Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_arena_banner),
                    contentDescription = "FTC Competition Arena Telemetry",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xE60B0F17), Color(0x880B0F17))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "COMPETITION RADAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanElectric
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Track FTC Events Live",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "$activeSeasonName live schedules, OPR & Gemini plans",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }
        }

        // Season Selector Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FTC_SEASONS.forEach { season ->
                    val active = season.year == selectedSeason
                    FilterChip(
                        selected = active,
                        onClick = { onSelectSeason(season.year) },
                        label = { Text(season.name, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("season_chip_${season.year}")
                    )
                }
            }
        }

        // Tracked Competitions Strip
        if (trackedList.isNotEmpty()) {
            item {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bookmark,
                            contentDescription = null,
                            tint = FirstGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Tracked Competitions (${trackedList.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(trackedList, key = { it.id }) { tracked ->
                            Card(
                                modifier = Modifier
                                    .width(230.dp)
                                    .clickable {
                                        onEventClick(tracked.season.toInt(), tracked.eventCode)
                                    }
                                    .testTag("tracked_event_card_${tracked.eventCode}"),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                ),
                                border = BorderStroke(1.dp, FirstGold.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = FirstGold.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "${tracked.season} • ${tracked.eventCode}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = FirstGold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onUntrackSaved(tracked) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Remove tracked event",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = tracked.eventName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!tracked.location.isNullOrBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = tracked.location,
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

        // Event Search Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search event name, region, or code...") },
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
                        .weight(1f)
                        .testTag("event_search_input")
                )
                IconButton(
                    onClick = {
                        keyboard?.hide()
                        onRefresh()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_events_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh FTCScout events",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Events Feed
        when (eventsFeedState) {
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
                        message = eventsFeedState.message,
                        onRetry = onRefresh
                    )
                }
            }
            is UiState.Success -> {
                val allEvents = eventsFeedState.data
                val liveCount = allEvents.count { it.ongoing || (it.started && !it.finished) }
                val events = if (liveOnly) {
                    allEvents.filter { it.ongoing || (it.started && !it.finished) }
                } else {
                    allEvents
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !liveOnly,
                            onClick = { liveOnly = false },
                            label = { Text("All Events (${allEvents.size})") },
                            modifier = Modifier.testTag("filter_all_events_chip")
                        )
                        FilterChip(
                            selected = liveOnly,
                            onClick = { liveOnly = true },
                            label = { Text("Live Now ($liveCount)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldLive.copy(alpha = 0.22f),
                                selectedLabelColor = EmeraldLive
                            ),
                            modifier = Modifier.testTag("filter_live_events_chip")
                        )
                    }
                }
                if (events.isEmpty()) {
                    item {
                        EmptyTelemetryState(
                            icon = Icons.Filled.EmojiEvents,
                            title = if (liveOnly) "No live competitions right now" else "No competitions found",
                            subtitle = if (liveOnly) {
                                "Switch to All Events or tap refresh to check for newly started $activeSeasonName tournaments."
                            } else {
                                "Try another search term or switch the FTC season above."
                            }
                        )
                    }
                } else {
                    item {
                        Text(
                            text = if (liveOnly) "Live $activeSeasonName Events (${events.size})"
                            else "FTCScout Events (${events.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    items(events, key = { "${it.season}_${it.code}" }) { event ->
                        val isTracked = "${event.season}_${event.code}" in trackedKeys
                        EventCard(
                            event = event,
                            isTracked = isTracked,
                            onClick = { onEventClick(event.season, event.code) },
                            onToggleTrack = { onToggleTrack(event, isTracked) }
                        )
                    }
                }
            }
            UiState.Idle -> Unit
        }
    }
    }
}
