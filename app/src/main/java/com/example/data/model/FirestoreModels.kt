package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class TrackedEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val season: Long = 2026L,
    val eventCode: String = "",
    val eventName: String = "",
    val location: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val eventType: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to ownerUid,
            "season" to season,
            "eventCode" to eventCode.trim().take(32),
            "eventName" to eventName.trim().take(160),
            "location" to location?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
            "startDate" to startDate?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
            "endDate" to endDate?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
            "eventType" to eventType?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class StarredTeam(
    @DocumentId val id: String = "",
    val userId: String = "",
    val teamNumber: Long = 0L,
    val teamName: String = "",
    val location: String? = null,
    val season: Long = 2026L,
    val totOpr: Double? = null,
    val autoOpr: Double? = null,
    val dcOpr: Double? = null,
    val egOpr: Double? = null,
    val totRank: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to ownerUid,
            "teamNumber" to teamNumber,
            "teamName" to teamName.trim().take(120),
            "location" to location?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
            "season" to season,
            "totOpr" to totOpr?.coerceIn(-500.0, 2000.0),
            "autoOpr" to autoOpr?.coerceIn(-500.0, 2000.0),
            "dcOpr" to dcOpr?.coerceIn(-500.0, 2000.0),
            "egOpr" to egOpr?.coerceIn(-500.0, 2000.0),
            "totRank" to totRank?.coerceIn(0L, 50000L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

enum class ScoutingType(val label: String) {
    PIT("Pit Scout"),
    MATCH("Match Scout");

    companion object {
        fun fromRaw(raw: String?): ScoutingType {
            return entries.firstOrNull { it.name == raw } ?: PIT
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ScoutingNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val teamNumber: Long = 0L,
    val teamName: String = "",
    val eventCode: String? = null,
    val scoutingType: String = ScoutingType.PIT.name,
    val drivetrain: String = "Mecanum",
    val autoCapability: String? = null,
    val rating: Long = 3L,
    val notes: String = "",
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: ScoutingType
        get() = ScoutingType.fromRaw(scoutingType)

    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val safeTags = tags.map { it.trim().take(32) }.filter { it.isNotEmpty() }.take(8)
        val raw = mutableMapOf<String, Any?>(
            "userId" to ownerUid,
            "teamNumber" to teamNumber.coerceIn(1L, 99999L),
            "teamName" to teamName.trim().ifEmpty { "Team $teamNumber" }.take(120),
            "eventCode" to eventCode?.trim()?.takeIf { it.isNotEmpty() }?.take(32),
            "scoutingType" to ScoutingType.fromRaw(scoutingType).name,
            "drivetrain" to drivetrain.trim().ifEmpty { "Unknown" }.take(40),
            "autoCapability" to autoCapability?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
            "rating" to rating.coerceIn(1L, 5L),
            "notes" to notes.trim().take(2000),
            "tags" to safeTags,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}
