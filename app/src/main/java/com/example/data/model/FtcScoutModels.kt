package com.example.data.model

data class FtcSeasonOption(
    val year: Int,
    val name: String
)

val FTC_SEASONS = listOf(
    FtcSeasonOption(2026, "BIOBUZZ (2026-27)"),
    FtcSeasonOption(2025, "DECODE (2025-26)"),
    FtcSeasonOption(2024, "INTO THE DEEP (2024-25)"),
    FtcSeasonOption(2023, "CENTERSTAGE (2023-24)"),
    FtcSeasonOption(2022, "POWERPLAY (2022-23)")
)

data class StatValue(
    val value: Double,
    val rank: Int
)

data class QuickStats(
    val season: Int,
    val tot: StatValue?,
    val auto: StatValue?,
    val dc: StatValue?,
    val eg: StatValue?,
    val count: Int = 0
)

data class FtcTeamSummary(
    val number: Int,
    val name: String,
    val city: String? = null,
    val state: String? = null,
    val country: String? = null,
    val rookieYear: Int? = null,
    val schoolName: String? = null,
    val quickStats: QuickStats? = null
) {
    val locationDisplay: String
        get() = listOfNotNull(
            city?.takeIf { it.isNotBlank() },
            state?.takeIf { it.isNotBlank() },
            country?.takeIf { it.isNotBlank() }
        ).joinToString(", ")
}

data class FtcEventSummary(
    val season: Int,
    val code: String,
    val name: String,
    val type: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val city: String? = null,
    val state: String? = null,
    val country: String? = null,
    val venue: String? = null,
    val ongoing: Boolean = false,
    val started: Boolean = false,
    val finished: Boolean = false,
    val hasMatches: Boolean = false,
    val regionCode: String? = null
) {
    val locationDisplay: String
        get() = listOfNotNull(
            city?.takeIf { it.isNotBlank() },
            state?.takeIf { it.isNotBlank() },
            country?.takeIf { it.isNotBlank() }
        ).joinToString(", ")

    val statusLabel: String
        get() = when {
            ongoing -> "LIVE NOW"
            finished -> "COMPLETED"
            started -> "IN PROGRESS"
            else -> "UPCOMING"
        }
}

data class EventTeamStat(
    val teamNumber: Int,
    val teamName: String,
    val rank: Int?,
    val wins: Int,
    val losses: Int,
    val ties: Int,
    val rp: Double?,
    val tbp: Double?,
    val matchesPlayed: Int,
    val totOpr: Double?,
    val autoOpr: Double?,
    val dcOpr: Double?,
    val egOpr: Double?
) {
    val recordDisplay: String get() = "$wins-$losses-$ties"
}

data class FtcMatch(
    val id: Int,
    val matchNum: Int,
    val description: String,
    val tournamentLevel: String,
    val hasBeenPlayed: Boolean,
    val scheduledStartTime: String? = null,
    val redTeams: List<Int>,
    val blueTeams: List<Int>,
    val redScore: Int? = null,
    val blueScore: Int? = null,
    val redAuto: Int? = null,
    val redDc: Int? = null,
    val redEg: Int? = null,
    val blueAuto: Int? = null,
    val blueDc: Int? = null,
    val blueEg: Int? = null,
    val redPenalty: Int? = null,
    val bluePenalty: Int? = null
) {
    val winnerSide: String
        get() {
            val r = redScore ?: return ""
            val b = blueScore ?: return ""
            return when {
                r > b -> "RED"
                b > r -> "BLUE"
                else -> "TIE"
            }
        }
}

data class FtcAward(
    val type: String,
    val name: String,
    val teamNumber: Int,
    val teamName: String,
    val placement: Int? = null
)

data class FtcEventDetail(
    val summary: FtcEventSummary,
    val teams: List<EventTeamStat>,
    val matches: List<FtcMatch>,
    val awards: List<FtcAward>
)

data class TeamEventParticipation(
    val season: Int,
    val eventCode: String,
    val eventName: String,
    val startDate: String,
    val location: String,
    val rank: Int?,
    val wins: Int,
    val losses: Int,
    val ties: Int,
    val totOpr: Double?,
    val autoOpr: Double?,
    val dcOpr: Double?,
    val egOpr: Double?,
    val awards: List<String> = emptyList()
)

data class FtcTeamDetail(
    val summary: FtcTeamSummary,
    val events: List<TeamEventParticipation>,
    val matches: List<FtcMatch>
)

// Structured Gemini AI Response Models
data class GeminiTeamReport(
    val headline: String,
    val playStyle: String,
    val strengths: List<String>,
    val watchouts: List<String>,
    val idealPartnerProfile: String,
    val matchStrategyTip: String,
    val scoutingConfidence: String
)

data class GeminiAllianceRecommendation(
    val tier: String,
    val teamNumber: Int,
    val reason: String
)

data class GeminiAlliancePlan(
    val eventSummary: String,
    val firstPickTargets: List<GeminiAllianceRecommendation>,
    val secondPickSleepers: List<GeminiAllianceRecommendation>,
    val eliminationStrategy: String
)

data class GeminiPitPhotoAnalysis(
    val drivetrainGuess: String,
    val detectedMechanisms: List<String>,
    val engineeringStrengths: List<String>,
    val potentialRisks: List<String>,
    val suggestedPitNote: String
)

data class ScoutChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val attachedImageUri: String? = null,
    val isStreaming: Boolean = false
)
