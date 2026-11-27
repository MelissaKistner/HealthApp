package com.example.healthapp.ui.trackables.prototype

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.healthapp.ui.theme.HealthAppTheme

/*
 * UI-PROTOTYP – speichert nichts.
 *
 * Zweck: Bedienabläufe der Trackable-Erfassungsmaske ausprobieren (siehe Architekturupdate).
 * Der gesamte Zustand liegt lokal in dieser Datei (Compose-State). Es gibt keine Datenbank,
 * kein Repository und kein ViewModel. Die Texte stehen bewusst direkt im Code, damit der
 * Prototyp in einer Datei lesbar bleibt (spätere Umstellung auf String-Ressourcen).
 *
 * Wichtige Regel aus dem Konzept: Ein Baustein, der nicht ausgefüllt wurde, erzeugt kein Event.
 * Darum sind "nicht ausgefüllt" und "ausgefüllt" hier klar getrennte Zustände (null / Wert).
 */

private const val LOG_TAG = "MigrainePrototype"

// Beispieldaten
private val sampleTrackables = listOf("Migräne", "Kreislauf", "Schlaf", "Allergien", "Menstruation", "Sonstiges")
private val impactLevels = listOf("Keine", "Leicht", "Mittel", "Stark")
private val effectLevels = listOf("Keine", "Leicht", "Gut", "Sehr gut")
private val auraOptions = listOf("Ja", "Nein", "Unklar")

/** Alle Bausteine, die es in dieser Beispielmaske gibt. Die Reihenfolge der Maske steht im State. */
private enum class BlockType(val title: String) {
    PAIN("Schmerzintensität"),
    MEDICATION("Medikament"),
    IMPACT("Einfluss auf den Alltag"),
    AURA("Aura"),
    NOTE("Notiz")
}

@Composable
fun MigraineCapturePrototypeScreen(modifier: Modifier = Modifier) {
    // ---- Zustand der Bausteine ----
    // Schmerzintensität: null = nicht erfasst (0 ist ein gültiger Wert und etwas anderes!)
    var painIntensity by remember { mutableStateOf<Int?>(null) }
    var medicationName by remember { mutableStateOf("") }
    var medicationDose by remember { mutableStateOf("") }
    var medicationEffect by remember { mutableStateOf<String?>(null) }
    var dailyImpact by remember { mutableStateOf<String?>(null) }
    var aura by remember { mutableStateOf<String?>(null) }
    var freeText by remember { mutableStateOf("") }

    // ---- Zustand der Maske ----
    // Welche Bausteine sichtbar sind und in welcher Reihenfolge. Nur sichtbare Bausteine
    // können Events erzeugen.
    var blockOrder by remember {
        mutableStateOf(listOf(BlockType.PAIN, BlockType.MEDICATION, BlockType.IMPACT, BlockType.NOTE))
    }
    var editMode by remember { mutableStateOf(false) }
    var blockToRemove by remember { mutableStateOf<BlockType?>(null) } // wartet auf Bestätigung

    var showFirstTimeHint by remember { mutableStateOf(true) }
    var showAddBlockDialog by remember { mutableStateOf(false) }
    var trackableSectionExpanded by remember { mutableStateOf(false) }
    // Das geöffnete Trackable ist vorausgewählt, darf aber abgewählt werden.
    var selectedTrackables by remember { mutableStateOf(setOf("Migräne")) }
    var saveResult by remember { mutableStateOf<List<String>?>(null) }

    // Ein Baustein zählt als ausgefüllt, sobald etwas eingegeben wurde.
    fun isFilled(type: BlockType): Boolean = when (type) {
        BlockType.PAIN -> painIntensity != null
        BlockType.MEDICATION -> medicationName.isNotBlank()
        BlockType.IMPACT -> dailyImpact != null
        BlockType.AURA -> aura != null
        BlockType.NOTE -> freeText.isNotBlank()
    }

    // Beschreibt das Event, das ein Baustein erzeugen würde (null = kein Event).
    fun eventLine(type: BlockType): String? {
        if (!isFilled(type)) return null
        return when (type) {
            BlockType.PAIN -> "Schmerzintensität: $painIntensity von 10"
            BlockType.MEDICATION -> {
                // Dosierung und Wirkung gehören zum Medikament-Event, nicht zu eigenen Events.
                val details = listOfNotNull(
                    medicationDose.trim().ifEmpty { null },
                    medicationEffect?.let { "Wirkung: $it" }
                )
                val suffix = if (details.isEmpty()) "" else " (${details.joinToString(", ")})"
                "Medikament: ${medicationName.trim()}$suffix"
            }
            BlockType.IMPACT -> "Einfluss auf den Alltag: $dailyImpact"
            BlockType.AURA -> "Aura: $aura"
            BlockType.NOTE -> "Notiz: ${freeText.trim()}"
        }
    }

    // Beim Entfernen werden die aktuellen Eingaben verworfen, damit nichts Unsichtbares
    // gespeichert wird. Bereits gespeicherte Events wären davon nicht betroffen.
    fun clearBlock(type: BlockType) {
        when (type) {
            BlockType.PAIN -> painIntensity = null
            BlockType.MEDICATION -> {
                medicationName = ""
                medicationDose = ""
                medicationEffect = null
            }
            BlockType.IMPACT -> dailyImpact = null
            BlockType.AURA -> aura = null
            BlockType.NOTE -> freeText = ""
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Migräne", style = MaterialTheme.typography.headlineLarge)

        if (showFirstTimeHint) {
            FirstTimeHint(onDismiss = { showFirstTimeHint = false })
        }

        // ---- Bausteine in der gewählten Reihenfolge ----
        blockOrder.forEachIndexed { index, type ->
            BlockCard(
                title = type.title,
                editMode = editMode,
                canMoveUp = index > 0,
                canMoveDown = index < blockOrder.lastIndex,
                onMoveUp = { blockOrder = moveBlock(blockOrder, index, index - 1) },
                onMoveDown = { blockOrder = moveBlock(blockOrder, index, index + 1) },
                onRemove = { blockToRemove = type }
            ) {
                when (type) {
                    BlockType.PAIN -> {
                        Text(
                            text = painIntensity?.let { "$it von 10" } ?: "Nicht erfasst",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Slider(
                            value = (painIntensity ?: 0).toFloat(),
                            onValueChange = { painIntensity = it.toInt() },
                            valueRange = 0f..10f,
                            steps = 9, // 9 Zwischenschritte ergeben die ganzen Zahlen 0 bis 10
                            // Ohne diese Angaben liest TalkBack nur einen Prozentwert vor.
                            modifier = Modifier.semantics {
                                contentDescription = "Schmerzintensität"
                                stateDescription = painIntensity?.let { "$it von 10" } ?: "Nicht erfasst"
                            }
                        )
                        if (painIntensity != null) {
                            TextButton(onClick = { painIntensity = null }) {
                                Text("Nicht erfassen")
                            }
                        }
                    }

                    BlockType.MEDICATION -> {
                        OutlinedTextField(
                            value = medicationName,
                            onValueChange = { medicationName = it },
                            label = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = medicationDose,
                            onValueChange = { medicationDose = it },
                            label = { Text("Dosierung, z. B. 100 mg") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Wirkung (optional)", style = MaterialTheme.typography.bodyMedium)
                        SingleChoiceChips(
                            groupLabel = "Medikamentenwirkung",
                            options = effectLevels,
                            selected = medicationEffect,
                            onSelectionChange = { medicationEffect = it }
                        )
                    }

                    BlockType.IMPACT -> SingleChoiceChips(
                        groupLabel = "Einfluss auf den Alltag",
                        options = impactLevels,
                        selected = dailyImpact,
                        onSelectionChange = { dailyImpact = it }
                    )

                    BlockType.AURA -> SingleChoiceChips(
                        groupLabel = "Aura",
                        options = auraOptions,
                        selected = aura,
                        onSelectionChange = { aura = it }
                    )

                    BlockType.NOTE -> OutlinedTextField(
                        value = freeText,
                        onValueChange = { freeText = it },
                        label = { Text("Weitere Informationen") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // ---- Hinzufügen und Bearbeiten ----
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { showAddBlockDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("Baustein hinzufügen", modifier = Modifier.padding(start = 8.dp))
            }
            OutlinedButton(onClick = { editMode = !editMode }) {
                Icon(
                    imageVector = if (editMode) Icons.Default.Check else Icons.Default.Edit,
                    contentDescription = null
                )
                Text(
                    text = if (editMode) "Fertig" else "Bausteine bearbeiten",
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }

        // ---- Aufklappbare Mehrfachzuordnung ----
        TrackableSelection(
            expanded = trackableSectionExpanded,
            onToggleExpanded = { trackableSectionExpanded = !trackableSectionExpanded },
            selected = selectedTrackables,
            onToggleTrackable = { name ->
                // Neue Menge bilden, damit Compose die Änderung erkennt.
                // Die Eingaben oben bleiben unberührt: Die Bausteine kommen immer
                // vom geöffneten Trackable, die Auswahl ändert nur die Zuordnung.
                selectedTrackables = if (name in selectedTrackables) {
                    selectedTrackables - name
                } else {
                    selectedTrackables + name
                }
            }
        )

        Button(
            onClick = {
                // Pro sichtbarem, ausgefülltem Baustein ein Eintrag, in Reihenfolge der Maske.
                val eventLines = blockOrder.mapNotNull { type -> eventLine(type) }
                saveResult = buildSummary(eventLines, selectedTrackables)
                saveResult?.forEach { line -> Log.d(LOG_TAG, line) }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Speichern")
        }

        saveResult?.let { lines -> SaveResultCard(lines) }
    }

    if (showAddBlockDialog) {
        AddBlockDialog(
            // Angeboten werden alle Bausteine, die gerade nicht in der Maske sind
            // (auch zuvor entfernte).
            availableBlocks = BlockType.entries.filter { it !in blockOrder },
            onAdd = { type ->
                blockOrder = blockOrder + type // neue Bausteine kommen ans Ende
                showAddBlockDialog = false
            },
            onDismiss = { showAddBlockDialog = false }
        )
    }

    blockToRemove?.let { type ->
        ConfirmRemoveDialog(
            blockTitle = type.title,
            hasInput = isFilled(type),
            onConfirm = {
                clearBlock(type)
                blockOrder = blockOrder - type
                blockToRemove = null
            },
            onDismiss = { blockToRemove = null }
        )
    }
}

/** Verschiebt einen Baustein an eine neue Position und liefert die neue Liste zurück. */
private fun moveBlock(order: List<BlockType>, fromIndex: Int, toIndex: Int): List<BlockType> {
    val newOrder = order.toMutableList()
    val block = newOrder.removeAt(fromIndex)
    newOrder.add(toIndex, block)
    return newOrder
}

/**
 * Fasst zusammen, was ein Speichern-Klick erzeugen würde: ein Eintrag pro ausgefülltem Baustein.
 * Nicht ausgefüllte Bausteine tauchen nicht auf (kein leeres Event).
 */
private fun buildSummary(eventLines: List<String>, trackables: Set<String>): List<String> {
    if (eventLines.isEmpty()) {
        return listOf("Nichts ausgefüllt – es würde kein Event entstehen.")
    }
    val trackableText = if (trackables.isEmpty()) {
        "Sonstiges (Fallback, weil nichts gewählt)"
    } else {
        trackables.joinToString(", ")
    }
    return listOf("${eventLines.size} Event(s) für: $trackableText") + eventLines
}

// ---------------------------------------------------------------------------------------------
// Kleine Bausteine der Oberfläche
// ---------------------------------------------------------------------------------------------

@Composable
private fun FirstTimeHint(onDismiss: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Diese Erfassungsmaske kannst du jederzeit anpassen. " +
                        "Du musst nichts ausfüllen – nur was du eingibst, wird gespeichert.",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = "Hinweis schließen")
            }
        }
    }
}

/**
 * Gemeinsamer Rahmen für jeden Baustein. Im Bearbeiten-Modus erscheinen in der Kopfzeile
 * Pfeile zum Verschieben und das X zum Entfernen.
 */
@Composable
private fun BlockCard(
    title: String,
    editMode: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    content: @Composable () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                if (editMode) {
                    IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Baustein $title nach oben verschieben")
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Baustein $title nach unten verschieben")
                    }
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Default.Close, contentDescription = "Baustein $title entfernen")
                    }
                }
            }
            content()
        }
    }
}

/**
 * Einfachauswahl mit Chips. [groupLabel] benennt, worum es geht (für Screenreader). Ein zweiter Klick auf die gewählte Option hebt die Auswahl auf
 * (null = nicht ausgefüllt), damit man einen Baustein wieder "leer" machen kann.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SingleChoiceChips(
    groupLabel: String,
    options: List<String>,
    selected: String?,
    onSelectionChange: (String?) -> Unit
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelectionChange(if (option == selected) null else option) },
                label = { Text(option) },
                // Screenreader sollen nicht nur "Gut" hören, sondern was gut ist.
                // Ob der Chip ausgewählt ist, meldet FilterChip selbst.
                modifier = Modifier.semantics { contentDescription = "$groupLabel: $option" }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackableSelection(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    selected: Set<String>,
    onToggleTrackable: (String) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            // Die ganze Kopfzeile ist klickbar (große Touchfläche).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auch zuordnen zu …", style = MaterialTheme.typography.titleMedium)
                    // Im zugeklappten Zustand bleibt die Auswahl sichtbar.
                    Text(
                        text = if (selected.isEmpty()) "Keine Auswahl (Sonstiges)" else selected.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Zuordnung zuklappen" else "Zuordnung aufklappen"
                )
            }
            if (expanded) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sampleTrackables.forEach { name ->
                        FilterChip(
                            selected = name in selected,
                            onClick = { onToggleTrackable(name) },
                            label = { Text(name) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SaveResultCard(lines: List<String>) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Prototyp: nichts wurde gespeichert", style = MaterialTheme.typography.labelLarge)
            lines.forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun AddBlockDialog(
    availableBlocks: List<BlockType>,
    onAdd: (BlockType) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Baustein hinzufügen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (availableBlocks.isEmpty()) {
                    Text("Alle Bausteine sind bereits in der Maske.")
                }
                availableBlocks.forEach { type ->
                    TextButton(onClick = { onAdd(type) }) { Text(type.title) }
                }
                Text(
                    "Weitere Bausteine (z. B. Auslöser, Symptome) folgen später.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Schließen") }
        }
    )
}

/** Rückfrage vor dem Entfernen, damit ein versehentlicher Klick nichts zerstört. */
@Composable
private fun ConfirmRemoveDialog(
    blockTitle: String,
    hasInput: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Baustein „$blockTitle“ entfernen?") },
        text = {
            val inputWarning = if (hasInput) " Deine aktuellen Eingaben in diesem Baustein gehen verloren." else ""
            Text(
                "Der Baustein verschwindet aus dieser Maske. " +
                        "Bereits gespeicherte Einträge bleiben erhalten." + inputWarning
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Entfernen") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun MigraineCapturePrototypeScreenPreview() {
    HealthAppTheme {
        MigraineCapturePrototypeScreen()
    }
}
