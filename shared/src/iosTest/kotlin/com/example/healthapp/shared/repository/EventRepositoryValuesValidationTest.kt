package com.example.healthapp.shared.repository

import androidx.room.Room
import com.example.healthapp.shared.catalog.EventBlockCatalog
import com.example.healthapp.shared.data.HealthDatabase
import com.example.healthapp.shared.data.createHealthDatabase
import com.example.healthapp.shared.data.event.EventDefinitionEntity
import com.example.healthapp.shared.data.event.EventType
import com.example.healthapp.shared.data.event.field.ConfirmedValue
import com.example.healthapp.shared.data.event.field.FieldJson
import com.example.healthapp.shared.data.event.field.FieldValue
import com.example.healthapp.shared.data.event.field.InvalidEventValuesException
import com.example.healthapp.shared.data.event.field.MeasurementUnit
import com.example.healthapp.shared.data.event.field.NumberValue
import com.example.healthapp.shared.data.event.field.TermsValue
import com.example.healthapp.shared.data.event.field.ValidationProblemType
import com.example.healthapp.shared.data.trackable.TrackableEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Das Repository prüft `valuesJson` vor dem Speichern gegen die Definition.
 * Die Tests nutzen die echten Katalogvorlagen (Blutdruck, Medikamenteneinnahme) als Definitionen.
 */
class EventRepositoryValuesValidationTest {

    private val trackableId = "trackable-a"
    private val bloodPressureId = "definition-blood-pressure"
    private val medicationId = "definition-medication"
    private val noteDefinitionId = "definition-note"
    private val createdAt = Instant.fromEpochSeconds(1_700_000_000)
    private val occurredAt = Instant.fromEpochSeconds(1_700_000_600)

    private val fixedClock = object : Clock {
        override fun now(): Instant = Instant.fromEpochSeconds(1_700_001_200)
    }

    private lateinit var database: HealthDatabase
    private lateinit var repository: EventRepository

    @BeforeTest
    fun setUp() = runBlocking {
        database = createHealthDatabase(Room.inMemoryDatabaseBuilder<HealthDatabase>())
        repository = EventRepository(database, fixedClock)

        val dao = database.eventDefinitionDao()
        dao.insert(checkNotNull(EventBlockCatalog.findById("blood_pressure")).toEventDefinition(bloodPressureId, createdAt))
        dao.insert(checkNotNull(EventBlockCatalog.findById("medication_intake")).toEventDefinition(medicationId, createdAt))
        // Eine Definition ohne Felder, so wie bisher alle angelegt wurden
        dao.insert(
            EventDefinitionEntity(
                id = noteDefinitionId, name = "Ohne Felder", eventType = EventType.GENERAL,
                fieldsJson = "[]", isPredefined = false, updatedAt = createdAt
            )
        )
        database.trackableDao().insert(TrackableEntity(trackableId, "Kreislauf", false, null, createdAt))
    }

    @AfterTest
    fun tearDown() {
        database.close()
    }

    private fun draft(definitionId: String, values: Map<String, FieldValue>) = draftWithJson(
        definitionId, FieldJson.encodeValues(values)
    )

    private fun draftWithJson(definitionId: String, valuesJson: String) = EventDraft(
        sourceQuickNoteId = null,
        definitionId = definitionId,
        note = null,
        occurredAt = occurredAt,
        trackableIds = listOf(trackableId),
        valuesJson = valuesJson
    )

    private suspend fun countEvents() = database.eventDao().observeAll().first().size

    private val systolic = NumberValue(120.0, MeasurementUnit.MILLIMETER_MERCURY)
    private val diastolic = NumberValue(80.0, MeasurementUnit.MILLIMETER_MERCURY)

    // Test 1: Blutdruck mit nur einem Wert wird abgelehnt, es bleibt nichts zurück
    @Test
    fun bloodPressure_withOnlyOneValue_isRejected() = runBlocking<Unit> {
        val exception = assertFailsWith<InvalidEventValuesException> {
            repository.saveDirectEvent(draft(bloodPressureId, mapOf("systolic" to systolic)))
        }

        assertEquals(listOf("diastolic" to ValidationProblemType.REQUIRED_MISSING), exception.problems.map { it.fieldId to it.type })
        assertEquals(0, countEvents())
    }

    // Test 2: Blutdruck mit beiden Werten wird gespeichert, der Puls ist freiwillig
    @Test
    fun bloodPressure_withBothValues_isSaved() = runBlocking {
        repository.saveDirectEvent(draft(bloodPressureId, mapOf("systolic" to systolic, "diastolic" to diastolic)))

        assertEquals(1, countEvents())
    }

    // Test 3: Eine Dosierung als Zahl ohne Einheit wird abgelehnt
    @Test
    fun medicationDose_withoutUnit_isRejected() = runBlocking<Unit> {
        val values = mapOf("medication" to TermsValue(listOf("Ibuprofen")), "dose" to NumberValue(400.0))

        val exception = assertFailsWith<InvalidEventValuesException> {
            repository.saveDirectEvent(draft(medicationId, values))
        }

        assertEquals(listOf("dose" to ValidationProblemType.UNIT_MISSING), exception.problems.map { it.fieldId to it.type })
        assertEquals(0, countEvents())
    }

    // Test 4: Ohne Dosierung und mit vollständiger Dosierung ist die Einnahme gültig
    @Test
    fun medicationIntake_withoutDose_andWithCompleteDose_areSaved() = runBlocking {
        val name = "medication" to TermsValue(listOf("Ibuprofen"))
        repository.saveDirectEvent(draft(medicationId, mapOf(name)))
        repository.saveDirectEvent(
            draft(medicationId, mapOf(name, "dose" to NumberValue(2.0, MeasurementUnit.DOSE_TABLETS)))
        )

        assertEquals(2, countEvents())
    }

    // Test 5: Eine Medikamenteneinnahme ohne Namen wird abgelehnt, auch wenn die Dosierung vollständig ist
    @Test
    fun medicationIntake_withoutName_isRejected() = runBlocking<Unit> {
        assertFailsWith<InvalidEventValuesException> {
            repository.saveDirectEvent(
                draft(medicationId, mapOf("dose" to NumberValue(2.0, MeasurementUnit.DOSE_TABLETS)))
            )
        }
        assertEquals(0, countEvents())
    }

    // Test 6: Der unbeantwortete Anfangszustand ist gültig. Ein Baustein ohne Werte ist kein Fehler.
    @Test
    fun unansweredBlock_isNotAnError() = runBlocking {
        repository.saveDirectEvent(draftWithJson(bloodPressureId, "{}").copy(note = "Nur eine Notiz"))

        assertEquals(1, countEvents())
    }

    // Test 7: Werte für Felder, die die Definition nicht kennt, werden abgelehnt
    @Test
    fun valuesForUnknownField_areRejected() = runBlocking<Unit> {
        val exception = assertFailsWith<InvalidEventValuesException> {
            repository.saveDirectEvent(draft(noteDefinitionId, mapOf("x" to ConfirmedValue)))
        }

        assertEquals(listOf(ValidationProblemType.UNKNOWN_FIELD), exception.problems.map { it.type })
    }

    // Test 8: Das alte, nicht typisierte Format wird abgelehnt und nicht stillschweigend gespeichert
    @Test
    fun legacyValuesFormat_isRejected() = runBlocking<Unit> {
        assertFailsWith<IllegalArgumentException> {
            repository.saveDirectEvent(draftWithJson(bloodPressureId, """{"systolic":120}"""))
        }
        assertEquals(0, countEvents())
    }

    // Test 9: Ist ein Event einer Liste ungültig, wird nichts gespeichert (eine Transaktion)
    @Test
    fun invalidEventInList_rollsBackWholeSave() = runBlocking<Unit> {
        val valid = draft(bloodPressureId, mapOf("systolic" to systolic, "diastolic" to diastolic))
        val invalid = draft(bloodPressureId, mapOf("systolic" to systolic))

        assertFailsWith<InvalidEventValuesException> {
            repository.saveEventDrafts(listOf(valid, invalid), sourceQuickNoteId = null)
        }

        assertEquals(0, countEvents(), "Auch das gültige Event darf nicht zurückbleiben.")
    }
}
