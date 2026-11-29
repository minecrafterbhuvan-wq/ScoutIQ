package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.data.model.FtcEventSummary
import com.example.data.model.FtcTeamSummary
import com.example.data.model.ScoutingNote
import com.example.data.model.ScoutingType
import com.example.data.model.StarredTeam
import com.example.data.model.TrackedEvent
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ScoutRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun sanitizedId(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
    }

    // --- Tracked Competitions ---

    fun observeTrackedEvents(userId: String): Flow<List<TrackedEvent>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/tracked_events"
        emitAll(
            db.collection("users").document(userId).collection("tracked_events")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TrackedEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun trackEvent(event: FtcEventSummary): Result<Unit> {
        val docId = sanitizedId("${event.season}_${event.code}")
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tracked_events/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank() && event.code.isNotBlank() && event.name.isNotBlank()) {
                "Event code and name must not be blank."
            }
            val ref = db.collection("users").document(uid)
                .collection("tracked_events").document(docId)
            path = ref.path
            val model = TrackedEvent(
                userId = uid,
                season = event.season.toLong(),
                eventCode = event.code,
                eventName = event.name,
                location = event.locationDisplay.takeIf { it.isNotBlank() },
                startDate = event.startDate.takeIf { it.isNotBlank() },
                endDate = event.endDate.takeIf { it.isNotBlank() },
                eventType = event.type.takeIf { it.isNotBlank() }
            )
            ref.set(model.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun untrackEvent(season: Int, eventCode: String): Result<Unit> {
        val docId = sanitizedId("${season}_$eventCode")
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tracked_events/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
                .collection("tracked_events").document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Starred Teams ---

    fun observeStarredTeams(userId: String): Flow<List<StarredTeam>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/starred_teams"
        emitAll(
            db.collection("users").document(userId).collection("starred_teams")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StarredTeam::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.totOpr ?: Double.NEGATIVE_INFINITY }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun starTeam(team: FtcTeamSummary, season: Int): Result<Unit> {
        val docId = sanitizedId(team.number.toString())
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/starred_teams/$docId"
        return try {
            val uid = requireUserId()
            require(team.number in 1..99999) { "Invalid FTC team number." }
            val ref = db.collection("users").document(uid)
                .collection("starred_teams").document(docId)
            path = ref.path
            val qs = team.quickStats
            val model = StarredTeam(
                userId = uid,
                teamNumber = team.number.toLong(),
                teamName = team.name.ifBlank { "Team ${team.number}" },
                location = team.locationDisplay.takeIf { it.isNotBlank() },
                season = season.toLong(),
                totOpr = qs?.tot?.value,
                autoOpr = qs?.auto?.value,
                dcOpr = qs?.dc?.value,
                egOpr = qs?.eg?.value,
                totRank = qs?.tot?.rank?.toLong()
            )
            ref.set(model.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unstarTeam(teamNumber: Int): Result<Unit> {
        val docId = sanitizedId(teamNumber.toString())
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/starred_teams/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
                .collection("starred_teams").document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Pit & Match Scouting Notes ---

    fun observeScoutingNotes(userId: String): Flow<List<ScoutingNote>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/scouting_notes"
        emitAll(
            db.collection("users").document(userId).collection("scouting_notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScoutingNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addScoutingNote(
        teamNumber: Int,
        teamName: String,
        eventCode: String?,
        scoutingType: ScoutingType,
        drivetrain: String,
        autoCapability: String?,
        rating: Int,
        notes: String,
        tags: List<String>
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scouting_notes"
        return try {
            val uid = requireUserId()
            require(teamNumber in 1..99999) { "Team number must be between 1 and 99999." }
            require(notes.trim().isNotEmpty()) { "Scouting notes cannot be empty." }
            val ref = db.collection("users").document(uid)
                .collection("scouting_notes").document()
            path = ref.path
            val model = ScoutingNote(
                userId = uid,
                teamNumber = teamNumber.toLong(),
                teamName = teamName,
                eventCode = eventCode,
                scoutingType = scoutingType.name,
                drivetrain = drivetrain,
                autoCapability = autoCapability,
                rating = rating.toLong(),
                notes = notes,
                tags = tags
            )
            ref.set(model.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateScoutingNote(
        noteId: String,
        scoutingType: ScoutingType,
        drivetrain: String,
        autoCapability: String?,
        rating: Int,
        notes: String,
        tags: List<String>
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scouting_notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank." }
            require(notes.trim().isNotEmpty()) { "Scouting notes cannot be empty." }
            val ref = db.collection("users").document(uid)
                .collection("scouting_notes").document(noteId)
            path = ref.path
            val safeTags = tags.map { it.trim().take(32) }.filter { it.isNotEmpty() }.take(8)
            val updates = mutableMapOf<String, Any>(
                "scoutingType" to scoutingType.name,
                "drivetrain" to drivetrain.trim().ifEmpty { "Unknown" }.take(40),
                "rating" to rating.toLong().coerceIn(1L, 5L),
                "notes" to notes.trim().take(2000),
                "tags" to safeTags,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            autoCapability?.trim()?.takeIf { it.isNotEmpty() }?.let {
                updates["autoCapability"] = it.take(200)
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteScoutingNote(noteId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/scouting_notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank." }
            val ref = db.collection("users").document(uid)
                .collection("scouting_notes").document(noteId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
