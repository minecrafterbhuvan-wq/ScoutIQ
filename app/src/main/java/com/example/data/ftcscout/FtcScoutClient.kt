package com.example.data.ftcscout

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.EventTeamStat
import com.example.data.model.FtcAward
import com.example.data.model.FtcEventDetail
import com.example.data.model.FtcEventSummary
import com.example.data.model.FtcMatch
import com.example.data.model.FtcTeamDetail
import com.example.data.model.FtcTeamSummary
import com.example.data.model.QuickStats
import com.example.data.model.StatValue
import com.example.data.model.TeamEventParticipation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "FtcScoutClient"
private const val GRAPHQL_URL = "https://api.ftcscout.org/graphql"
private const val REST_BASE = "https://api.ftcscout.org/rest/v1"

class FtcScoutClient {

    private val client: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(18, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(18, TimeUnit.SECONDS)
        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logging)
        }
        builder.build()
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun searchEvents(
        season: Int,
        searchText: String = "",
        limit: Int = 30
    ): Result<List<FtcEventSummary>> = withContext(Dispatchers.IO) {
        try {
            // Try GraphQL first
            val gqlResult = runCatching {
                val query = """
                    query EventsSearch(${'$'}season: Int!, ${'$'}searchText: String, ${'$'}limit: Int) {
                      eventsSearch(season: ${'$'}season, searchText: ${'$'}searchText, limit: ${'$'}limit) {
                        season
                        code
                        name
                        type
                        start
                        end
                        ongoing
                        started
                        finished
                        hasMatches
                        regionCode
                        location {
                          venue
                          city
                          state
                          country
                        }
                      }
                    }
                """.trimIndent()
                val vars = JSONObject().apply {
                    put("season", season)
                    if (searchText.isNotBlank()) put("searchText", searchText.trim())
                    put("limit", limit)
                }
                val data = executeGraphQl(query, vars)
                val arr = data.optJSONArray("eventsSearch") ?: JSONArray()
                parseEventArray(arr, season)
            }
            if (gqlResult.isSuccess) {
                return@withContext Result.success(sortEvents(gqlResult.getOrThrow()))
            }
            Log.w(TAG, "GraphQL eventsSearch fallback to REST", gqlResult.exceptionOrNull())

            // REST v1 fallback
            val urlBuilder = "$REST_BASE/events/search".toHttpUrl().newBuilder()
                .addQueryParameter("season", season.toString())
                .addQueryParameter("limit", limit.toString())
            if (searchText.isNotBlank()) {
                urlBuilder.addQueryParameter("searchText", searchText.trim())
            }
            val arr = JSONArray(executeGet(urlBuilder.build().toString()))
            Result.success(sortEvents(parseEventArray(arr, season)))
        } catch (e: Exception) {
            Log.e(TAG, "searchEvents failed", e)
            Result.failure(e)
        }
    }

    suspend fun getEventDetail(season: Int, code: String): Result<FtcEventDetail> =
        withContext(Dispatchers.IO) {
            try {
                val gqlResult = runCatching {
                    val query = """
                        query EventDetail(${'$'}season: Int!, ${'$'}code: String!) {
                          eventByCode(season: ${'$'}season, code: ${'$'}code) {
                            season
                            code
                            name
                            type
                            start
                            end
                            ongoing
                            started
                            finished
                            hasMatches
                            regionCode
                            location {
                              venue
                              city
                              state
                              country
                            }
                            teams {
                              teamNumber
                              team {
                                number
                                name
                              }
                              stats {
                                ... on TeamEventStats2025 {
                                  rank
                                  wins
                                  losses
                                  ties
                                  rp
                                  tb1
                                  matchesPlayed
                                  opr {
                                    totPointsNp
                                    autoPoints
                                    dcPoints
                                    egPoints
                                  }
                                }
                                ... on TeamEventStats2024 {
                                  rank
                                  wins
                                  losses
                                  ties
                                  rp
                                  tb1
                                  matchesPlayed
                                  opr {
                                    totPointsNp
                                    autoPoints
                                    dcPoints
                                    egPoints
                                  }
                                }
                                ... on TeamEventStats2023 {
                                  rank
                                  wins
                                  losses
                                  ties
                                  rp
                                  tb1
                                  matchesPlayed
                                  opr {
                                    totPointsNp
                                    autoPoints
                                    dcPoints
                                    egPoints
                                  }
                                }
                                ... on TeamEventStats2022 {
                                  rank
                                  wins
                                  losses
                                  ties
                                  rp
                                  tb1
                                  matchesPlayed
                                  opr {
                                    totPointsNp
                                    autoPoints
                                    dcPoints
                                    egPoints
                                  }
                                }
                              }
                            }
                            matches {
                              id
                              matchNum
                              description
                              tournamentLevel
                              hasBeenPlayed
                              scheduledStartTime
                              teams {
                                alliance
                                teamNumber
                              }
                              scores {
                                ... on MatchScores2025 {
                                  red { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                  blue { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                }
                                ... on MatchScores2024 {
                                  red { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                  blue { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                }
                                ... on MatchScores2023 {
                                  red { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                  blue { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                }
                                ... on MatchScores2022 {
                                  red { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                  blue { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                }
                              }
                            }
                            awards {
                              type
                              teamNumber
                              placement
                              team {
                                name
                              }
                            }
                          }
                        }
                    """.trimIndent()
                    val vars = JSONObject().apply {
                        put("season", season)
                        put("code", code)
                    }
                    val data = executeGraphQl(query, vars)
                    val ev = data.optJSONObject("eventByCode")
                        ?: throw IllegalStateException("Event $code not found for season $season.")
                    parseEventDetail(ev, season)
                }
                if (gqlResult.isSuccess) return@withContext gqlResult
                Log.w(TAG, "GraphQL eventByCode fallback to REST", gqlResult.exceptionOrNull())

                // REST fallback
                val eventJson = JSONObject(executeGet("$REST_BASE/events/$season/$code"))
                val summary = parseEventSummary(eventJson, season)
                val teamsArr = runCatching {
                    JSONArray(executeGet("$REST_BASE/events/$season/$code/teams"))
                }.getOrDefault(JSONArray())
                val matchesArr = runCatching {
                    JSONArray(executeGet("$REST_BASE/events/$season/$code/matches"))
                }.getOrDefault(JSONArray())
                val awardsArr = runCatching {
                    JSONArray(executeGet("$REST_BASE/events/$season/$code/awards"))
                }.getOrDefault(JSONArray())

                Result.success(
                    FtcEventDetail(
                        summary = summary,
                        teams = parseEventTeams(teamsArr),
                        matches = parseMatches(matchesArr),
                        awards = parseAwards(awardsArr)
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "getEventDetail failed", e)
                Result.failure(e)
            }
        }

    suspend fun searchTeams(
        season: Int,
        queryText: String,
        limit: Int = 25
    ): Result<List<FtcTeamSummary>> = withContext(Dispatchers.IO) {
        try {
            val trimmed = queryText.trim()
            val numericTeam = trimmed.toIntOrNull()

            // If user typed an exact team number, prioritize teamByNumber + search
            val results = mutableListOf<FtcTeamSummary>()
            if (numericTeam != null && numericTeam > 0) {
                getTeamSummary(numericTeam, season).getOrNull()?.let { results.add(it) }
            }

            val gqlSearch = runCatching {
                val query = """
                    query TeamsSearch(${'$'}searchText: String, ${'$'}limit: Int, ${'$'}season: Int!) {
                      teamsSearch(searchText: ${'$'}searchText, limit: ${'$'}limit) {
                        number
                        name
                        schoolName
                        rookieYear
                        location {
                          city
                          state
                          country
                        }
                        quickStats(season: ${'$'}season) {
                          season
                          count
                          tot { value rank }
                          auto { value rank }
                          dc { value rank }
                          eg { value rank }
                        }
                      }
                    }
                """.trimIndent()
                val vars = JSONObject().apply {
                    if (trimmed.isNotEmpty()) put("searchText", trimmed)
                    put("limit", limit)
                    put("season", season)
                }
                val data = executeGraphQl(query, vars)
                val arr = data.optJSONArray("teamsSearch") ?: JSONArray()
                parseTeamSummaryArray(arr, season)
            }

            val searched = if (gqlSearch.isSuccess) {
                gqlSearch.getOrThrow()
            } else {
                Log.w(TAG, "GraphQL teamsSearch fallback to REST", gqlSearch.exceptionOrNull())
                val urlBuilder = "$REST_BASE/teams/search".toHttpUrl().newBuilder()
                    .addQueryParameter("limit", limit.toString())
                if (trimmed.isNotEmpty()) {
                    urlBuilder.addQueryParameter("searchText", trimmed)
                }
                val arr = JSONArray(executeGet(urlBuilder.build().toString()))
                parseTeamSummaryArray(arr, season)
            }

            for (team in searched) {
                if (results.none { it.number == team.number }) {
                    results.add(team)
                }
            }
            Result.success(results)
        } catch (e: Exception) {
            Log.e(TAG, "searchTeams failed", e)
            Result.failure(e)
        }
    }

    suspend fun getTeamSummary(teamNumber: Int, season: Int): Result<FtcTeamSummary> =
        withContext(Dispatchers.IO) {
            try {
                val gql = runCatching {
                    val query = """
                        query TeamQuick(${'$'}number: Int!, ${'$'}season: Int!) {
                          teamByNumber(number: ${'$'}number) {
                            number
                            name
                            schoolName
                            rookieYear
                            location {
                              city
                              state
                              country
                            }
                            quickStats(season: ${'$'}season) {
                              season
                              count
                              tot { value rank }
                              auto { value rank }
                              dc { value rank }
                              eg { value rank }
                            }
                          }
                        }
                    """.trimIndent()
                    val vars = JSONObject().apply {
                        put("number", teamNumber)
                        put("season", season)
                    }
                    val data = executeGraphQl(query, vars)
                    val obj = data.optJSONObject("teamByNumber")
                        ?: throw IllegalStateException("Team $teamNumber not found.")
                    parseTeamSummary(obj, season)
                }
                if (gql.isSuccess) return@withContext gql

                val teamObj = JSONObject(executeGet("$REST_BASE/teams/$teamNumber"))
                val quickObj = runCatching {
                    JSONObject(executeGet("$REST_BASE/teams/$teamNumber/quick-stats?season=$season"))
                }.getOrNull()
                if (quickObj != null) {
                    teamObj.put("quickStats", quickObj)
                }
                Result.success(parseTeamSummary(teamObj, season))
            } catch (e: Exception) {
                Log.e(TAG, "getTeamSummary failed for $teamNumber", e)
                Result.failure(e)
            }
        }

    suspend fun getTeamDetail(teamNumber: Int, season: Int): Result<FtcTeamDetail> =
        withContext(Dispatchers.IO) {
            try {
                val gql = runCatching {
                    val query = """
                        query TeamDetail(${'$'}number: Int!, ${'$'}season: Int!) {
                          teamByNumber(number: ${'$'}number) {
                            number
                            name
                            schoolName
                            rookieYear
                            location {
                              city
                              state
                              country
                            }
                            quickStats(season: ${'$'}season) {
                              season
                              count
                              tot { value rank }
                              auto { value rank }
                              dc { value rank }
                              eg { value rank }
                            }
                            events(season: ${'$'}season) {
                              eventCode
                              event {
                                name
                                start
                                location {
                                  city
                                  state
                                  country
                                }
                              }
                              stats {
                                ... on TeamEventStats2025 {
                                  rank wins losses ties
                                  opr { totPointsNp autoPoints dcPoints egPoints }
                                }
                                ... on TeamEventStats2024 {
                                  rank wins losses ties
                                  opr { totPointsNp autoPoints dcPoints egPoints }
                                }
                                ... on TeamEventStats2023 {
                                  rank wins losses ties
                                  opr { totPointsNp autoPoints dcPoints egPoints }
                                }
                                ... on TeamEventStats2022 {
                                  rank wins losses ties
                                  opr { totPointsNp autoPoints dcPoints egPoints }
                                }
                              }
                            }
                            awards(season: ${'$'}season) {
                              eventCode
                              type
                              placement
                            }
                            matches(season: ${'$'}season) {
                              match {
                                id
                                matchNum
                                description
                                tournamentLevel
                                hasBeenPlayed
                                scheduledStartTime
                                teams {
                                  alliance
                                  teamNumber
                                }
                                scores {
                                  ... on MatchScores2025 {
                                    red { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                    blue { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                  }
                                  ... on MatchScores2024 {
                                    red { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                    blue { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                  }
                                  ... on MatchScores2023 {
                                    red { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                    blue { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                  }
                                  ... on MatchScores2022 {
                                    red { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                    blue { totalPoints autoPoints dcPoints egPoints penaltyPointsCommitted }
                                  }
                                }
                              }
                            }
                          }
                        }
                    """.trimIndent()
                    val vars = JSONObject().apply {
                        put("number", teamNumber)
                        put("season", season)
                    }
                    val data = executeGraphQl(query, vars)
                    val obj = data.optJSONObject("teamByNumber")
                        ?: throw IllegalStateException("Team $teamNumber not found.")
                    parseTeamDetail(obj, season)
                }
                if (gql.isSuccess) return@withContext gql
                Log.w(TAG, "GraphQL getTeamDetail fallback to REST", gql.exceptionOrNull())

                val summary = getTeamSummary(teamNumber, season).getOrThrow()
                val eventsArr = runCatching {
                    JSONArray(executeGet("$REST_BASE/teams/$teamNumber/events/$season"))
                }.getOrDefault(JSONArray())
                val matchesArr = runCatching {
                    JSONArray(executeGet("$REST_BASE/teams/$teamNumber/matches?season=$season"))
                }.getOrDefault(JSONArray())
                val awardsArr = runCatching {
                    JSONArray(executeGet("$REST_BASE/teams/$teamNumber/awards?season=$season"))
                }.getOrDefault(JSONArray())

                val awardMap = parseAwardNamesByEvent(awardsArr)
                val events = parseTeamEvents(eventsArr, season, awardMap)
                val matches = parseMatches(matchesArr)
                Result.success(FtcTeamDetail(summary, events, matches))
            } catch (e: Exception) {
                Log.e(TAG, "getTeamDetail failed for $teamNumber", e)
                Result.failure(e)
            }
        }

    // --- Network Execution ---

    private fun executeGraphQl(query: String, variables: JSONObject): JSONObject {
        val bodyJson = JSONObject().apply {
            put("query", query)
            put("variables", variables)
        }
        val request = Request.Builder()
            .url(GRAPHQL_URL)
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("FTCScout GraphQL HTTP ${response.code}: ${raw.take(200)}")
            }
            val parsed = JSONObject(raw)
            val errors = parsed.optJSONArray("errors")
            if (errors != null && errors.length() > 0 && parsed.isNull("data")) {
                val msg = errors.optJSONObject(0)?.optString("message").orEmpty()
                throw IllegalStateException("FTCScout GraphQL error: $msg")
            }
            return parsed.optJSONObject("data")
                ?: throw IllegalStateException("Empty data from FTCScout GraphQL")
        }
    }

    private fun executeGet(url: String): String {
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("FTCScout REST HTTP ${response.code}: ${raw.take(200)}")
            }
            return raw
        }
    }

    // --- Defensive JSON Parsers ---

    private fun sortEvents(events: List<FtcEventSummary>): List<FtcEventSummary> {
        return events.sortedWith(
            compareByDescending<FtcEventSummary> { it.ongoing }
                .thenByDescending { it.started && !it.finished }
                .thenByDescending { it.startDate }
        )
    }

    private fun parseEventArray(arr: JSONArray, fallbackSeason: Int): List<FtcEventSummary> {
        return (0 until arr.length()).mapNotNull { idx ->
            arr.optJSONObject(idx)?.let { parseEventSummary(it, fallbackSeason) }
        }
    }

    private fun parseEventSummary(obj: JSONObject, fallbackSeason: Int): FtcEventSummary {
        val loc = obj.optJSONObject("location")
        return FtcEventSummary(
            season = obj.optInt("season", fallbackSeason),
            code = obj.optString("code", ""),
            name = obj.optString("name", "FTC Event"),
            type = obj.optString("type", ""),
            startDate = obj.optString("start", obj.optString("startDate", "")),
            endDate = obj.optString("end", obj.optString("endDate", "")),
            city = loc?.optStringOrNull("city") ?: obj.optStringOrNull("city"),
            state = loc?.optStringOrNull("state") ?: obj.optStringOrNull("state"),
            country = loc?.optStringOrNull("country") ?: obj.optStringOrNull("country"),
            venue = loc?.optStringOrNull("venue") ?: obj.optStringOrNull("venue"),
            ongoing = obj.optBoolean("ongoing", false),
            started = obj.optBoolean("started", false),
            finished = obj.optBoolean("finished", false),
            hasMatches = obj.optBoolean("hasMatches", false),
            regionCode = obj.optStringOrNull("regionCode")
        )
    }

    private fun parseEventDetail(obj: JSONObject, season: Int): FtcEventDetail {
        val summary = parseEventSummary(obj, season)
        val teams = obj.optJSONArray("teams")?.let { parseEventTeams(it) }.orEmpty()
        val matches = obj.optJSONArray("matches")?.let { parseMatches(it) }.orEmpty()
        val awards = obj.optJSONArray("awards")?.let { parseAwards(it) }.orEmpty()
        return FtcEventDetail(
            summary = summary,
            teams = teams,
            matches = matches,
            awards = awards
        )
    }

    private fun parseEventTeams(arr: JSONArray): List<EventTeamStat> {
        val list = (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val teamObj = obj.optJSONObject("team")
            val num = obj.optInt("teamNumber", teamObj?.optInt("number", 0) ?: 0)
            if (num <= 0) return@mapNotNull null
            val name = teamObj?.optString("name", "")?.takeIf { it.isNotBlank() }
                ?: obj.optString("teamName", "Team $num")
            val stats = obj.optJSONObject("stats")
            val opr = stats?.optJSONObject("opr")
            EventTeamStat(
                teamNumber = num,
                teamName = name,
                rank = stats?.optIntOrNull("rank"),
                wins = stats?.optInt("wins", 0) ?: 0,
                losses = stats?.optInt("losses", 0) ?: 0,
                ties = stats?.optInt("ties", 0) ?: 0,
                rp = stats?.optDoubleOrNull("rp"),
                tbp = stats?.optDoubleOrNull("tb1") ?: stats?.optDoubleOrNull("tbp"),
                matchesPlayed = stats?.optInt("matchesPlayed", 0) ?: 0,
                totOpr = opr?.optDoubleOrNull("totPointsNp") ?: opr?.optDoubleOrNull("totPoints"),
                autoOpr = opr?.optDoubleOrNull("autoPoints"),
                dcOpr = opr?.optDoubleOrNull("dcPoints"),
                egOpr = opr?.optDoubleOrNull("egPoints")
            )
        }
        return list.sortedWith(
            compareBy<EventTeamStat> { it.rank ?: Int.MAX_VALUE }
                .thenByDescending { it.totOpr ?: Double.NEGATIVE_INFINITY }
                .thenBy { it.teamNumber }
        )
    }

    private fun parseMatches(arr: JSONArray): List<FtcMatch> {
        val list = (0 until arr.length()).mapNotNull { i ->
            val raw = arr.optJSONObject(i) ?: return@mapNotNull null
            val obj = raw.optJSONObject("match") ?: raw
            val teamsArr = obj.optJSONArray("teams") ?: JSONArray()
            val redTeams = mutableListOf<Int>()
            val blueTeams = mutableListOf<Int>()
            for (t in 0 until teamsArr.length()) {
                val tObj = teamsArr.optJSONObject(t) ?: continue
                val num = tObj.optInt("teamNumber", 0)
                if (num <= 0) continue
                when (tObj.optString("alliance", "").uppercase()) {
                    "RED" -> redTeams.add(num)
                    "BLUE" -> blueTeams.add(num)
                }
            }
            val scores = obj.optJSONObject("scores")
            val red = scores?.optJSONObject("red")
            val blue = scores?.optJSONObject("blue")
            FtcMatch(
                id = obj.optInt("id", i),
                matchNum = obj.optInt("matchNum", i + 1),
                description = obj.optString("description", "Match ${obj.optInt("matchNum", i + 1)}"),
                tournamentLevel = obj.optString("tournamentLevel", "QUALS"),
                hasBeenPlayed = obj.optBoolean("hasBeenPlayed", red != null && blue != null),
                scheduledStartTime = obj.optStringOrNull("scheduledStartTime"),
                redTeams = redTeams,
                blueTeams = blueTeams,
                redScore = red?.optIntOrNull("totalPoints"),
                blueScore = blue?.optIntOrNull("totalPoints"),
                redAuto = red?.optIntOrNull("autoPoints"),
                redDc = red?.optIntOrNull("dcPoints"),
                redEg = red?.optIntOrNull("egPoints"),
                blueAuto = blue?.optIntOrNull("autoPoints"),
                blueDc = blue?.optIntOrNull("dcPoints"),
                blueEg = blue?.optIntOrNull("egPoints"),
                redPenalty = red?.optIntOrNull("penaltyPointsCommitted"),
                bluePenalty = blue?.optIntOrNull("penaltyPointsCommitted")
            )
        }
        return list.sortedWith(compareBy<FtcMatch> { it.tournamentLevel == "PLAYOFF" }.thenBy { it.matchNum })
    }

    private fun parseAwards(arr: JSONArray): List<FtcAward> {
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val type = obj.optString("type", "Award")
            val teamNum = obj.optInt("teamNumber", 0)
            val teamName = obj.optJSONObject("team")?.optString("name", "Team $teamNum")
                ?: "Team $teamNum"
            val placement = obj.optIntOrNull("placement")
            FtcAward(
                type = type,
                name = formatAwardName(type, placement),
                teamNumber = teamNum,
                teamName = teamName,
                placement = placement
            )
        }
    }

    private fun parseTeamSummaryArray(arr: JSONArray, season: Int): List<FtcTeamSummary> {
        return (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { parseTeamSummary(it, season) }
        }
    }

    private fun parseTeamSummary(obj: JSONObject, season: Int): FtcTeamSummary {
        val loc = obj.optJSONObject("location")
        val quick = obj.optJSONObject("quickStats")?.let { qs ->
            QuickStats(
                season = qs.optInt("season", season),
                tot = qs.optJSONObject("tot")?.toStatValue(),
                auto = qs.optJSONObject("auto")?.toStatValue(),
                dc = qs.optJSONObject("dc")?.toStatValue(),
                eg = qs.optJSONObject("eg")?.toStatValue(),
                count = qs.optInt("count", 0)
            )
        }
        return FtcTeamSummary(
            number = obj.optInt("number", obj.optInt("teamNumber", 0)),
            name = obj.optString("name", "FTC Team"),
            city = loc?.optStringOrNull("city") ?: obj.optStringOrNull("city"),
            state = loc?.optStringOrNull("state") ?: obj.optStringOrNull("state"),
            country = loc?.optStringOrNull("country") ?: obj.optStringOrNull("country"),
            rookieYear = obj.optIntOrNull("rookieYear"),
            schoolName = obj.optStringOrNull("schoolName"),
            quickStats = quick
        )
    }

    private fun parseTeamDetail(obj: JSONObject, season: Int): FtcTeamDetail {
        val summary = parseTeamSummary(obj, season)
        val awardMap = obj.optJSONArray("awards")?.let { parseAwardNamesByEvent(it) }.orEmpty()
        val events = obj.optJSONArray("events")?.let { parseTeamEvents(it, season, awardMap) }.orEmpty()
        val matches = obj.optJSONArray("matches")?.let { parseMatches(it) }.orEmpty()
        return FtcTeamDetail(summary = summary, events = events, matches = matches)
    }

    private fun parseAwardNamesByEvent(arr: JSONArray): Map<String, List<String>> {
        val map = mutableMapOf<String, MutableList<String>>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val code = obj.optString("eventCode", "")
            val type = obj.optString("type", "")
            val placement = obj.optIntOrNull("placement")
            if (code.isNotBlank() && type.isNotBlank()) {
                map.getOrPut(code) { mutableListOf() }.add(formatAwardName(type, placement))
            }
        }
        return map
    }

    private fun parseTeamEvents(
        arr: JSONArray,
        season: Int,
        awardMap: Map<String, List<String>>
    ): List<TeamEventParticipation> {
        return (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val ev = obj.optJSONObject("event")
            val code = obj.optString("eventCode", ev?.optString("code", "") ?: "")
            if (code.isBlank()) return@mapNotNull null
            val loc = ev?.optJSONObject("location")
            val locationText = listOfNotNull(
                loc?.optStringOrNull("city"),
                loc?.optStringOrNull("state"),
                loc?.optStringOrNull("country")
            ).joinToString(", ")
            val stats = obj.optJSONObject("stats")
            val opr = stats?.optJSONObject("opr")
            TeamEventParticipation(
                season = season,
                eventCode = code,
                eventName = ev?.optString("name", code) ?: code,
                startDate = ev?.optString("start", "") ?: "",
                location = locationText,
                rank = stats?.optIntOrNull("rank"),
                wins = stats?.optInt("wins", 0) ?: 0,
                losses = stats?.optInt("losses", 0) ?: 0,
                ties = stats?.optInt("ties", 0) ?: 0,
                totOpr = opr?.optDoubleOrNull("totPointsNp") ?: opr?.optDoubleOrNull("totPoints"),
                autoOpr = opr?.optDoubleOrNull("autoPoints"),
                dcOpr = opr?.optDoubleOrNull("dcPoints"),
                egOpr = opr?.optDoubleOrNull("egPoints"),
                awards = awardMap[code].orEmpty()
            )
        }.sortedByDescending { it.startDate }
    }

    private fun formatAwardName(rawType: String, placement: Int?): String {
        val clean = rawType.replace('_', ' ')
            .lowercase()
            .split(' ')
            .joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
        return if (placement != null && placement > 0) "$clean (#$placement)" else clean
    }

    private fun JSONObject.toStatValue(): StatValue? {
        if (isNull("value")) return null
        val v = optDouble("value", Double.NaN)
        if (v.isNaN()) return null
        return StatValue(value = v, rank = optInt("rank", 0))
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (isNull(key)) return null
        return optString(key, "").takeIf { it.isNotBlank() }
    }

    private fun JSONObject.optIntOrNull(key: String): Int? {
        if (isNull(key) || !has(key)) return null
        return optInt(key)
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (isNull(key) || !has(key)) return null
        val d = optDouble(key, Double.NaN)
        return if (d.isNaN()) null else d
    }
}
