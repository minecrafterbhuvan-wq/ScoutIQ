package com.example.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.ai.GeminiScoutService
import com.example.data.firestore.ScoutRepository
import com.example.data.ftcscout.FtcScoutClient
import com.example.data.model.FtcEventSummary
import com.example.firebase.signOutUser
import com.example.ui.screens.AiCopilotScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CompareScreen
import com.example.ui.screens.CompetitionsScreen
import com.example.ui.screens.EventDetailScreen
import com.example.ui.screens.ScoutingNotesScreen
import com.example.ui.screens.TeamDetailScreen
import com.example.ui.screens.TeamsScreen
import com.example.ui.theme.CyanElectric
import com.example.ui.viewmodel.ScoutViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_EVENTS = "events"
const val ROUTE_TEAMS = "teams"
const val ROUTE_COMPARE = "compare"
const val ROUTE_NOTES = "notes"
const val ROUTE_COPILOT = "copilot"
const val ROUTE_EVENT_DETAIL = "event_detail/{season}/{eventCode}"
const val ROUTE_TEAM_DETAIL = "team_detail/{season}/{teamNumber}"

private data class TopTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TOP_TABS = listOf(
    TopTab(ROUTE_EVENTS, R.string.nav_events, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
    TopTab(ROUTE_TEAMS, R.string.nav_teams, Icons.Filled.Groups, Icons.Outlined.Groups),
    TopTab(ROUTE_COMPARE, R.string.nav_compare, Icons.Filled.CompareArrows, Icons.Outlined.CompareArrows),
    TopTab(ROUTE_NOTES, R.string.nav_notes, Icons.Filled.NoteAlt, Icons.Outlined.NoteAlt),
    TopTab(ROUTE_COPILOT, R.string.nav_copilot, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)
)

@Composable
fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedShell(
                currentUserId = user.uid,
                userEmail = user.email,
                userName = user.displayName
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userEmail: String?,
    userName: String?
) {
    val viewModel: ScoutViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ScoutViewModel(
                    repository = ScoutRepository(db),
                    ftcScout = FtcScoutClient(),
                    geminiService = GeminiScoutService(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_EVENTS
    val isTopLevelRoute = TOP_TABS.any { it.route == currentRoute }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    var showAccountDialog by remember { mutableStateOf(false) }

    var prefillNoteTeamNumber by remember { mutableStateOf<Int?>(null) }
    var prefillNoteTeamName by remember { mutableStateOf<String?>(null) }

    val selectedSeason by viewModel.selectedSeason.collectAsStateWithLifecycle()
    val trackedEventsState by viewModel.trackedEventsState.collectAsStateWithLifecycle()
    val starredTeamsState by viewModel.starredTeamsState.collectAsStateWithLifecycle()
    val scoutingNotesState by viewModel.scoutingNotesState.collectAsStateWithLifecycle()
    val eventSearchQuery by viewModel.eventSearchQuery.collectAsStateWithLifecycle()
    val eventsFeedState by viewModel.eventsFeedState.collectAsStateWithLifecycle()
    val eventDetailState by viewModel.eventDetailState.collectAsStateWithLifecycle()
    val alliancePlanState by viewModel.alliancePlanState.collectAsStateWithLifecycle()
    val teamSearchQuery by viewModel.teamSearchQuery.collectAsStateWithLifecycle()
    val teamsSearchState by viewModel.teamsSearchState.collectAsStateWithLifecycle()
    val teamDetailState by viewModel.teamDetailState.collectAsStateWithLifecycle()
    val teamReportState by viewModel.teamReportState.collectAsStateWithLifecycle()
    val compareTeamA by viewModel.compareTeamA.collectAsStateWithLifecycle()
    val compareTeamB by viewModel.compareTeamB.collectAsStateWithLifecycle()
    val compareVerdictState by viewModel.compareVerdictState.collectAsStateWithLifecycle()
    val photoAnalysisState by viewModel.photoAnalysisState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isChatStreaming by viewModel.isChatStreaming.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val trackedEventsList = (trackedEventsState as? UiState.Success)?.data.orEmpty()
    val starredTeamsList = (starredTeamsState as? UiState.Success)?.data.orEmpty()
    val notesList = (scoutingNotesState as? UiState.Success)?.data.orEmpty()
    val trackedEventKeys = trackedEventsList.map { "${it.season}_${it.eventCode}" }.toSet()
    val starredTeamNumbers = starredTeamsList.map { it.teamNumber.toInt() }.toSet()

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openEventDetail(season: Int, code: String) {
        viewModel.loadEventDetail(season, code)
        navController.navigate("event_detail/$season/$code")
    }

    fun openTeamDetail(season: Int, number: Int) {
        viewModel.loadTeamDetail(season, number)
        navController.navigate("team_detail/$season/$number")
    }

    fun askCopilot(prompt: String) {
        navigateTopTab(ROUTE_COPILOT)
        viewModel.sendCopilotMessage(prompt)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (isTopLevelRoute) {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = CyanElectric.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "$selectedSeason",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanElectric,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showAccountDialog = true },
                                modifier = Modifier.testTag("account_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountCircle,
                                    contentDescription = "Account and sign out"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            },
            bottomBar = {
                if (!useRail && isTopLevelRoute) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        TOP_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && isTopLevelRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TOP_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_EVENTS,
                        enterTransition = { fadeIn(animationSpec = tween(180)) },
                        exitTransition = { fadeOut(animationSpec = tween(140)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(180)) },
                        popExitTransition = { fadeOut(animationSpec = tween(140)) }
                    ) {
                        composable(ROUTE_EVENTS) {
                            CompetitionsScreen(
                                selectedSeason = selectedSeason,
                                searchQuery = eventSearchQuery,
                                trackedEventsState = trackedEventsState,
                                eventsFeedState = eventsFeedState,
                                onSelectSeason = viewModel::selectSeason,
                                onQueryChange = viewModel::updateEventQuery,
                                onSearchSubmit = viewModel::refreshEvents,
                                onRefresh = viewModel::refreshEvents,
                                onEventClick = { s, c -> openEventDetail(s, c) },
                                onToggleTrack = viewModel::toggleTrackEvent,
                                onUntrackSaved = { tracked ->
                                    viewModel.toggleTrackEvent(
                                        FtcEventSummary(
                                            season = tracked.season.toInt(),
                                            code = tracked.eventCode,
                                            name = tracked.eventName
                                        ),
                                        currentlyTracked = true
                                    )
                                }
                            )
                        }

                        composable(ROUTE_TEAMS) {
                            TeamsScreen(
                                selectedSeason = selectedSeason,
                                searchQuery = teamSearchQuery,
                                starredTeamsState = starredTeamsState,
                                teamsSearchState = teamsSearchState,
                                onQueryChange = viewModel::updateTeamQuery,
                                onSearchSubmit = { viewModel.searchTeams() },
                                onTeamClick = { num -> openTeamDetail(selectedSeason, num) },
                                onToggleStar = viewModel::toggleStarTeam
                            )
                        }

                        composable(ROUTE_COMPARE) {
                            CompareScreen(
                                selectedSeason = selectedSeason,
                                starredTeams = starredTeamsList,
                                teamAState = compareTeamA,
                                teamBState = compareTeamB,
                                verdictState = compareVerdictState,
                                onLoadTeam = viewModel::loadCompareTeam,
                                onSwapTeams = viewModel::swapCompareTeams,
                                onRunVerdict = viewModel::runGeminiComparison
                            )
                        }

                        composable(ROUTE_NOTES) {
                            ScoutingNotesScreen(
                                notesState = scoutingNotesState,
                                photoAnalysisState = photoAnalysisState,
                                prefillTeamNumber = prefillNoteTeamNumber,
                                prefillTeamName = prefillNoteTeamName,
                                onClearPrefill = {
                                    prefillNoteTeamNumber = null
                                    prefillNoteTeamName = null
                                },
                                onSaveNote = viewModel::saveScoutingNote,
                                onDeleteNote = viewModel::deleteScoutingNote,
                                onAnalyzePhoto = viewModel::analyzeRobotPhoto,
                                onResetPhotoAnalysis = viewModel::resetPhotoAnalysis,
                                onTeamClick = { num -> openTeamDetail(selectedSeason, num) }
                            )
                        }

                        composable(ROUTE_COPILOT) {
                            AiCopilotScreen(
                                messages = chatMessages,
                                isStreaming = isChatStreaming,
                                chatError = chatError,
                                trackedEventCount = trackedEventsList.size,
                                starredTeamCount = starredTeamsList.size,
                                noteCount = notesList.size,
                                onSendMessage = viewModel::sendCopilotMessage,
                                onCancelStream = viewModel::cancelCopilotStream,
                                onClearChat = viewModel::clearCopilotChat
                            )
                        }

                        composable(
                            route = ROUTE_EVENT_DETAIL,
                            arguments = listOf(
                                navArgument("season") { type = NavType.IntType },
                                navArgument("eventCode") { type = NavType.StringType }
                            )
                        ) { entry ->
                            val s = entry.arguments?.getInt("season") ?: selectedSeason
                            val code = entry.arguments?.getString("eventCode").orEmpty()
                            EventDetailScreen(
                                season = s,
                                eventCode = code,
                                eventDetailState = eventDetailState,
                                alliancePlanState = alliancePlanState,
                                isTracked = "${s}_$code" in trackedEventKeys,
                                starredTeamNumbers = starredTeamNumbers,
                                onBack = { navController.popBackStack() },
                                onRetry = { viewModel.loadEventDetail(s, code, forceRefresh = true) },
                                onToggleTrack = viewModel::toggleTrackEvent,
                                onTeamClick = { num -> openTeamDetail(s, num) },
                                onToggleStarTeam = viewModel::toggleStarTeam,
                                onGenerateAlliancePlan = viewModel::generateEventAlliancePlan,
                                onAskCopilot = ::askCopilot
                            )
                        }

                        composable(
                            route = ROUTE_TEAM_DETAIL,
                            arguments = listOf(
                                navArgument("season") { type = NavType.IntType },
                                navArgument("teamNumber") { type = NavType.IntType }
                            )
                        ) { entry ->
                            val s = entry.arguments?.getInt("season") ?: selectedSeason
                            val num = entry.arguments?.getInt("teamNumber") ?: 0
                            TeamDetailScreen(
                                teamNumber = num,
                                season = s,
                                teamDetailState = teamDetailState,
                                teamReportState = teamReportState,
                                teamNotes = notesList.filter { it.teamNumber == num.toLong() },
                                isStarred = num in starredTeamNumbers,
                                onBack = { navController.popBackStack() },
                                onRetry = { viewModel.loadTeamDetail(s, num, forceRefresh = true) },
                                onToggleStar = viewModel::toggleStarTeam,
                                onAnalyzeWithGemini = viewModel::analyzeCurrentTeam,
                                onCompareTeam = { targetNum ->
                                    viewModel.loadCompareTeam(0, targetNum)
                                    navigateTopTab(ROUTE_COMPARE)
                                },
                                onOpenEvent = { evSeason, evCode -> openEventDetail(evSeason, evCode) },
                                onOpenTeam = { otherNum -> openTeamDetail(s, otherNum) },
                                onAddNoteForTeam = { tNum, tName ->
                                    prefillNoteTeamNumber = tNum
                                    prefillNoteTeamName = tName
                                    navigateTopTab(ROUTE_NOTES)
                                },
                                onAskCopilot = ::askCopilot
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAccountDialog) {
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text("ScoutIQ Account") },
            text = {
                Column {
                    Text(
                        text = userName?.takeIf { it.isNotBlank() } ?: "Signed-in Scout",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccountDialog = false
                        signOutUser(credentialManager, scope)
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
