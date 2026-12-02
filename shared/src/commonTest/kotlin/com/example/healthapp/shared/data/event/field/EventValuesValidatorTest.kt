package com.example.healthapp.shared.data.event.field

import com.example.healthapp.shared.catalog.EventBlockCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Der Validator arbeitet mit den JSON-Texten, so wie sie in der Datenbank stehen. Er ist auch für das Bearbeiten gedacht. */
class EventValuesValidatorTest {

    private val bloodPressureFields = FieldJson.encodeFields(checkNotNull(EventBlockCatalog.findById("blood_pressure")).fields)
    private val mmHg = MeasurementUnit.MILLIMETER_MERCURY

    // Test 1: Gültige Werte ergeben keine Probleme
    @Test
    fun validJson_hasNoProblems() {
        val values = FieldJson.encodeValues(
            mapOf("systolic" to NumberValue(120.0, mmHg), "diastolic" to NumberValue(80.0, mmHg))
        )

        assertEquals(emptyList(), EventValuesValidator.validate(bloodPressureFields, values))
    }

    // Test 2: Das Bearbeiten eines vorhandenen Events: Ein Wert wird entfernt, damit fehlt ein Pflichtfeld
    @Test
    fun editedValues_areCheckedTheSameWay() {
        val original = mapOf<String, FieldValue>("systolic" to NumberValue(120.0, mmHg), "diastolic" to NumberValue(80.0, mmHg))
        val edited = original - "diastolic"

        val problems = EventValuesValidator.validate(bloodPressureFields, FieldJson.encodeValues(edited))

        assertEquals(listOf(ValidationProblemType.REQUIRED_MISSING), problems.map { it.type })
    }

    // Test 3: Leere Werte sind kein Fehler
    @Test
    fun emptyValues_areValid() {
        assertEquals(emptyList(), EventValuesValidator.validate(bloodPressureFields, "{}"))
    }

    // Test 4: requireValid wirft mit den Problemen, damit die Oberfläche sie dem Feld zuordnen kann
    @Test
    fun requireValid_throwsWithProblems() {
        val values = FieldJson.encodeValues(mapOf("pulse" to NumberValue(70.0, MeasurementUnit.BEATS_PER_MINUTE)))

        val exception = assertFailsWith<InvalidEventValuesException> {
            EventValuesValidator.requireValid(bloodPressureFields, values)
        }

        assertEquals(setOf("systolic", "diastolic"), exception.problems.map { it.fieldId }.toSet())
    }

    // Test 5: Kein lesbares JSON
    @Test
    fun malformedJson_isRejected() {
        assertFailsWith<IllegalArgumentException> { EventValuesValidator.validate(bloodPressureFields, "kein json") }
        assertFailsWith<IllegalArgumentException> { EventValuesValidator.validate("kein json", "{}") }
    }
}
