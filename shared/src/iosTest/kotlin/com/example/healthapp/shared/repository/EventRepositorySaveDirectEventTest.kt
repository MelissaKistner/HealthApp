package com.example.healthapp.shared.repository

import androidx.room.Room
import com.example.healthapp.shared.data.HealthDatabase
import com.example.healthapp.shared.data.createHealthDatabase
import com.example.healthapp.shared.data.event.EventDefinitionEntity
import com.example.healthapp.shared.data.event.EventType
import com.example.healthapp.shared.data.event.field.DurationFieldDefinition
import com.example.healthapp.shared.data.event.field.DurationValue
import com.example.healthapp.shared.data.event.field.FieldJson
import com.example.healthapp.shared.data.event.field.ScaleFieldDefinition
import com.example.healthapp.shared.data.event.field.ScaleValue
import com.example.healthapp.shared.data.quicknote.QuickNoteEntity
import com.example.healthapp.shared.data.trackable.SystemTrackableIds.OTHER
import com.example.healthapp.shared.data.trackable.TrackableEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Integrationstests für `saveDirectEvent` (direkt erfasstes Event ohne QuickNote).
 * Sie laufen wie die übrigen Repository-Tests auf einer In-Memory-Datenbank (iOS-Simulator).
 */
class EventRepositorySaveDirectEventTest {

    private val definitionId = "definition-1"
    private val archivedDefinitionId = "definition-archived"
    private val trackableAId = "trackable-a"
    private val trackableBId = "trackable-b"
    private val createdAt = Instant.fromEpochSeconds(1_700_000_000)
    private val occurredAt = Instant.fromEpochSeconds(1_700_000_600)
    private val saveTime = Instant.fromEpochSeconds(1_700_001_200)

    // Feste Uhr, damit der Erfassungszeitpunkt (recordedAt) im Test genau bekannt ist.
    private val fixedClock = object : Clock {
        override fun now(): Instant = saveTime
    }

    private lateinit var database: HealthDatabase
    private lateinit var repository: EventRepository

    @BeforeTest
    fun setUp() = runBlocking {
        database = createHealthDatabase(Room.inMemoryDatabaseBuilder<HealthDatabase>())
        repository = EventRepository(database, fixedClock)

        database.eventDefinitionDao().insert(
            EventDefinitionEntity(
                id = definitionId,
                name = "Kopfschmerzen",
                eventType = EventType.SYMPTOM,
                // Eine Skala und eine Dauer: Die Werte im Draft müssen dazu passen
                fieldsJson = FieldJson.encodeFields(
                    listOf(
                        ScaleFieldDefinition("intensity", "Stärke", min = 0, max = 10),
                        DurationFieldDefinition("duration", "Dauer")
                    )
                ),
                isPredefined = false,
                updatedAt = createdAt
            )
        )
        database.eventDefinitionDao().insert(
            EventDefinitionEntity(
                id = archivedDefinitionId,
                name = "Alte Definition",
                eventType = EventType.GENERAL,
                fieldsJson = "[]",
                isPredefined = false,
                archivedAt = createdAt,
                updatedAt = createdAt
            )
        )
        database.trackableDao().insert(TrackableEntity(trackableAId, "Migräne", false, null, createdAt))
        database.trackableDao().insert(TrackableEntity(trackableBId, "Schlaf", false, null, createdAt))
    }

    @AfterTest
    fun tearDown() {
        database.close()
    }

    private fun directDraft(trackableIds: List<String>) = EventDraft(
        sourceQuickNoteId = null,
        definitionId = definitionId,
        note = "Seit dem Morgen",
        occurredAt = occurredAt,
        trackableIds = trackableIds,
        valuesJson = FieldJson.encodeValues(
            mapOf("intensity" to ScaleValue(7), "duration" to DurationValue(120))
        )
    )

    private suspend fun countEvents() = database.eventDao().observeAll().first().size

    private suspend fun countLinks(trackableId: String) =
        database.eventTrackableDao().observeEventsForTrackable(trackableId).first().size

    private suspend fun assertNothingWritten() {
        assertEquals(0, countEvents(), "Es dürfen keine Events zurückbleiben.")
        assertEquals(0, countLinks(trackableAId), "Keine Verknüpfungen zu Trackable A.")
        assertEquals(0, countLinks(trackableBId), "Keine Verknüpfungen zu Trackable B.")
        assertEquals(0, countLinks(OTHER), "Keine Verknüpfungen zu Sonstiges.")
    }

    // Test 1: Erfolgsfall, alle Felder des Drafts landen im Event
    @Test
    fun saveDirectEvent_validDraft_storesEventWithAllValuesAndLinks() = runBlocking {
        repository.saveDirectEvent(directDraft(listOf(trackableAId, trackableBId)))

        val event = database.eventDao().observeAll().first().single()
        assertEquals(definitionId, event.definitionId)
        assertEquals(occurredAt, event.occurredAt)
        assertEquals(saveTime, event.recordedAt, "recordedAt ist bei direkter Erfassung der Speicherzeitpunkt.")
        assertEquals("Seit dem Morgen", event.note)
        // Die Dauer steht als DurationValue in den Werten
        assertEquals(
            mapOf("intensity" to ScaleValue(7), "duration" to DurationValue(120)),
            FieldJson.decodeValues(event.valuesJson)
        )
        assertEquals(setOf(trackableAId, trackableBId), database.eventTrackableDao().getTrackableIdsForEvent(event.id).toSet())
    }

    // Test 2: Ein Draft aus einer QuickNote gehört nicht in diesen Weg
    @Test
    fun saveDirectEvent_draftFromQuickNote_throwsAndWritesNothing() = runBlocking {
        val draftFromQuickNote = directDraft(listOf(trackableAId)).copy(sourceQuickNoteId = "quick-note-1")

        assertFailsWith<IllegalArgumentException> {
            repository.saveDirectEvent(draftFromQuickNote)
        }

        assertNothingWritten()
    }

    // Test 3: Eine vorhandene QuickNote bleibt bei direkter Erfassung unberührt
    @Test
    fun saveDirectEvent_leavesExistingQuickNotesUntouched() = runBlocking {
        database.quickNoteDao().insert(QuickNoteEntity("quick-note-1", "Offene Notiz", createdAt, createdAt))

        repository.saveDirectEvent(directDraft(listOf(trackableAId)))

        assertNotNull(database.quickNoteDao().getById("quick-note-1"))
        // Testfunktionen müssen Unit zurückgeben, assertNotNull liefert aber den Wert zurück
        Unit
    }

    // Test 4: Keine Definition gewählt
    @Test
    fun saveDirectEvent_withoutDefinition_throwsAndWritesNothing() = runBlocking {
        assertFailsWith<IllegalArgumentException> {
            repository.saveDirectEvent(directDraft(listOf(trackableAId)).copy(definitionId = null))
        }

        assertNothingWritten()
    }

    // Test 5: Definition existiert nicht
    @Test
    fun saveDirectEvent_unknownDefinition_throwsAndWritesNothing() = runBlocking {
        assertFailsWith<IllegalArgumentException> {
            repository.saveDirectEvent(directDraft(listOf(trackableAId)).copy(definitionId = "gibt-es-nicht"))
        }

        assertNothingWritten()
    }

    // Test 6: Archivierte Definition darf nicht mehr verwendet werden
    @Test
    fun saveDirectEvent_archivedDefinition_throwsAndWritesNothing() = runBlocking {
        assertFailsWith<IllegalArgumentException> {
            repository.saveDirectEvent(directDraft(listOf(trackableAId)).copy(definitionId = archivedDefinitionId))
        }

        assertNothingWritten()
    }

    // Test 7: Unbekanntes Trackable, auch wenn ein gültiges dabei ist
    @Test
    fun saveDirectEvent_unknownTrackable_throwsAndWritesNothing() = runBlocking {
        val exception = assertFailsWith<IllegalArgumentException> {
            repository.saveDirectEvent(directDraft(listOf(trackableAId, "gibt-es-nicht")))
        }

        assertTrue(exception.message.orEmpty().contains("gibt-es-nicht"))
        assertNothingWritten()
    }

    // Test 8: Leere Trackable-Liste bedeutet bewusst "Sonstiges", das dabei angelegt wird
    @Test
    fun saveDirectEvent_emptyTrackableList_assignsOther() = runBlocking {
        repository.saveDirectEvent(directDraft(emptyList()))

        assertNotNull(database.trackableDao().getById(OTHER))
        assertEquals(1, countLinks(OTHER))
        assertEquals(1, countEvents())
    }

    // Test 9: "Sonstiges" wird angelegt, danach scheitert das Speichern -> "Sonstiges" darf nicht bleiben
    @Test
    fun saveDirectEvent_failureAfterOtherTrackableCreated_rollsBackOtherTrackable() = runBlocking {
        assertFailsWith<IllegalArgumentException> {
            repository.saveDirectEvent(directDraft(listOf(OTHER, "gibt-es-nicht")))
        }

        assertNull(database.trackableDao().getById(OTHER), "Sonstiges muss mit zurückgerollt werden.")
        assertNothingWritten()
    }

    // Test 10: Doppelte Trackable-IDs ergeben nur eine Verknüpfung
    @Test
    fun saveDirectEvent_duplicateTrackableIds_createsSingleLink() = runBlocking {
        repository.saveDirectEvent(directDraft(listOf(trackableAId, trackableAId)))

        assertEquals(1, countLinks(trackableAId))
    }
}
