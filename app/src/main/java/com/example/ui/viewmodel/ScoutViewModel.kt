package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiScoutService
import com.example.data.firestore.ScoutRepository
import com.example.data.ftcscout.FtcScoutClient
import com.example.data.model.FtcEventDetail
import com.example.data.model.FtcEventSummary
import com.example.data.model.FtcTeamDetail
import com.example.data.model.FtcTeamSummary
import com.example.data.model.GeminiAlliancePlan
import com.example.data.model.GeminiPitPhotoAnalysis
import com.example.data.model.GeminiTeamReport
import com.example.data.model.ScoutChatMessage
import com.example.data.model.ScoutingNote
import com.example.data.model.ScoutingType
import com.example.data.model.StarredTeam
import com.example.data.model.TrackedEvent
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class ScoutViewModel(
    private val repository: ScoutRepository,
    private val ftcScout: FtcScoutClient,
    private val geminiService: GeminiScoutService,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedSeason = MutableStateFlow(2026)
    val selectedSeason: StateFlow<Int> = _selectedSeason.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    // --- Firestore Real-Time User Data (Two-tier error unwrapping) ---

    val trackedEventsState: StateFlow<UiState<List<TrackedEvent>>> =
        repository.observeTrackedEvents(currentUserId)
            .map<List<TrackedEvent>, UiState<List<TrackedEvent>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError("tracked competitions", error)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val starredTeamsState: StateFlow<UiState<List<StarredTeam>>> =
        repository.observeStarredTeams(currentUserId)
            .map<List<StarredTeam>, UiState<List<StarredTeam>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError("starred teams", error)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val scoutingNotesState: StateFlow<UiState<List<ScoutingNote>>> =
        repository.observeScoutingNotes(currentUserId)
            .map<List<ScoutingNote>, UiState<List<ScoutingNote>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError("scouting notes", error)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    // --- FTCScout Live Competitions ---

    private val _eventSearchQuery = MutableStateFlow("")
    val eventSearchQuery: StateFlow<String> = _eventSearchQuery.asStateFlow()

    private val _eventsFeedState = MutableStateFlow<UiState<List<FtcEventSummary>>>(UiState.Loading)
    val eventsFeedState: StateFlow<UiState<List<FtcEventSummary>>> = _eventsFeedState.asStateFlow()

    private val _eventDetailState = MutableStateFlow<UiState<FtcEventDetail>>(UiState.Idle)
    val eventDetailState: StateFlow<UiState<FtcEventDetail>> = _eventDetailState.asStateFlow()

    private val _alliancePlanState = MutableStateFlow<UiState<GeminiAlliancePlan>>(UiState.Idle)
    val alliancePlanState: StateFlow<UiState<GeminiAlliancePlan>> = _alliancePlanState.asStateFlow()

    // --- FTCScout Live Teams ---

    private val _teamSearchQuery = MutableStateFlow("")
    val teamSearchQuery: StateFlow<String> = _teamSearchQuery.asStateFlow()

    private val _teamsSearchState = MutableStateFlow<UiState<List<FtcTeamSummary>>>(UiState.Loading)
    val teamsSearchState: StateFlow<UiState<List<FtcTeamSummary>>> = _teamsSearchState.asStateFlow()

    private val _teamDetailState = MutableStateFlow<UiState<FtcTeamDetail>>(UiState.Idle)
    val teamDetailState: StateFlow<UiState<FtcTeamDetail>> = _teamDetailState.asStateFlow()

    private val _teamReportState = MutableStateFlow<UiState<GeminiTeamReport>>(UiState.Idle)
    val teamReportState: StateFlow<UiState<GeminiTeamReport>> = _teamReportState.asStateFlow()

    // --- Head-to-Head Compare ---

    private val _compareTeamA = MutableStateFlow<UiState<FtcTeamDetail>>(UiState.Idle)
    val compareTeamA: StateFlow<UiState<FtcTeamDetail>> = _compareTeamA.asStateFlow()

    private val _compareTeamB = MutableStateFlow<UiState<FtcTeamDetail>>(UiState.Idle)
    val compareTeamB: StateFlow<UiState<FtcTeamDetail>> = _compareTeamB.asStateFlow()

    private val _compareVerdictState = MutableStateFlow<UiState<String>>(UiState.Idle)
    val compareVerdictState: StateFlow<UiState<String>> = _compareVerdictState.asStateFlow()

    private var compareJob: Job? = null

    // --- Robot Photo Vision Analysis ---

    private val _photoAnalysisState = MutableStateFlow<UiState<GeminiPitPhotoAnalysis>>(UiState.Idle)
    val photoAnalysisState: StateFlow<UiState<GeminiPitPhotoAnalysis>> = _photoAnalysisState.asStateFlow()

    // --- Gemini Copilot Chat ---

    private val _chatMessages = MutableStateFlow<List<ScoutChatMessage>>(
        listOf(
            ScoutChatMessage(
                id = "welcome",
                isUser = false,
                text = "Welcome to ScoutIQ Copilot. Ask me about FTC team synergies, event alliance picklists, OPR comparisons, or attach a robot photo for mechanical scouting."
            )
        )
    )
    val chatMessages: StateFlow<List<ScoutChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatStreaming = MutableStateFlow(false)
    val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private var eventsJob: Job? = null
    private var eventDebounceJob: Job? = null
    private var teamsJob: Job? = null
    private var teamDebounceJob: Job? = null
    private var chatJob: Job? = null
    private var eventDetailJob: Job? = null
    private var teamDetailJob: Job? = null

    private val cachedEventDetails = mutableMapOf<String, FtcEventDetail>()
    private val cachedTeamDetails = mutableMapOf<String, FtcTeamDetail>()

    init {
        refreshEvents()
        searchTeams("")
    }

    fun selectSeason(season: Int) {
        if (_selectedSeason.value == season) return
        _selectedSeason.value = season
        refreshEvents()
        searchTeams(_teamSearchQuery.value)
    }

    fun updateEventQuery(query: String) {
        _eventSearchQuery.value = query
        eventDebounceJob?.cancel()
        eventDebounceJob = viewModelScope.launch {
            delay(350L)
            refreshEvents()
        }
    }

    fun refreshEvents() {
        eventDebounceJob?.cancel()
        eventsJob?.cancel()
        eventsJob = viewModelScope.launch {
            _eventsFeedState.value = UiState.Loading
            val result = ftcScout.searchEvents(
                season = _selectedSeason.value,
                searchText = _eventSearchQuery.value,
                limit = 35
            )
            _eventsFeedState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load FTCScout events.") }
            )
        }
    }

    fun loadEventDetail(season: Int, eventCode: String, forceRefresh: Boolean = false) {
        val key = "${season}_$eventCode"
        val cached = cachedEventDetails[key]
        if (!forceRefresh && cached != null) {
            _eventDetailState.value = UiState.Success(cached)
            return
        }
        eventDetailJob?.cancel()
        eventDetailJob = viewModelScope.launch {
            if (cached == null) {
                _eventDetailState.value = UiState.Loading
            }
            _alliancePlanState.value = UiState.Idle
            val result = ftcScout.getEventDetail(season, eventCode)
            _eventDetailState.value = result.fold(
                onSuccess = {
                    cachedEventDetails[key] = it
                    UiState.Success(it)
                },
                onFailure = {
                    cached?.let { c -> UiState.Success(c) }
                        ?: UiState.Error(it.localizedMessage ?: "Failed to load event $eventCode.")
                }
            )
        }
    }

    fun updateTeamQuery(query: String) {
        _teamSearchQuery.value = query
        teamDebounceJob?.cancel()
        teamDebounceJob = viewModelScope.launch {
            delay(350L)
            searchTeams(query)
        }
    }

    fun searchTeams(query: String = _teamSearchQuery.value) {
        teamDebounceJob?.cancel()
        _teamSearchQuery.value = query
        teamsJob?.cancel()
        teamsJob = viewModelScope.launch {
            _teamsSearchState.value = UiState.Loading
            val result = ftcScout.searchTeams(
                season = _selectedSeason.value,
                queryText = query,
                limit = 25
            )
            _teamsSearchState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to search FTCScout teams.") }
            )
        }
    }

    fun loadTeamDetail(season: Int, teamNumber: Int, forceRefresh: Boolean = false) {
        val key = "${season}_$teamNumber"
        val cached = cachedTeamDetails[key]
        if (!forceRefresh && cached != null) {
            _teamDetailState.value = UiState.Success(cached)
            return
        }
        teamDetailJob?.cancel()
        teamDetailJob = viewModelScope.launch {
            if (cached == null) {
                _teamDetailState.value = UiState.Loading
            }
            _teamReportState.value = UiState.Idle
            val result = ftcScout.getTeamDetail(teamNumber, season)
            _teamDetailState.value = result.fold(
                onSuccess = {
                    cachedTeamDetails[key] = it
                    UiState.Success(it)
                },
                onFailure = {
                    cached?.let { c -> UiState.Success(c) }
                        ?: UiState.Error(it.localizedMessage ?: "Failed to load Team #$teamNumber.")
                }
            )
        }
    }

    // --- Firestore Track / Star / Note Actions ---

    fun toggleTrackEvent(event: FtcEventSummary, currentlyTracked: Boolean) {
        viewModelScope.launch {
            val result = if (currentlyTracked) {
                repository.untrackEvent(event.season, event.code)
            } else {
                repository.trackEvent(event)
            }
            result.fold(
                onSuccess = {
                    val msg = if (currentlyTracked) {
                        "Removed ${event.code} from tracked events"
                    } else {
                        "Tracking ${event.name}"
                    }
                    _snackbarEvents.tryEmit(msg)
                },
                onFailure = {
                    _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to update tracked event")
                }
            )
        }
    }

    fun toggleStarTeam(team: FtcTeamSummary, season: Int, currentlyStarred: Boolean) {
        viewModelScope.launch {
            val result = if (currentlyStarred) {
                repository.unstarTeam(team.number)
            } else {
                repository.starTeam(team, season)
            }
            result.fold(
                onSuccess = {
                    val msg = if (currentlyStarred) {
                        "Removed #${team.number} from watchlist"
                    } else {
                        "Starred Team #${team.number}"
                    }
                    _snackbarEvents.tryEmit(msg)
                },
                onFailure = {
                    _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to update watchlist")
                }
            )
        }
    }

    fun saveScoutingNote(
        existingNoteId: String?,
        teamNumber: Int,
        teamName: String,
        eventCode: String?,
        scoutingType: ScoutingType,
        drivetrain: String,
        autoCapability: String?,
        rating: Int,
        notes: String,
        tags: List<String>,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val result = if (existingNoteId != null) {
                repository.updateScoutingNote(
                    noteId = existingNoteId,
                    scoutingType = scoutingType,
                    drivetrain = drivetrain,
                    autoCapability = autoCapability,
                    rating = rating,
                    notes = notes,
                    tags = tags
                )
            } else {
                repository.addScoutingNote(
                    teamNumber = teamNumber,
                    teamName = teamName,
                    eventCode = eventCode,
                    scoutingType = scoutingType,
                    drivetrain = drivetrain,
                    autoCapability = autoCapability,
                    rating = rating,
                    notes = notes,
                    tags = tags
                ).map { }
            }
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Scouting note saved for #$teamNumber")
                    onSuccess()
                },
                onFailure = {
                    _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to save note")
                }
            )
        }
    }

    fun deleteScoutingNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteScoutingNote(noteId).fold(
                onSuccess = { _snackbarEvents.tryEmit("Scouting note deleted") },
                onFailure = { _snackbarEvents.tryEmit(it.localizedMessage ?: "Failed to delete note") }
            )
        }
    }

    // --- Gemini AI Capabilities ---

    fun analyzeCurrentTeam(teamDetail: FtcTeamDetail) {
        viewModelScope.launch {
            _teamReportState.value = UiState.Loading
            val allNotes = (scoutingNotesState.value as? UiState.Success)?.data.orEmpty()
            val teamNotes = allNotes.filter { it.teamNumber == teamDetail.summary.number.toLong() }
            val result = geminiService.analyzeTeam(teamDetail, teamNotes, _selectedSeason.value)
            _teamReportState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Gemini analysis failed.") }
            )
        }
    }

    fun generateEventAlliancePlan(eventDetail: FtcEventDetail) {
        viewModelScope.launch {
            _alliancePlanState.value = UiState.Loading
            val starred = (starredTeamsState.value as? UiState.Success)?.data
                ?.map { it.teamNumber.toInt() }?.toSet().orEmpty()
            val notes = (scoutingNotesState.value as? UiState.Success)?.data.orEmpty()
            val result = geminiService.generateAllianceStrategy(eventDetail, starred, notes)
            _alliancePlanState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Alliance plan generation failed.") }
            )
        }
    }

    fun loadCompareTeam(slot: Int, teamNumber: Int) {
        val season = _selectedSeason.value
        val key = "${season}_$teamNumber"
        val target = if (slot == 0) _compareTeamA else _compareTeamB
        cachedTeamDetails[key]?.let { cached ->
            target.value = UiState.Success(cached)
            _compareVerdictState.value = UiState.Idle
            return
        }
        viewModelScope.launch {
            target.value = UiState.Loading
            _compareVerdictState.value = UiState.Idle
            val res = ftcScout.getTeamDetail(teamNumber, season)
            target.value = res.fold(
                onSuccess = {
                    cachedTeamDetails[key] = it
                    UiState.Success(it)
                },
                onFailure = { UiState.Error(it.localizedMessage ?: "Team #$teamNumber not found.") }
            )
        }
    }

    fun swapCompareTeams() {
        val a = _compareTeamA.value
        val b = _compareTeamB.value
        _compareTeamA.value = b
        _compareTeamB.value = a
        _compareVerdictState.value = UiState.Idle
    }

    fun runGeminiComparison() {
        val teamA = (_compareTeamA.value as? UiState.Success)?.data ?: return
        val teamB = (_compareTeamB.value as? UiState.Success)?.data ?: return
        compareJob?.cancel()
        compareJob = viewModelScope.launch {
            _compareVerdictState.value = UiState.Loading
            try {
                geminiService.compareTeamsStream(teamA, teamB, _selectedSeason.value).collect { text ->
                    _compareVerdictState.value = UiState.Success(text)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Comparison timed out", e)
                _compareVerdictState.value = UiState.Error("Gemini comparison timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Comparison failed", e)
                _compareVerdictState.value = UiState.Error(e.localizedMessage ?: "Comparison failed.")
            }
        }
    }

    fun analyzeRobotPhoto(bitmap: Bitmap, teamHint: String) {
        viewModelScope.launch {
            _photoAnalysisState.value = UiState.Loading
            val res = geminiService.analyzeRobotPhoto(bitmap, teamHint)
            _photoAnalysisState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Photo analysis failed.") }
            )
        }
    }

    fun resetPhotoAnalysis() {
        _photoAnalysisState.value = UiState.Idle
    }

    fun cancelCopilotStream() {
        chatJob?.cancel()
        _isChatStreaming.value = false
        _chatMessages.value = _chatMessages.value
            .filterNot { it.isStreaming && it.text.isEmpty() }
            .map { if (it.isStreaming) it.copy(isStreaming = false) else it }
    }

    fun clearCopilotChat() {
        chatJob?.cancel()
        _isChatStreaming.value = false
        _chatError.value = null
        _chatMessages.value = listOf(
            ScoutChatMessage(
                id = "welcome",
                isUser = false,
                text = "Welcome to ScoutIQ Copilot. Ask me about FTC team synergies, BIOBUZZ alliance picklists, OPR comparisons, or attach a robot photo for mechanical scouting."
            )
        )
    }

    fun sendCopilotMessage(userPrompt: String, attachedBitmap: Bitmap? = null, attachedUri: String? = null) {
        val trimmed = userPrompt.trim()
        if (trimmed.isEmpty() && attachedBitmap == null) return
        val effectivePrompt = trimmed.ifEmpty { "Analyze this FTC robot photo and summarize its strengths and risks." }

        val userMsg = ScoutChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = effectivePrompt,
            attachedImageUri = attachedUri
        )
        val botId = UUID.randomUUID().toString()
        val historySnapshot = _chatMessages.value

        _chatError.value = null
        _chatMessages.value = historySnapshot + userMsg + ScoutChatMessage(
            id = botId,
            isUser = false,
            text = "",
            isStreaming = true
        )

        val contextSummary = buildGroundingContext()

        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            _isChatStreaming.value = true
            try {
                geminiService.streamScoutCopilot(
                    history = historySnapshot,
                    userMessage = effectivePrompt,
                    groundingContext = contextSummary,
                    attachedBitmap = attachedBitmap
                ).collect { accumulated ->
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == botId) msg.copy(text = accumulated, isStreaming = true) else msg
                    }
                }
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == botId) msg.copy(isStreaming = false) else msg
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Copilot timed out", e)
                _chatMessages.value = _chatMessages.value.filterNot { it.id == botId && it.text.isEmpty() }
                    .map { if (it.id == botId) it.copy(isStreaming = false) else it }
                _chatError.value = "Gemini Copilot timed out after 60s. Please retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Copilot failed", e)
                _chatMessages.value = _chatMessages.value.filterNot { it.id == botId && it.text.isEmpty() }
                    .map { if (it.id == botId) it.copy(isStreaming = false) else it }
                _chatError.value = e.localizedMessage ?: "Gemini Copilot request failed."
            } finally {
                _isChatStreaming.value = false
            }
        }
    }

    private fun buildGroundingContext(): String {
        val season = _selectedSeason.value
        val tracked = (trackedEventsState.value as? UiState.Success)?.data.orEmpty()
        val starred = (starredTeamsState.value as? UiState.Success)?.data.orEmpty()
        val notes = (scoutingNotesState.value as? UiState.Success)?.data.orEmpty()
        val activeEvent = (_eventDetailState.value as? UiState.Success)?.data
        val activeTeam = (_teamDetailState.value as? UiState.Success)?.data

        return buildString {
            appendLine("Active Season: $season")
            if (tracked.isNotEmpty()) {
                appendLine("Tracked Events:")
                tracked.take(5).forEach {
                    appendLine("- ${it.eventName} (${it.eventCode}, ${it.season}) ${it.location ?: ""}")
                }
            }
            if (starred.isNotEmpty()) {
                appendLine("Starred Watchlist Teams:")
                starred.take(10).forEach {
                    appendLine("- #${it.teamNumber} ${it.teamName}: TotOPR=${it.totOpr?.let { v -> "%.1f".format(v) } ?: "N/A"}, Auto=${it.autoOpr?.let { v -> "%.1f".format(v) } ?: "-"}, DC=${it.dcOpr?.let { v -> "%.1f".format(v) } ?: "-"}, EG=${it.egOpr?.let { v -> "%.1f".format(v) } ?: "-"}, Rank=#${it.totRank ?: "-"}")
                }
            }
            if (notes.isNotEmpty()) {
                appendLine("User Scouting Notes:")
                notes.take(8).forEach {
                    appendLine("- #${it.teamNumber} [${it.scoutingType}] ${it.drivetrain} (${it.rating}/5): ${it.notes.take(160)}")
                }
            }
            if (activeEvent != null) {
                appendLine("Currently Viewed Event: ${activeEvent.summary.name} (${activeEvent.summary.code}), ${activeEvent.teams.size} teams, top 5:")
                activeEvent.teams.take(5).forEach {
                    appendLine("  #${it.teamNumber} ${it.teamName} Seed ${it.rank ?: "-"} TotOPR=${it.totOpr?.let { v -> "%.1f".format(v) } ?: "-"}")
                }
            }
            if (activeTeam != null) {
                val s = activeTeam.summary
                appendLine("Currently Viewed Team: #${s.number} ${s.name}, TotOPR=${s.quickStats?.tot?.value?.let { "%.1f".format(it) } ?: "N/A"}")
            }
        }
    }

    private fun unwrapFirestoreError(label: String, error: Throwable): UiState.Error {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.w(TAG, "Error observing $label", root)
        return UiState.Error(root.localizedMessage ?: "Failed to load $label.")
    }

    private companion object {
        const val TAG = "ScoutViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
