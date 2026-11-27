package com.example.healthapp.shared.repository

import androidx.room.Room
import androidx.room.useWriterConnection
import com.example.healthapp.shared.data.HealthDatabase
import com.example.healthapp.shared.data.createHealthDatabase
import com.example.healthapp.shared.data.event.EventDefinitionEntity
import com.example.healthapp.shared.data.event.EventTrackableEntity
import com.example.healthapp.shared.data.event.EventType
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Integrationstests für die Transaktion QuickNote -> Events.
 * Sie laufen auf einer In-Memory-Datenbank (iOS-Simulator), die nach jedem Test verworfen wird.
 */
class EventRepositoryTransactionTest {

    private val quickNoteId = "quick-note-1"
    private val definitionId = "definition-1"
    private val trackableAId = "trackable-a"
    private val trackableBId = "trackable-b"
    private val enteredAt = Instant.fromEpochSeconds(1_700_000_000)
    private val occurredAt = Instant.fromEpochSeconds(1_700_000_600)

    private lateinit var database: HealthDatabase
    private lateinit var repository: EventRepository

    @BeforeTest
    fun setUp() = runBlocking {
        database = createHealthDatabase(Room.inMemoryDatabaseBuilder<HealthDatabase>())
        repository = EventRepository(database)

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
        database.trackableDao().insert(TrackableEntity(trackableBId, "Schlaf", false, null, enteredAt))
        database.quickNoteDao().insert(QuickNoteEntity(quickNoteId, "Kopfschmerzen und Schwindel", enteredAt, enteredAt))
    }

    @AfterTest
    fun tearDown() {
        database.close()
    }

    private fun validDraft(trackableIds: List<String>, note: String? = "Kopfschmerzen") = EventDraft(
        sourceQuickNoteId = quickNoteId,
        definitionId = definitionId,
        note = note,
        occurredAt = occurredAt,
        durationMinutes = null,
        trackableIds = trackableIds
    )

    private suspend fun countEvents() = database.eventDao().observeAll().first().size

    private suspend fun countLinks(trackableId: String) =
        database.eventTrackableDao().observeEventsForTrackable(trackableId).first().size

    private suspend fun quickNoteStillExists() =
        database.quickNoteDao().getById(quickNoteId) != null

    private suspend fun assertNothingWritten() {
        assertEquals(0, countEvents(), "Es dürfen keine Events zurückbleiben.")
        assertEquals(0, countLinks(trackableAId), "Keine Verknüpfungen zu Trackable A.")
        assertEquals(0, countLinks(trackableBId), "Keine Verknüpfungen zu Trackable B.")
        assertEquals(0, countLinks(OTHER), "Keine Verknüpfungen zu Sonstiges.")
        assertTrue(quickNoteStillExists(), "Die QuickNote muss erhalten bleiben.")
    }

    // Test 1: Erfolgreiche Umwandlung in zwei Events
    @Test
    fun saveEventsFromQuickNote_twoEvents_storesEventsAndLinksAndDeletesQuickNote() = runBlocking {
        repository.saveEventsFromQuickNote(
            quickNoteId,
            listOf(
                validDraft(listOf(trackableAId, trackableBId)),
                validDraft(listOf(trackableBId), note = "Schwindel")
            )
        )

        val events = database.eventDao().observeAll().first()
        assertEquals(2, events.size)
        assertTrue(events.all { it.recordedAt == enteredAt }, "recordedAt ist der Eingabezeitpunkt der QuickNote.")
        assertEquals(1, countLinks(trackableAId))
        assertEquals(2, countLinks(trackableBId))
        val linkCount = events.sumOf { database.eventTrackableDao().getTrackableIdsForEvent(it.id).size }
        assertEquals(3, linkCount)
        assertFalse(quickNoteStillExists())
    }

    // Test 2: Fehler beim zweiten Event, nachdem das erste schon eingefügt wurde
    @Test
    fun saveEventsFromQuickNote_secondEventFails_rollsBackEverything() = runBlocking {
        val invalidSecondDraft = validDraft(listOf(trackableAId)).copy(definitionId = "gibt-es-nicht")

        assertFailsWith<IllegalArgumentException> {
            repository.saveEventsFromQuickNote(
                quickNoteId,
                listOf(validDraft(listOf(trackableAId)), invalidSecondDraft)
            )
        }

        assertNothingWritten()
    }

    // Test 3: nicht vorhandene Trackable-ID
    @Test
    fun saveEventsFromQuickNote_unknownTrackable_rollsBackEverything() = runBlocking {
        val exception = assertFailsWith<IllegalArgumentException> {
            repository.saveEventsFromQuickNote(
                quickNoteId,
                listOf(validDraft(listOf(trackableAId, "gibt-es-nicht")))
            )
        }

        assertTrue(exception.message.orEmpty().contains("gibt-es-nicht"))
        assertNothingWritten()
    }

    // Test 4: "Sonstiges" wird im ersten Draft angelegt, der zweite scheitert -> "Sonstiges" darf nicht bleiben
    @Test
    fun saveEventsFromQuickNote_failureAfterOtherTrackableCreated_rollsBackOtherTrackable() = runBlocking {
        val invalidSecondDraft = validDraft(listOf(trackableAId)).copy(definitionId = "gibt-es-nicht")

        assertFailsWith<IllegalArgumentException> {
            repository.saveEventsFromQuickNote(
                quickNoteId,
                listOf(validDraft(emptyList()), invalidSecondDraft)
            )
        }

        assertNull(database.trackableDao().getById(OTHER), "Sonstiges muss mit zurückgerollt werden.")
        assertNothingWritten()
    }

    // Test 5: Leere Trackable-Liste bedeutet bewusst "Sonstiges" (Gegenprobe zu Test 4)
    @Test
    fun saveEventsFromQuickNote_emptyTrackableList_assignsOther() = runBlocking {
        repository.saveEventsFromQuickNote(quickNoteId, listOf(validDraft(emptyList())))

        assertNotNull(database.trackableDao().getById(OTHER))
        assertEquals(1, countLinks(OTHER))
        assertFalse(quickNoteStillExists())
    }

    // Test 6: Eingabefehler, bei denen gar nichts geschrieben werden darf
    @Test
    fun saveEventsFromQuickNote_unknownQuickNoteOrEmptyList_throwsAndWritesNothing() = runBlocking {
        assertFailsWith<IllegalArgumentException> {
            repository.saveEventsFromQuickNote("gibt-es-nicht", listOf(validDraft(listOf(trackableAId))))
        }
        assertFailsWith<IllegalArgumentException> {
            repository.saveEventsFromQuickNote(quickNoteId, emptyList())
        }

        assertNothingWritten()
    }

    // Test 7: Fremdschlüssel-Status zur Laufzeit lesen (statt aus dem Quellcode zu schließen)
    @Test
    fun foreignKeysPragma_isEnabledAtRuntime() = runBlocking {
        val foreignKeysValue = database.useWriterConnection { transactor ->
            transactor.usePrepared("PRAGMA foreign_keys") { statement ->
                statement.step()
                statement.getLong(0)
            }
        }

        assertEquals(1L, foreignKeysValue, "PRAGMA foreign_keys ist nicht aktiv (0 = aus, 1 = an).")
    }

    // Test 8: Die Datenbank selbst lehnt eine Verknüpfung auf ein nicht vorhandenes Trackable ab
    @Test
    fun eventTrackableDao_unknownTrackable_isRejectedByDatabase() = runBlocking {
        repository.saveEventsFromQuickNote(quickNoteId, listOf(validDraft(listOf(trackableAId))))
        val eventId = database.eventDao().observeAll().first().single().id

        assertFailsWith<Exception> {
            database.eventTrackableDao().insert(EventTrackableEntity(eventId, "gibt-es-nicht"))
        }
        // Testfunktionen müssen Unit zurückgeben, assertFailsWith liefert aber die Exception
        Unit
    }
}
