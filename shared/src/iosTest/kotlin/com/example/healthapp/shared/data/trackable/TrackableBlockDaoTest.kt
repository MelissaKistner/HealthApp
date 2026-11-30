package com.example.healthapp.shared.data.trackable

import androidx.room.Room
import androidx.room.execSQL
import androidx.room.useWriterConnection
import com.example.healthapp.shared.data.HealthDatabase
import com.example.healthapp.shared.data.createHealthDatabase
import com.example.healthapp.shared.data.event.EventDefinitionEntity
import com.example.healthapp.shared.data.event.EventType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Tests für `TrackableBlockDao` auf einer In-Memory-Datenbank (iOS-Simulator).
 * Geprüft werden Reihenfolge, Entfernen und die beiden Fremdschlüssel (CASCADE und RESTRICT).
 */
class TrackableBlockDaoTest {

    private val trackableId = "trackable-migraene"
    private val otherTrackableId = "trackable-allergie"
    private val painId = "definition-schmerz"
    private val medicationId = "definition-medikament"
    private val sleepId = "definition-schlaf"
    private val createdAt = Instant.fromEpochSeconds(1_700_000_000)
    private val changedAt = Instant.fromEpochSeconds(1_700_000_600)

    private lateinit var database: HealthDatabase
    private lateinit var blockDao: TrackableBlockDao

    @BeforeTest
    fun setUp() = runBlocking<Unit> {
        database = createHealthDatabase(Room.inMemoryDatabaseBuilder<HealthDatabase>())
        blockDao = database.trackableBlockDao()

        database.trackableDao().insert(TrackableEntity(trackableId, "Migräne", false, null, createdAt))
        database.trackableDao().insert(TrackableEntity(otherTrackableId, "Allergie", false, null, createdAt))
        insertDefinition(painId, "Schmerz")
        insertDefinition(medicationId, "Medikament")
        insertDefinition(sleepId, "Schlaf")
    }

    @AfterTest
    fun tearDown() {
        database.close()
    }

    private suspend fun insertDefinition(id: String, name: String) {
        database.eventDefinitionDao().insert(
            EventDefinitionEntity(
                id = id,
                name = name,
                eventType = EventType.SYMPTOM,
                fieldsJson = "[]",
                isPredefined = false,
                updatedAt = createdAt
            )
        )
    }

    private fun block(forTrackable: String, definitionId: String, position: Int) =
        TrackableBlockEntity(forTrackable, definitionId, position, createdAt)

    // Test 1: Die Bausteine kommen nach `position` sortiert zurück, nicht in Einfügereihenfolge
    @Test
    fun getBlocks_returnsBlocksSortedByPosition() = runBlocking<Unit> {
        blockDao.insert(block(trackableId, sleepId, 2))
        blockDao.insert(block(trackableId, painId, 0))
        blockDao.insert(block(trackableId, medicationId, 1))

        val definitionIds = blockDao.getBlocks(trackableId).map { it.definitionId }

        assertEquals(listOf(painId, medicationId, sleepId), definitionIds)
    }

    // Test 2: Jede Maske sieht nur ihre eigenen Bausteine
    @Test
    fun getBlocks_returnsOnlyBlocksOfRequestedTrackable() = runBlocking<Unit> {
        blockDao.insert(block(trackableId, painId, 0))
        blockDao.insert(block(otherTrackableId, sleepId, 0))

        val definitionIds = blockDao.getBlocks(trackableId).map { it.definitionId }

        assertEquals(listOf(painId), definitionIds)
    }

    // Test 3: Derselbe Baustein kann nicht zweimal in derselben Maske liegen (Primärschlüssel)
    @Test
    fun insert_sameBlockTwice_isRejectedByDatabase() = runBlocking<Unit> {
        blockDao.insert(block(trackableId, painId, 0))

        assertFailsWith<Exception> {
            blockDao.insert(block(trackableId, painId, 1))
        }
    }

    // Test 4: Derselbe Baustein darf in verschiedenen Masken liegen
    @Test
    fun insert_sameDefinitionInDifferentTrackables_isAllowed() = runBlocking<Unit> {
        blockDao.insert(block(trackableId, painId, 0))
        blockDao.insert(block(otherTrackableId, painId, 0))

        assertEquals(1, blockDao.getBlocks(trackableId).size)
        assertEquals(1, blockDao.getBlocks(otherTrackableId).size)
    }

    // Test 5: Gleiche Positionen sind erlaubt (bewusst keine Eindeutigkeitsregel)
    @Test
    fun insert_samePositionTwice_isAllowed() = runBlocking<Unit> {
        blockDao.insert(block(trackableId, painId, 0))
        blockDao.insert(block(trackableId, medicationId, 0))

        assertEquals(2, blockDao.getBlocks(trackableId).size)
    }

    // Test 6: delete entfernt nur den Baustein, die Definition bleibt bestehen
    @Test
    fun delete_removesBlockButKeepsDefinition() = runBlocking<Unit> {
        blockDao.insert(block(trackableId, painId, 0))
        blockDao.insert(block(trackableId, medicationId, 1))

        blockDao.delete(trackableId, painId)

        assertEquals(listOf(medicationId), blockDao.getBlocks(trackableId).map { it.definitionId })
        assertNotNull(database.eventDefinitionDao().getById(painId))
    }

    // Test 7: updatePosition ändert Position und Zeitstempel, aber nur bei diesem Baustein
    @Test
    fun updatePosition_changesPositionAndTimestampOfOneBlock() = runBlocking<Unit> {
        blockDao.insert(block(trackableId, painId, 0))
        blockDao.insert(block(trackableId, medicationId, 1))

        blockDao.updatePosition(trackableId, painId, 5, changedAt)

        val blocks = blockDao.getBlocks(trackableId)
        // Nach der Änderung steht der Schmerz-Baustein hinten
        assertEquals(listOf(medicationId, painId), blocks.map { it.definitionId })
        val changed = blocks.single { it.definitionId == painId }
        assertEquals(5, changed.position)
        assertEquals(changedAt, changed.updatedAt)
        val untouched = blocks.single { it.definitionId == medicationId }
        assertEquals(1, untouched.position)
        assertEquals(createdAt, untouched.updatedAt)
    }

    // Test 8: observeDefinitions liefert die Definitionen in der Reihenfolge der Maske
    @Test
    fun observeDefinitions_returnsDefinitionsInBlockOrder() = runBlocking<Unit> {
        blockDao.insert(block(trackableId, sleepId, 1))
        blockDao.insert(block(trackableId, painId, 0))
        // Dieser Baustein gehört zu einer anderen Maske und darf nicht auftauchen
        blockDao.insert(block(otherTrackableId, medicationId, 0))

        val names = blockDao.observeDefinitions(trackableId).first().map { it.name }

        assertEquals(listOf("Schmerz", "Schlaf"), names)
    }

    // Test 9: Eine Definition, die in einer Maske steckt, kann nicht gelöscht werden (RESTRICT)
    @Test
    fun deleteDefinition_usedInBlock_isRejectedByDatabase() = runBlocking<Unit> {
        blockDao.insert(block(trackableId, painId, 0))

        assertFailsWith<Exception> {
            database.eventDefinitionDao().deleteById(painId)
        }
        assertNotNull(database.eventDefinitionDao().getById(painId))
    }

    // Test 10: Wird ein Trackable gelöscht, verschwinden nur seine Bausteine (CASCADE)
    // Das TrackableDao hat bewusst keine Löschfunktion, daher hier direkt per SQL.
    @Test
    fun deleteTrackable_removesItsBlocksButKeepsDefinitions() = runBlocking<Unit> {
        blockDao.insert(block(trackableId, painId, 0))
        blockDao.insert(block(otherTrackableId, sleepId, 0))

        database.useWriterConnection { transactor ->
            transactor.execSQL("DELETE FROM trackables WHERE id = '$trackableId'")
        }

        assertTrue(blockDao.getBlocks(trackableId).isEmpty())
        assertEquals(1, blockDao.getBlocks(otherTrackableId).size)
        assertNotNull(database.eventDefinitionDao().getById(painId))
    }
}
