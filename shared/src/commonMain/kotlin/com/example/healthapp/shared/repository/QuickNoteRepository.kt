package com.example.healthapp.shared.repository

import com.example.healthapp.shared.data.HealthDatabase
import com.example.healthapp.shared.data.quicknote.QuickNoteEntity
import kotlinx.coroutines.flow.Flow
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid


/*
database greift auf die HealtDataBase zu und stellt das Dao bereit, clock für das gesamte Repo die Systenuhr zur Verfügung
 */
class QuickNoteRepository(private val database: HealthDatabase, private val clock: Clock = Clock.System) {
    private val quickNoteDao = database.quickNoteDao()
    /*
    Flow Liste der Quicknotes
     */
    val quickNotes: Flow<List<QuickNoteEntity>> = quickNoteDao.observeAll()

    /*
    Macht aus der Eingabe eine Quicknote; cleanedText entfernt voran- oder nachgestellte Leerzeichen (Fallback: Falls das Ergebnis leer ist, wird abgebrochen und keine Quicknote erstellt.
    Erstellt UUID und Timestamp vom Moment der Erstellung basierend auf der Systemuhr. Ruft das Dao auf und fügt eine neue Quicknote hinzu.
     */
    @OptIn(ExperimentalUuidApi::class)
    suspend fun addQuickNote(text: String) {
        val cleanedText = text.trim()
        if (cleanedText.isBlank()) {
            return
        }
        val id: String = Uuid.random().toString()
        val timeStamp: Instant = clock.now()
        quickNoteDao.insert(
            quickNote = QuickNoteEntity(id, cleanedText, timeStamp, timeStamp)
        )

    }
    /*
    Für den Abgleich mit bereits gespeicherten Quicknote-Vorlagen: Leerzeichen werden entfernt (vorne, hinten, mehrere in der Mitte werden durch einzelne ersetzt), alles wird mit Kleinbuchstaben gespeichert
    Dieser normalisierte String wird zurückgegeben
     */
    private fun normalizeTerm(text: String): String {
        val normalized = text.trim().lowercase().replace("\\s+".toRegex(), " ")
        return normalized
    }
}