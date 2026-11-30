package com.example.healthapp.shared.repository

import androidx.room.Room
import com.example.healthapp.shared.data.HealthDatabase
import com.example.healthapp.shared.data.createHealthDatabase
import com.example.healthapp.shared.data.event.EventDefinitionEntity
import com.example.healthapp.shared.data.event.EventType
import com.example.healthapp.shared.data.event.SystemEventDefinitionIds.FREE_TEXT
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
 * Integrationstests für `saveEventDrafts`: ein Erfassungsvorgang, optional mit QuickNote als Herkunft.
 * Sie laufen wie die übrigen Repository-Tests auf einer In-Memory-Datenbank (iOS-Simulator).
 */
class EventRepositorySaveEventDraftsTest {

    private val quickNoteId = "quick-note-1"
    private val definitionId = "definition-1"
    private val trackableAId = "trackable-a"
    private val enteredAt = Instant.fromEpochSeconds(1_700_000_000)
    private val occurredAt = Instant.fromEpochSeconds(1_700_000_600)
    private val saveTime = Instant.fromEpochSeconds(1_700_001_200)

    // Feste Uhr, damit der Speicherzeitpunkt im Test genau bekannt ist.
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
                fieldsJson = "[]",
                isPredefined = false,
                updatedAt = enteredAt
            )
        )
        database.trackableDao().insert(TrackableEntity(trackableAId, "Migräne", false, null, enteredAt))
        database.quickNoteDao().insert(QuickNoteEntity(quickNoteId, "Kopfschmerzen", enteredAt, enteredAt))
    }

    @AfterTest
    fun tearDown() {
        database.close()
    }

    // sourceQuickNoteId im Draft: null = in der Maske neu ergänzt, sonst stammt der Inhalt aus der QuickNote
    private fun draft(
        sourceQuickNoteId: String? = null,
        trackableIds: List<String> = listOf(trackableAId),
        note: String? = null
    ) = EventDraft(
        sourceQuickNoteId = sourceQuickNoteId,
        definitionId = definitionId,
        note = note,
        occurredAt = occurredAt,
        durationMinutes = null,
        trackableIds = trackableIds
    )

    private suspend fun countEvents() = database.eventDao().observeAll().first().size

    private suspend fun quickNoteStillExists() =
        database.quickNoteDao().getById(quickNoteId) != null

    // Test 1: Gemischter Vorgang: ein Draft aus der QuickNote, einer neu ergänzt
    @Test
    fun saveEventDrafts_mixedDraftsWithQuickNote_storesAllWithQuickNoteTimeAndDeletesQuickNote() = runBlocking {
        repository.saveEventDrafts(
            listOf(
                draft(sourceQuickNoteId = quickNoteId, note = "Kopfschmerzen"),
                draft(sourceQuickNoteId = null, note = "Nachträglich ergänzt")
            ),
            sourceQuickNoteId = quickNoteId
        )

        val events = database.eventDao().observeAll().first()
        assertEquals(2, events.size)
        assertTrue(events.all { it.recordedAt == enteredAt }, "recordedAt ist der Eingabezeitpunkt der QuickNote.")
        assertEquals(2, database.eventTrackableDao().observeEventsForTrackable(trackableAId).first().size)
        assertTrue(!quickNoteStillExists(), "Die QuickNote wird nach dem Speichern gelöscht.")
    }

    // Test 2: Ohne QuickNote, alle Events teilen sich den Speicherzeitpunkt
    @Test
    fun saveEventDrafts_withoutQuickNote_usesSaveTimeAndKeepsOtherQuickNotes() = runBlocking {
        repository.saveEventDrafts(listOf(draft(), draft()), sourceQuickNoteId = null)

        val events = database.eventDao().observeAll().first()
        assertEquals(2, events.size)
        assertTrue(events.all { it.recordedAt == saveTime }, "recordedAt ist der Speicherzeitpunkt.")
        assertTrue(quickNoteStillExists(), "Eine fremde QuickNote bleibt unberührt.")
    }

    // Test 3: Fehler beim zweiten Draft -> nichts bleibt, die QuickNote bleibt erhalten
    @Test
    fun saveEventDrafts_secondDraftFails_rollsBackEverythingAndKeepsQuickNote() = runBlocking {
        val invalidDraft = draft().copy(definitionId = "gibt-es-nicht")

        assertFailsWith<IllegalArgumentException> {
            repository.saveEventDrafts(listOf(draft(), invalidDraft), sourceQuickNoteId = quickNoteId)
        }

        assertEquals(0, countEvents())
        assertEquals(0, database.eventTrackableDao().observeEventsForTrackable(trackableAId).first().size)
        assertTrue(quickNoteStillExists(), "Die QuickNote muss bei einem Fehler erhalten bleiben.")
    }

    // Test 4: "Sonstiges" wird im ersten Draft angelegt, der zweite scheitert -> "Sonstiges" darf nicht bleiben
    @Test
    fun saveEventDrafts_failureAfterOtherTrackableCreated_rollsBackOtherTrackable() = runBlocking {
        val invalidDraft = draft().copy(definitionId = "gibt-es-nicht")

        assertFailsWith<IllegalArgumentException> {
            repository.saveEventDrafts(listOf(draft(trackableIds = emptyList()), invalidDraft), sourceQuickNoteId = null)
        }

        assertNull(database.trackableDao().getById(OTHER), "Sonstiges muss mit zurückgerollt werden.")
        assertEquals(0, countEvents())
    }

    // Test 5: Leere Trackable-Liste bedeutet bewusst "Sonstiges"
    @Test
    fun saveEventDrafts_emptyTrackableList_assignsOther() = runBlocking {
        repository.saveEventDrafts(listOf(draft(trackableIds = emptyList())), sourceQuickNoteId = null)

        assertNotNull(database.trackableDao().getById(OTHER))
        assertEquals(1, database.eventTrackableDao().observeEventsForTrackable(OTHER).first().size)
    }

    // Test 6: Eingabefehler, bei denen gar nichts geschrieben werden darf
    @Test
    fun saveEventDrafts_invalidInput_throwsAndWritesNothing() = runBlocking {
        // leere Liste
        assertFailsWith<IllegalArgumentException> {
            repository.saveEventDrafts(emptyList(), sourceQuickNoteId = quickNoteId)
        }
        // QuickNote existiert nicht
        assertFailsWith<IllegalArgumentException> {
            repository.saveEventDrafts(listOf(draft()), sourceQuickNoteId = "gibt-es-nicht")
        }
        // Draft nennt eine andere QuickNote als der Vorgang
        assertFailsWith<IllegalArgumentException> {
            repository.saveEventDrafts(listOf(draft(sourceQuickNoteId = "andere-quick-note")), sourceQuickNoteId = quickNoteId)
        }
        // Draft nennt eine QuickNote, der Vorgang hat aber keine
        assertFailsWith<IllegalArgumentException> {
            repository.saveEventDrafts(listOf(draft(sourceQuickNoteId = quickNoteId)), sourceQuickNoteId = null)
        }

        assertEquals(0, countEvents())
        assertTrue(quickNoteStillExists())
    }

    // Test 7: Freitext-Definition wird beim ersten Freitext-Event angelegt, Event verweist darauf
    @Test
    fun saveEventDrafts_freeTextDraft_createsFreeTextDefinitionOnDemand() = runBlocking {
        assertNull(database.eventDefinitionDao().getById(FREE_TEXT), "Vorher gibt es die Definition nicht.")

        repository.saveEventDrafts(
            listOf(draft(note = "Heute war ein schwerer Tag").copy(definitionId = FREE_TEXT)),
            sourceQuickNoteId = null
        )

        val definition = assertNotNull(database.eventDefinitionDao().getById(FREE_TEXT))
        assertEquals("Notiz", definition.name)
        assertEquals(EventType.GENERAL, definition.eventType)
        assertEquals("[]", definition.fieldsJson)
        assertTrue(definition.isPredefined)
        val event = database.eventDao().observeAll().first().single()
        assertEquals(FREE_TEXT, event.definitionId)
        assertEquals("Heute war ein schwerer Tag", event.note)
    }

    // Test 8: Mehrfaches Speichern legt die Freitext-Definition nur einmal an
    @Test
    fun saveEventDrafts_freeTextTwice_keepsSingleDefinition() = runBlocking {
        val freeTextDraft = draft(note = "Notiz").copy(definitionId = FREE_TEXT)

        repository.saveEventDrafts(listOf(freeTextDraft), sourceQuickNoteId = null)
        repository.saveEventDrafts(listOf(freeTextDraft), sourceQuickNoteId = null)

        assertEquals(2, countEvents())
        val freeTextDefinitions = database.eventDefinitionDao().observeAll().first()
            .filter { it.id == FREE_TEXT }
        assertEquals(1, freeTextDefinitions.size)
    }
}
