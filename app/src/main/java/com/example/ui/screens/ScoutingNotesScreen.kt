package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.GeminiPitPhotoAnalysis
import com.example.data.model.ScoutingNote
import com.example.data.model.ScoutingType
import com.example.ui.components.EmptyTelemetryState
import com.example.ui.components.ErrorTelemetryCard
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.FirstGold
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScoutingNotesScreen(
    notesState: UiState<List<ScoutingNote>>,
    photoAnalysisState: UiState<GeminiPitPhotoAnalysis>,
    prefillTeamNumber: Int?,
    prefillTeamName: String?,
    onClearPrefill: () -> Unit,
    onSaveNote: (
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
    ) -> Unit,
    onDeleteNote: (String) -> Unit,
    onAnalyzePhoto: (Bitmap, String) -> Unit,
    onResetPhotoAnalysis: () -> Unit,
    onTeamClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var filterType by remember { mutableStateOf<ScoutingType?>(null) }
    var editingNote by remember { mutableStateOf<ScoutingNote?>(null) }
    var showEditor by remember(prefillTeamNumber) { mutableStateOf(prefillTeamNumber != null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingNote = null
                    onResetPhotoAnalysis()
                    showEditor = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_scouting_note_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New scouting note")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "PIT & MATCH LOGBOOK",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Scouting Notes",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterType == null,
                        onClick = { filterType = null },
                        label = { Text("All") }
                    )
                    FilterChip(
                        selected = filterType == ScoutingType.PIT,
                        onClick = { filterType = ScoutingType.PIT },
                        label = { Text("Pit Scout") }
                    )
                    FilterChip(
                        selected = filterType == ScoutingType.MATCH,
                        onClick = { filterType = ScoutingType.MATCH },
                        label = { Text("Match Scout") }
                    )
                }
            }

            when (notesState) {
                is UiState.Loading, UiState.Idle -> {
                    item {
                        Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item { ErrorTelemetryCard(message = notesState.message) }
                }
                is UiState.Success -> {
                    val filtered = notesState.data.filter { filterType == null || it.parsedType == filterType }
                    if (filtered.isEmpty()) {
                        item {
                            EmptyTelemetryState(
                                icon = Icons.Filled.NoteAlt,
                                title = "No scouting notes yet",
                                subtitle = "Tap + to log pit observations, drivetrain details, or analyze a robot photo with Gemini Vision."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { note ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = "#${note.teamNumber}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Text(
                                                text = note.teamName,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                        }
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    editingNote = note
                                                    onResetPhotoAnalysis()
                                                    showEditor = true
                                                },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Edit note", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = { onDeleteNote(note.id) },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete note", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${note.parsedType.label} • ${note.drivetrain}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanElectric
                                        )
                                        Text(
                                            text = "${"★".repeat(note.rating.toInt())}${"☆".repeat((5 - note.rating.toInt()).coerceAtLeast(0))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FirstGold
                                        )
                                    }

                                    if (!note.autoCapability.isNullOrBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Auto: ${note.autoCapability}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = note.notes,
                                        style = MaterialTheme.typography.bodyMedium
                                    )

                                    if (note.tags.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            note.tags.forEach { tag ->
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.surface
                                                ) {
                                                    Text(
                                                        text = tag,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { onTeamClick(note.teamNumber.toInt()) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text("Open Team #${note.teamNumber}", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ScoutingNoteEditorSheet(
            editingNote = editingNote,
            prefillTeamNumber = prefillTeamNumber,
            prefillTeamName = prefillTeamName,
            photoAnalysisState = photoAnalysisState,
            onAnalyzePhoto = onAnalyzePhoto,
            onDismiss = {
                showEditor = false
                editingNote = null
                onClearPrefill()
                onResetPhotoAnalysis()
            },
            onSave = { teamNum, teamName, eventCode, type, drivetrain, autoCap, rating, notes, tags ->
                onSaveNote(
                    editingNote?.id,
                    teamNum,
                    teamName,
                    eventCode,
                    type,
                    drivetrain,
                    autoCap,
                    rating,
                    notes,
                    tags
                ) {
                    showEditor = false
                    editingNote = null
                    onClearPrefill()
                    onResetPhotoAnalysis()
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScoutingNoteEditorSheet(
    editingNote: ScoutingNote?,
    prefillTeamNumber: Int?,
    prefillTeamName: String?,
    photoAnalysisState: UiState<GeminiPitPhotoAnalysis>,
    onAnalyzePhoto: (Bitmap, String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Int, String, String?, ScoutingType, String, String?, Int, String, List<String>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var teamNumberText by remember {
        mutableStateOf(
            editingNote?.teamNumber?.toString()
                ?: prefillTeamNumber?.toString()
                ?: ""
        )
    }
    var teamName by remember {
        mutableStateOf(
            editingNote?.teamName
                ?: prefillTeamName
                ?: ""
        )
    }
    var eventCode by remember { mutableStateOf(editingNote?.eventCode ?: "") }
    var scoutingType by remember { mutableStateOf(editingNote?.parsedType ?: ScoutingType.PIT) }
    var drivetrain by remember { mutableStateOf(editingNote?.drivetrain ?: "Mecanum") }
    var autoCap by remember { mutableStateOf(editingNote?.autoCapability ?: "") }
    var rating by remember { mutableIntStateOf(editingNote?.rating?.toInt() ?: 4) }
    var notes by remember { mutableStateOf(editingNote?.notes ?: "") }
    var tagsInput by remember { mutableStateOf(editingNote?.tags?.joinToString(", ") ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = decodeDownsampledBitmap(context, uri)
                if (bmp != null) {
                    onAnalyzePhoto(bmp, teamNumberText)
                } else {
                    validationError = "Could not load selected robot image."
                }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (editingNote == null) "New Scouting Note" else "Edit Scouting Note",
                style = MaterialTheme.typography.titleLarge
            )

            // AI Robot Photo Inspector
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
                border = BorderStroke(1.dp, CyanElectric.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CyanElectric, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("AI Robot Photo Scout", style = MaterialTheme.typography.titleSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("pick_robot_photo_button")
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Photo")
                        }
                    }

                    when (photoAnalysisState) {
                        UiState.Idle -> Unit
                        UiState.Loading -> {
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Gemini Vision inspecting mechanisms...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is UiState.Error -> {
                            Spacer(Modifier.height(8.dp))
                            Text(photoAnalysisState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        is UiState.Success -> {
                            val pa = photoAnalysisState.data
                            Spacer(Modifier.height(8.dp))
                            Text("Drivetrain: ${pa.drivetrainGuess}", style = MaterialTheme.typography.labelMedium, color = CyanElectric)
                            Text("Mechanisms: ${pa.detectedMechanisms.joinToString()}", style = MaterialTheme.typography.bodySmall)
                            Text(pa.suggestedPitNote, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = {
                                    drivetrain = pa.drivetrainGuess
                                    val combined = buildString {
                                        append(pa.suggestedPitNote)
                                        if (pa.engineeringStrengths.isNotEmpty()) {
                                            append("\nStrengths: ${pa.engineeringStrengths.joinToString("; ")}")
                                        }
                                        if (pa.potentialRisks.isNotEmpty()) {
                                            append("\nRisks: ${pa.potentialRisks.joinToString("; ")}")
                                        }
                                    }
                                    notes = combined
                                    tagsInput = pa.detectedMechanisms.take(4).joinToString(", ")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CyanElectric, contentColor = MaterialTheme.colorScheme.onPrimary)
                            ) {
                                Text("Apply to Note")
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = teamNumberText,
                    onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) teamNumberText = it },
                    label = { Text("Team # *") },
                    singleLine = true,
                    enabled = editingNote == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("note_team_number_input")
                )
                OutlinedTextField(
                    value = eventCode,
                    onValueChange = { eventCode = it },
                    label = { Text("Event Code") },
                    placeholder = { Text("USMOFL1") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = teamName,
                onValueChange = { teamName = it },
                label = { Text("Team Name") },
                singleLine = true,
                enabled = editingNote == null,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScoutingType.entries.forEach { type ->
                    FilterChip(
                        selected = scoutingType == type,
                        onClick = { scoutingType = type },
                        label = { Text(type.label) }
                    )
                }
            }

            Text("Drivetrain", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Mecanum", "Swerve", "Tank", "Six-Wheel", "Other").forEach { dt ->
                    FilterChip(
                        selected = drivetrain.equals(dt, ignoreCase = true),
                        onClick = { drivetrain = dt },
                        label = { Text(dt) }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Rating: ", style = MaterialTheme.typography.labelMedium)
                (1..5).forEach { star ->
                    IconButton(onClick = { rating = star }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = "$star stars",
                            tint = FirstGold
                        )
                    }
                }
            }

            OutlinedTextField(
                value = autoCap,
                onValueChange = { autoCap = it },
                label = { Text("Auto Capability") },
                placeholder = { Text("e.g., Pollen + Nectar auto, 2-cycle Garden") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Scouting Observations *") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("note_body_input")
            )

            OutlinedTextField(
                value = tagsInput,
                onValueChange = { tagsInput = it },
                label = { Text("Tags (comma separated)") },
                placeholder = { Text("Pollen Intake, Hive Endgame") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val num = teamNumberText.toIntOrNull()
                    if (num == null || num !in 1..99999) {
                        validationError = "Enter a valid FTC team number (1–99999)."
                        return@Button
                    }
                    if (notes.trim().isEmpty()) {
                        validationError = "Please enter scouting observations."
                        return@Button
                    }
                    validationError = null
                    val tags = tagsInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(8)
                    onSave(
                        num,
                        teamName.trim().ifEmpty { "Team #$num" },
                        eventCode.trim().takeIf { it.isNotEmpty() },
                        scoutingType,
                        drivetrain,
                        autoCap.trim().takeIf { it.isNotEmpty() },
                        rating,
                        notes.trim(),
                        tags
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_scouting_note_button")
            ) {
                Text("Save Note")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

suspend fun decodeDownsampledBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? =
    withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }
