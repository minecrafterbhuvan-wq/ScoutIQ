package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.FtcEventDetail
import com.example.data.model.FtcTeamDetail
import com.example.data.model.GeminiAlliancePlan
import com.example.data.model.GeminiAllianceRecommendation
import com.example.data.model.GeminiPitPhotoAnalysis
import com.example.data.model.GeminiTeamReport
import com.example.data.model.ScoutChatMessage
import com.example.data.model.ScoutingNote
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiScoutService"
private const val DEFAULT_MODEL = "gemini-3.8-flash"
private const val TIMEOUT_MS = 60_000L

class GeminiScoutService {

    // Lazy initialization so Firebase.ai is only evaluated upon inference
    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_MODEL,
            systemInstruction = content {
                text(
                    "You are ScoutIQ, an elite FIRST Tech Challenge (FTC) robotics scouting strategist and data analyst. " +
                        "The current 2026-2027 FTC season is BIOBUZZ presented by RTX (Pollen & Nectar scoring into Gardens, Flowers, and Hives). " +
                        "Use the provided FTCScout telemetry (Total/Auto/Teleop/Endgame OPR, rankings, match results) and user pit/match notes " +
                        "to deliver concise, actionable, mathematically grounded FTC strategy insights. Never invent match scores not in the context."
                )
            }
        )
    }

    private val teamReportSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Punchy 1-sentence scouting summary of the team."),
            "playStyle" to Schema.string(description = "Primary robot archetype e.g. High-Cycle Specimen Scorer, Balanced All-Rounder, Auto Specialist."),
            "strengths" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 concrete strengths backed by OPR/match metrics."
            ),
            "watchouts" to Schema.array(
                items = Schema.string(),
                description = "1 to 3 tactical risks, bottlenecks, or consistency gaps."
            ),
            "idealPartnerProfile" to Schema.string(description = "What kind of alliance partner complements this team best."),
            "matchStrategyTip" to Schema.string(description = "Actionable tip when playing with or against this team."),
            "scoutingConfidence" to Schema.enumeration(
                values = listOf("High", "Medium", "Preliminary"),
                description = "Confidence level based on sample size of matches and notes."
            )
        )
    )

    private val teamReportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = teamReportSchema
            }
        )
    }

    private val alliancePlanSchema = Schema.obj(
        properties = mapOf(
            "eventSummary" to Schema.string(description = "2-sentence competitiveness & scoring meta overview of this event."),
            "firstPickTargets" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "tier" to Schema.string(description = "Label like First Pick #1"),
                        "teamNumber" to Schema.integer(description = "FTC team number"),
                        "reason" to Schema.string(description = "Why they fit as a 1st pick based on OPR & record")
                    )
                ),
                description = "Top 3 First Pick alliance targets."
            ),
            "secondPickSleepers" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "tier" to Schema.string(description = "Label like Sleeper Pick"),
                        "teamNumber" to Schema.integer(description = "FTC team number"),
                        "reason" to Schema.string(description = "Why this lower-seeded team has high auto/endgame or hidden value")
                    )
                ),
                description = "Top 2-3 Second Pick or sleeper recommendations."
            ),
            "eliminationStrategy" to Schema.string(description = "Playoff alliance strategy, auto lane coordination, and endgame priority.")
        )
    )

    private val alliancePlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = alliancePlanSchema
            }
        )
    }

    private val pitPhotoSchema = Schema.obj(
        properties = mapOf(
            "drivetrainGuess" to Schema.string(description = "Best guess: Mecanum, Swerve, Tank, Six-Wheel, or Unclear"),
            "detectedMechanisms" to Schema.array(
                items = Schema.string(),
                description = "Visible subsystems (e.g., Linear Slides, Active Roller Intake, Turret, Hang Hooks)."
            ),
            "engineeringStrengths" to Schema.array(
                items = Schema.string(),
                description = "2-3 visible build quality strengths."
            ),
            "potentialRisks" to Schema.array(
                items = Schema.string(),
                description = "1-3 visible mechanical or wiring risks to check in the pit."
            ),
            "suggestedPitNote" to Schema.string(description = "Concise 2-sentence pit scouting note ready to save.")
        )
    )

    private val pitPhotoModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = pitPhotoSchema
            }
        )
    }

    suspend fun analyzeTeam(
        team: FtcTeamDetail,
        notes: List<ScoutingNote>,
        season: Int
    ): Result<GeminiTeamReport> {
        return try {
            val s = team.summary
            val qs = s.quickStats
            val eventsSummary = team.events.take(6).joinToString("\n") { ev ->
                "- ${ev.eventName} (${ev.eventCode}): Rank #${ev.rank ?: "-"}, Record ${ev.wins}-${ev.losses}-${ev.ties}, " +
                    "OPR ${ev.totOpr?.let { "%.1f".format(it) } ?: "N/A"} " +
                    "(Auto ${ev.autoOpr?.let { "%.1f".format(it) } ?: "-"}, DC ${ev.dcOpr?.let { "%.1f".format(it) } ?: "-"}, EG ${ev.egOpr?.let { "%.1f".format(it) } ?: "-"})" +
                    if (ev.awards.isNotEmpty()) " Awards: ${ev.awards.joinToString()}" else ""
            }
            val notesSummary = if (notes.isEmpty()) {
                "No user pit/match notes yet."
            } else {
                notes.take(8).joinToString("\n") { n ->
                    "- [${n.scoutingType}] Drivetrain: ${n.drivetrain}, Rating: ${n.rating}/5, Auto: ${n.autoCapability ?: "N/A"} -> ${n.notes}"
                }
            }
            val prompt = """
                Analyze FTC Team #${s.number} (${s.name}) for Season $season.
                Location: ${s.locationDisplay.ifBlank { "Unknown" }}, Rookie Year: ${s.rookieYear ?: "Unknown"}.
                Season QuickStats:
                - Total OPR: ${qs?.tot?.value?.let { "%.1f (Rank #${qs.tot.rank})" } ?: "Unavailable"}
                - Auto OPR: ${qs?.auto?.value?.let { "%.1f (Rank #${qs.auto.rank})" } ?: "Unavailable"}
                - Driver-Controlled (Teleop) OPR: ${qs?.dc?.value?.let { "%.1f (Rank #${qs.dc.rank})" } ?: "Unavailable"}
                - Endgame OPR: ${qs?.eg?.value?.let { "%.1f (Rank #${qs.eg.rank})" } ?: "Unavailable"}
                - Events Played: ${team.events.size}, Recent Matches Recorded: ${team.matches.size}

                Event History:
                $eventsSummary

                Field Scouting Notes:
                $notesSummary

                Produce a crisp, data-backed FTC scouting dossier.
            """.trimIndent()

            val response = withTimeout(TIMEOUT_MS) {
                teamReportModel.generateContent(prompt)
            }
            val jsonStr = response.text
                ?: return Result.failure(IllegalStateException("Gemini returned an empty response."))
            val json = JSONObject(jsonStr)
            Result.success(
                GeminiTeamReport(
                    headline = json.optString("headline"),
                    playStyle = json.optString("playStyle"),
                    strengths = json.optJSONArray("strengths").toStringList(),
                    watchouts = json.optJSONArray("watchouts").toStringList(),
                    idealPartnerProfile = json.optString("idealPartnerProfile"),
                    matchStrategyTip = json.optString("matchStrategyTip"),
                    scoutingConfidence = json.optString("scoutingConfidence", "Medium")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "analyzeTeam timed out", e)
            Result.failure(IllegalStateException("Gemini analysis timed out after 60s. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "analyzeTeam failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateAllianceStrategy(
        event: FtcEventDetail,
        starredTeamNumbers: Set<Int>,
        notes: List<ScoutingNote>
    ): Result<GeminiAlliancePlan> {
        return try {
            val topTeams = event.teams.take(28).joinToString("\n") { t ->
                val star = if (t.teamNumber in starredTeamNumbers) " [STARRED]" else ""
                "- #${t.teamNumber} ${t.teamName}$star | Seed #${t.rank ?: "-"} (${t.recordDisplay}) | " +
                    "Tot OPR: ${t.totOpr?.let { "%.1f".format(it) } ?: "N/A"} " +
                    "(Auto ${t.autoOpr?.let { "%.1f".format(it) } ?: "-"}, DC ${t.dcOpr?.let { "%.1f".format(it) } ?: "-"}, EG ${t.egOpr?.let { "%.1f".format(it) } ?: "-"})"
            }
            val eventNotes = notes.filter { n -> event.teams.any { it.teamNumber.toLong() == n.teamNumber } }
                .take(10)
                .joinToString("\n") { "- #${it.teamNumber} (${it.drivetrain}, ${it.rating}/5): ${it.notes}" }

            val prompt = """
                Create an FTC Alliance Selection & Playoff Strategy Plan for event ${event.summary.name} (${event.summary.code}, Season ${event.summary.season}).
                Matches Recorded: ${event.matches.size}, Teams: ${event.teams.size}.

                Team Standings & OPR Telemetry:
                $topTeams

                Scouting Notes for Teams at Event:
                ${eventNotes.ifBlank { "No pit notes logged for teams at this event yet." }}

                Recommend top First Pick targets, high-upside Second Pick sleepers (look for strong Auto/Endgame OPR relative to seed), and playoff strategy.
            """.trimIndent()

            val response = withTimeout(TIMEOUT_MS) {
                alliancePlanModel.generateContent(prompt)
            }
            val jsonStr = response.text
                ?: return Result.failure(IllegalStateException("Gemini returned an empty response."))
            val json = JSONObject(jsonStr)

            fun parseRecs(key: String): List<GeminiAllianceRecommendation> {
                val arr = json.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    GeminiAllianceRecommendation(
                        tier = o.optString("tier", "Pick"),
                        teamNumber = o.optInt("teamNumber", 0),
                        reason = o.optString("reason", "")
                    )
                }
            }

            Result.success(
                GeminiAlliancePlan(
                    eventSummary = json.optString("eventSummary"),
                    firstPickTargets = parseRecs("firstPickTargets"),
                    secondPickSleepers = parseRecs("secondPickSleepers"),
                    eliminationStrategy = json.optString("eliminationStrategy")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "generateAllianceStrategy timed out", e)
            Result.failure(IllegalStateException("Alliance strategy timed out after 60s. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateAllianceStrategy failed", e)
            Result.failure(e)
        }
    }

    fun compareTeamsStream(
        teamA: FtcTeamDetail,
        teamB: FtcTeamDetail,
        season: Int
    ): Flow<String> = flow {
        val a = teamA.summary
        val b = teamB.summary
        val aQs = a.quickStats
        val bQs = b.quickStats

        val prompt = """
            Compare two FTC robotics teams head-to-head for Season $season:
            TEAM A: #${a.number} ${a.name} (${a.locationDisplay})
            - Tot OPR: ${aQs?.tot?.value?.let { "%.1f (#${aQs.tot.rank})" } ?: "N/A"}
            - Auto OPR: ${aQs?.auto?.value?.let { "%.1f" } ?: "N/A"}
            - Teleop/DC OPR: ${aQs?.dc?.value?.let { "%.1f" } ?: "N/A"}
            - Endgame OPR: ${aQs?.eg?.value?.let { "%.1f" } ?: "N/A"}
            - Events: ${teamA.events.size}

            TEAM B: #${b.number} ${b.name} (${b.locationDisplay})
            - Tot OPR: ${bQs?.tot?.value?.let { "%.1f (#${bQs.tot.rank})" } ?: "N/A"}
            - Auto OPR: ${bQs?.auto?.value?.let { "%.1f" } ?: "N/A"}
            - Teleop/DC OPR: ${bQs?.dc?.value?.let { "%.1f" } ?: "N/A"}
            - Endgame OPR: ${bQs?.eg?.value?.let { "%.1f" } ?: "N/A"}
            - Events: ${teamB.events.size}

            Provide:
            1. Head-to-Head Edge (Who wins a direct matchup and why by phase: Auto / Teleop / Endgame)
            2. Alliance Synergy Score (1-10) if they paired together as Alliance Captain + Partner
            3. Gameplan to Beat Either Team
            Keep formatting clean with crisp section headers and bullet points.
        """.trimIndent()

        val buffer = StringBuilder()
        withTimeout(TIMEOUT_MS) {
            chatModel.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    buffer.append(text)
                    emit(buffer.toString())
                }
            }
        }
        if (buffer.isBlank()) {
            throw IllegalStateException("Gemini returned an empty comparison.")
        }
    }

    suspend fun analyzeRobotPhoto(
        bitmap: Bitmap,
        teamHint: String
    ): Result<GeminiPitPhotoAnalysis> {
        return try {
            val response = withTimeout(TIMEOUT_MS) {
                pitPhotoModel.generateContent(
                    content {
                        image(bitmap)
                        text(
                            "Inspect this FIRST Tech Challenge (FTC) robot photo" +
                                (if (teamHint.isNotBlank()) " for Team $teamHint" else "") +
                                ". Identify the probable drivetrain, visible scoring/climbing mechanisms, engineering strengths, potential failure points, and draft a concise pit scouting note."
                        )
                    }
                )
            }
            val jsonStr = response.text
                ?: return Result.failure(IllegalStateException("Gemini returned an empty image analysis."))
            val json = JSONObject(jsonStr)
            Result.success(
                GeminiPitPhotoAnalysis(
                    drivetrainGuess = json.optString("drivetrainGuess", "Mecanum"),
                    detectedMechanisms = json.optJSONArray("detectedMechanisms").toStringList(),
                    engineeringStrengths = json.optJSONArray("engineeringStrengths").toStringList(),
                    potentialRisks = json.optJSONArray("potentialRisks").toStringList(),
                    suggestedPitNote = json.optString("suggestedPitNote", "")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "analyzeRobotPhoto timed out", e)
            Result.failure(IllegalStateException("Photo analysis timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "analyzeRobotPhoto failed", e)
            Result.failure(e)
        }
    }

    fun streamScoutCopilot(
        history: List<ScoutChatMessage>,
        userMessage: String,
        groundingContext: String,
        attachedBitmap: Bitmap? = null
    ): Flow<String> = flow {
        val chatHistory = history.takeLast(8).map { msg ->
            content(if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }
        val chat = chatModel.startChat(history = chatHistory)
        val promptContent = content {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(
                """
                [LIVE USER SCOUTING CONTEXT]
                $groundingContext

                [USER QUESTION]
                $userMessage
                """.trimIndent()
            )
        }
        val buffer = StringBuilder()
        withTimeout(TIMEOUT_MS) {
            chat.sendMessageStream(promptContent).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    buffer.append(text)
                    emit(buffer.toString())
                }
            }
        }
        if (buffer.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }
    }

    private fun org.json.JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { idx ->
            optString(idx, "").takeIf { it.isNotBlank() }
        }
    }
}
