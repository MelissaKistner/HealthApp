package com.example.healthapp.shared.repository

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.example.healthapp.shared.data.HealthDatabase
import com.example.healthapp.shared.data.event.EventDefinitionEntity
import com.example.healthapp.shared.data.event.EventEntity
import com.example.healthapp.shared.data.event.EventTrackableEntity
import com.example.healthapp.shared.data.event.EventType
import com.example.healthapp.shared.data.event.field.EventValuesValidator
import com.example.healthapp.shared.data.trackable.SystemTrackableIds.OTHER
import com.example.healthapp.shared.data.trackable.TrackableEntity
import com.example.healthapp.shared.data.event.SystemEventDefinitionIds.FREE_TEXT
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class EventRepository(private val database: HealthDatabase, private val clock: Clock = Clock.System) {
    private val quickNoteDao = database.quickNoteDao()
    private val trackableDao = database.trackableDao()
    private val eventDao = database.eventDao()
    private val eventDefinitionDao = database.eventDefinitionDao()
    private val eventTrackableDao = database.eventTrackableDao()
    /*
    Greift auf die festgelegte ID von "Sonstiges" zu und checkt, ob es das Trackable schon gibt. Wenn nicht, wird es angelegt.
    TODO Wichtig: "Sonstiges" als Namen überdenken. Muss endgültig festgelegt werden, weil er in der Datenbank landet
     */
    private suspend fun ensureOtherTrackable() {
        val otherId = OTHER
        if (trackableDao.getById(otherId) == null) {
            trackableDao.insert(TrackableEntity(otherId, "Sonstiges", true, null, clock.now()))
        }

    }
    /*
    Der Name "Notiz" wird in der Datenbank gespeichert und ist der Anzeigename (Beschluss 30.11.2026).
    Für Mehrsprachigkeit später aus String-Ressourcen anhand der festen System-ID ersetzen,
    siehe docs/DATA_MODEL.md, Abschnitt 8.
     */
    private suspend fun ensureFreeTextDefinition() {
        if (eventDefinitionDao.getById(FREE_TEXT) == null) {
            eventDefinitionDao.insert(
                EventDefinitionEntity(
                    id = FREE_TEXT,
                    name = "Notiz",
                    eventType = EventType.GENERAL,
                    fieldsJson = "[]",
                    isPredefined = true,
                    updatedAt = clock.now()
                ))
        }

    }
    /*
    Nur bei aktiv abgeschlossener Zuordnung aufrufen.
    Es wird gescheckt, ob es ausgewählte Trackables für das Event gibt. Falls das nicht so ist, wird in Sonstiges verschoben, indem die Sonstiges-ID in die Liste kommt.
    Sollte Sonstiges in der Liste aufgewählt sein (also Liste ist nicht leer, aber enthält Sonstiges), wird ebenfalls gecheckt, ob es bereits Sonstiges gibt und ansonsten angelegt.
    Eine leere Liste bedeutet die bewusste Zuordnung zu "Sonstiges".
     */
    private suspend fun resolveTrackableIds(idList: List<String>): List<String> {
        if (idList.isEmpty()) {
            ensureOtherTrackable()
            return listOf(OTHER)
        }
        if (OTHER in idList) {
            ensureOtherTrackable()
        }
        return idList
    }
    @OptIn(ExperimentalUuidApi::class)
    private suspend fun createEvent(
        draft: EventDraft,
        recordedAt: Instant
    ) {
        val definitionId = requireNotNull(draft.definitionId) {
            "Keine Eventdefinition ausgewählt."
        }
        if (definitionId == FREE_TEXT) {
            ensureFreeTextDefinition()
        }
        val definition = requireNotNull(eventDefinitionDao.getById(definitionId)) {
            "Die ausgewählte Eventdefinition existiert nicht."
        }
        require(definition.archivedAt == null) {
            "Die ausgewählte Eventdefinition ist archiviert."
        }
        // Die Werte müssen zur Definition passen (z. B. Blutdruck nur mit beiden Werten, Dosierung nur mit Einheit).
        // Die Prüfung steht vor dem Speichern und bricht innerhalb der Transaktion alles ab.
        EventValuesValidator.requireValid(definition.fieldsJson, draft.valuesJson)
        val uuid: String = Uuid.random().toString()
        val event = EventEntity(
            id = uuid,
            definitionId = definitionId,
            occurredAt = draft.occurredAt,
            recordedAt = recordedAt,
            note = draft.note,
            updatedAt = clock.now(),
            valuesJson = draft.valuesJson
        )
        val ids = resolveTrackableIds(draft.trackableIds).distinct()
        // Explizit prüfen, statt sich auf den Fremdschlüssel der Datenbank zu verlassen
        ids.forEach { id ->
            requireNotNull(trackableDao.getById(id)) {
                "Das ausgewählte Trackable existiert nicht (ID: $id)."
            }
        }
        eventDao.insert(event)
        ids.forEach { id ->
            val link = EventTrackableEntity(
                eventId = event.id,
                trackableId = id
            )
            eventTrackableDao.insert(link)
        }

    }
    suspend fun saveEventsFromQuickNote(quickNoteId: String,
                                drafts: List<EventDraft>) {
        require(drafts.isNotEmpty()) {
            "Es wurden keine Events zum Speichern übergeben."
        }
        database.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                val quickNote = requireNotNull(quickNoteDao.getById(quickNoteId)) {
                    "QuickNote existiert nicht"
                }
                drafts.forEach { draft ->
                    require(draft.sourceQuickNoteId == quickNoteId) {
                        "Der EventDraft gehört nicht zu dieser QuickNote."
                    }
                    createEvent(draft, quickNote.enteredAt)
                }
                val deletedCount = quickNoteDao.deleteById(quickNoteId)
                check(deletedCount == 1) {
                    "Die ursprüngliche Quicknote konnte nicht gelöscht werden."
                }
            }
        }


    }
    /*
    Speichert einen ganzen Erfassungsvorgang (z. B. die Trackable-Maske) in einer einzigen Transaktion.
    Mit sourceQuickNoteId: Der Vorgang verarbeitet diese QuickNote. Alle Events bekommen deren Eingabezeitpunkt als
    recordedAt, und die QuickNote wird als Letztes gelöscht. Dabei ist egal, ob der Inhalt eines Drafts aus der QuickNote
    stammt oder in der Maske neu ergänzt wurde.
    Ohne sourceQuickNoteId (null): Direkte Erfassung, recordedAt ist der Speicherzeitpunkt (für alle Events derselbe).
    Scheitert irgendein Schritt, wird nichts gespeichert und die QuickNote bleibt erhalten.
     */
    suspend fun saveEventDrafts(drafts: List<EventDraft>, sourceQuickNoteId: String?) {
        require(drafts.isNotEmpty()) {
            "Es wurden keine Events zum Speichern übergeben."
        }
        // Ein Draft darf keine andere QuickNote als Herkunft angeben als der Vorgang.
        // Ein Draft ohne Herkunft (neu in der Maske ergänzt) ist erlaubt.
        drafts.forEach { draft ->
            require(draft.sourceQuickNoteId == null || draft.sourceQuickNoteId == sourceQuickNoteId) {
                "Der EventDraft gehört zu einer anderen QuickNote."
            }
        }
        database.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                val recordedAt = if (sourceQuickNoteId == null) {
                    clock.now()
                } else {
                    val quickNote = requireNotNull(quickNoteDao.getById(sourceQuickNoteId)) {
                        "QuickNote existiert nicht"
                    }
                    quickNote.enteredAt
                }
                drafts.forEach { draft ->
                    createEvent(draft, recordedAt)
                }
                if (sourceQuickNoteId != null) {
                    val deletedCount = quickNoteDao.deleteById(sourceQuickNoteId)
                    check(deletedCount == 1) {
                        "Die ursprüngliche Quicknote konnte nicht gelöscht werden."
                    }
                }
            }
        }
    }
    suspend fun saveDirectEvent(draft: EventDraft) {
        require(draft.sourceQuickNoteId == null) {
            "EventDraft entstammt einer QuickNote."
        }
        database.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                createEvent(draft, clock.now())
            }
        }
    }
    suspend fun saveDirectEvents(drafts: List<EventDraft>) {
        require(drafts.isNotEmpty()) {
            "EventDrafts Liste ist leer."
        }
        drafts.forEach { draft ->
            require(draft.sourceQuickNoteId == null) {
                "Das Event stammt aus einer QuickNote."
            }
        }
        database.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                val recordedAt = clock.now()
                drafts.forEach { draft ->
                    createEvent(draft, recordedAt)

                }
            }
        }
    }
}