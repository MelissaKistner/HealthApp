package com.example.healthapp.shared.data.event.field

import com.example.healthapp.shared.catalog.EventBlockCatalog
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Einheitenmodell: stabile Kennungen, Gruppen, Validierung, Dosierungsregeln und Vorauswahl. */
class UnitsTest {

    private val temperature = NumberFieldDefinition(
        "t", "Temperatur",
        units = listOf(
            NumberUnit(MeasurementUnit.CELSIUS, decimals = 1, min = 30.0, max = 45.0),
            NumberUnit(MeasurementUnit.FAHRENHEIT, decimals = 1, min = 86.0, max = 113.0)
        )
    )

    private fun problemTypes(field: FieldDefinition, value: FieldValue) =
        FieldValueValidator.validate(listOf(field), mapOf(field.id to value)).map { it.type }

    private fun template(id: String) = checkNotNull(EventBlockCatalog.findById(id))

    // ---- Stabile Kennungen ----

    // Test 1: Die Einheit steht im JSON unter ihrer stabilen Kennung, nicht unter dem Kotlin-Namen
    @Test
    fun unit_isStoredUnderStableId() {
        val json = FieldJson.encodeValues(mapOf("t" to NumberValue(36.6, MeasurementUnit.CELSIUS)))

        assertTrue(json.contains("\"unit\":\"celsius\""), json)
    }

    // Test 2: Ältere Kennungen bleiben lesbar. Diese Liste ist die Garantie, dass sie nie geändert werden.
    @Test
    fun unitIds_areFrozen() {
        val expected = mapOf(
            "celsius" to MeasurementUnit.CELSIUS, "fahrenheit" to MeasurementUnit.FAHRENHEIT,
            "kilogram" to MeasurementUnit.KILOGRAM, "pound" to MeasurementUnit.POUND,
            "centimeter" to MeasurementUnit.CENTIMETER, "foot" to MeasurementUnit.FOOT, "inch" to MeasurementUnit.INCH,
            "mg_per_dl" to MeasurementUnit.MILLIGRAM_PER_DECILITER, "mmol_per_l" to MeasurementUnit.MILLIMOL_PER_LITER,
            "milliliter" to MeasurementUnit.MILLILITER, "liter" to MeasurementUnit.LITER,
            "fluid_ounce" to MeasurementUnit.FLUID_OUNCE, "mmhg" to MeasurementUnit.MILLIMETER_MERCURY,
            "dose_milligram" to MeasurementUnit.DOSE_MILLIGRAM, "dose_tablets" to MeasurementUnit.DOSE_TABLETS
        )
        for ((id, unit) in expected) {
            val decoded = Json.decodeFromString<MeasurementUnit>("\"$id\"")
            assertEquals(unit, decoded, "Kennung $id")
        }
    }

    // Test 3: Wert und Einheit überleben den JSON-Weg gemeinsam
    @Test
    fun numberValue_keepsUnit_afterRoundtrip() {
        val values = mapOf<String, FieldValue>("w" to NumberValue(150.5, MeasurementUnit.POUND))

        assertEquals(values, FieldJson.decodeValues(FieldJson.encodeValues(values)))
    }

    // ---- Feldmodell ----

    // Test 4: Alle Einheiten eines Feldes müssen zu derselben Gruppe gehören, und keine doppelt
    @Test
    fun field_rejectsMixedGroupsAndDuplicateUnits() {
        assertFailsWith<IllegalArgumentException> {
            NumberFieldDefinition(
                "x", "X",
                units = listOf(NumberUnit(MeasurementUnit.CELSIUS), NumberUnit(MeasurementUnit.KILOGRAM))
            )
        }
        assertFailsWith<IllegalArgumentException> {
            NumberFieldDefinition(
                "x", "X",
                units = listOf(NumberUnit(MeasurementUnit.CELSIUS), NumberUnit(MeasurementUnit.CELSIUS))
            )
        }
    }

    // ---- Validierung ----

    // Test 5: Bei einem Feld mit Einheiten ist eine Zahl ohne Einheit unvollständig
    @Test
    fun valueWithoutUnit_isRejected_whenFieldHasUnits() {
        assertEquals(listOf(ValidationProblemType.UNIT_MISSING), problemTypes(temperature, NumberValue(36.6)))
    }

    // Test 6: Nur die zulässigen Einheiten des Feldes
    @Test
    fun unitNotAllowedInField_isRejected() {
        assertEquals(
            listOf(ValidationProblemType.UNIT_NOT_ALLOWED),
            problemTypes(temperature, NumberValue(70.0, MeasurementUnit.KILOGRAM))
        )
    }

    // Test 7: Ein Feld ohne Einheiten nimmt keine Einheit an
    @Test
    fun unitInFieldWithoutUnits_isRejected() {
        val count = NumberFieldDefinition("count", "Anzahl")

        assertEquals(
            listOf(ValidationProblemType.UNIT_NOT_ALLOWED),
            problemTypes(count, NumberValue(3.0, MeasurementUnit.CELSIUS))
        )
        assertEquals(emptyList(), problemTypes(count, NumberValue(3.0)))
    }

    // Test 8: Grenzen und Nachkommastellen gelten je Einheit: 98,6 passt zu °F, nicht zu °C
    @Test
    fun limitsAndDecimals_applyPerUnit() {
        assertEquals(emptyList(), problemTypes(temperature, NumberValue(98.6, MeasurementUnit.FAHRENHEIT)))
        assertEquals(
            listOf(ValidationProblemType.OUT_OF_RANGE),
            problemTypes(temperature, NumberValue(98.6, MeasurementUnit.CELSIUS))
        )
        assertEquals(
            listOf(ValidationProblemType.TOO_MANY_DECIMALS),
            problemTypes(temperature, NumberValue(36.65, MeasurementUnit.CELSIUS))
        )
    }

    // Test 9: Die App rechnet nie um. Derselbe Wert mit anderer Einheit bleibt ein anderer Wert.
    @Test
    fun values_withDifferentUnits_areNotEqual() {
        assertTrue(NumberValue(100.0, MeasurementUnit.MILLIGRAM_PER_DECILITER) != NumberValue(100.0, MeasurementUnit.MILLIMOL_PER_LITER))
    }

    // ---- Dosierung ----

    // Test 10: Ohne Dosierung ist die Einnahme ein gültiges Event, es braucht nur den Namen
    @Test
    fun medicationIntake_withoutDose_isValid() {
        val fields = template("medication_intake").fields

        val problems = FieldValueValidator.validate(fields, mapOf("medication" to TermsValue(listOf("Ibuprofen"))))

        assertEquals(emptyList(), problems)
    }

    // Test 11: Eine Dosierung braucht Menge und Einheit, eine alleinstehende Zahl ist nicht gültig
    @Test
    fun medicationIntake_doseNeedsUnit() {
        val fields = template("medication_intake").fields
        val name = "medication" to TermsValue(listOf("Ibuprofen"))

        val numberOnly = FieldValueValidator.validate(fields, mapOf(name, "dose" to NumberValue(400.0)))
        val complete = FieldValueValidator.validate(
            fields, mapOf(name, "dose" to NumberValue(400.0, MeasurementUnit.DOSE_MILLIGRAM))
        )

        assertEquals(listOf(ValidationProblemType.UNIT_MISSING), numberOnly.map { it.type })
        assertEquals(emptyList(), complete)
    }

    // Test 12: Beispiele aus der Fachvorgabe: 1000 mg, 2 Tabletten, 3 Hübe
    @Test
    fun medicationIntake_acceptsTypicalDoses() {
        val fields = template("medication_intake").fields
        val name = "medication" to TermsValue(listOf("Mittel"))
        val doses = listOf(
            NumberValue(1000.0, MeasurementUnit.DOSE_MILLIGRAM),
            NumberValue(2.0, MeasurementUnit.DOSE_TABLETS),
            NumberValue(3.0, MeasurementUnit.DOSE_PUFFS),
            NumberValue(0.5, MeasurementUnit.DOSE_TABLETS)
        )
        for (dose in doses) {
            assertEquals(emptyList(), FieldValueValidator.validate(fields, mapOf(name, "dose" to dose)), "$dose")
        }
    }

    // Test 13: Messeinheiten sind in einer Dosierung nicht zulässig (z. B. keine "kg" oder "ml" aus der Volumengruppe)
    @Test
    fun dose_rejectsMeasurementUnits() {
        val dose = template("medication_intake").fields.first { it.id == "dose" }

        assertEquals(
            listOf(ValidationProblemType.UNIT_NOT_ALLOWED),
            problemTypes(dose, NumberValue(5.0, MeasurementUnit.MILLILITER))
        )
    }

    // Test 14: Die Dosierung ist eingeklappt, und das gilt für alle Bausteine mit Dosierung
    @Test
    fun dose_isCollapsedByDefault_everywhere() {
        val doseFields = EventBlockCatalog.all.flatMap { template ->
            template.fields.filterIsInstance<NumberFieldDefinition>()
                .filter { field -> field.units.any { it.unit.group == UnitGroup.DOSE } }
        }

        assertTrue(doseFields.size >= 4, "Zu wenige Dosierungsfelder gefunden: ${doseFields.size}")
        for (field in doseFields) {
            assertTrue(field.collapsedByDefault, "Dosierung ${field.id} ist nicht eingeklappt")
            assertEquals(false, field.required)
        }
    }

    // Test 15: In der Medikamenteneinnahme ist nur der Name Pflicht, alle anderen Felder sind freiwillig
    @Test
    fun medicationIntake_onlyNameIsRequired() {
        val required = template("medication_intake").fields.filter { it.required }.map { it.id }

        assertEquals(listOf("medication"), required)
    }

    // ---- Katalog ----

    // Test 16: Alle Messwerte haben Einheiten, und Zahlen mit Einheit gibt es nur mit Einheitenliste
    @Test
    fun measurementTemplates_haveUnits() {
        val measurementIds = listOf(
            "blood_pressure", "heart_rate", "oxygen_saturation", "body_temperature", "blood_glucose",
            "body_weight", "body_height", "peak_flow", "respiratory_rate", "fluid_intake", "urine_amount",
            "body_circumference", "basal_temperature"
        )
        for (id in measurementIds) {
            val numbers = template(id).fields.filterIsInstance<NumberFieldDefinition>()
            assertTrue(numbers.isNotEmpty(), id)
            assertTrue(numbers.all { it.units.isNotEmpty() }, "Messwert ohne Einheit in $id")
        }
    }

    // Test 17: Die geforderten Alternativen sind vorhanden
    @Test
    fun alternativeUnits_areOffered() {
        fun unitsOf(templateId: String) = template(templateId).fields
            .filterIsInstance<NumberFieldDefinition>().first { it.id == "value" }.units.map { it.unit }

        assertEquals(listOf(MeasurementUnit.CELSIUS, MeasurementUnit.FAHRENHEIT), unitsOf("body_temperature"))
        assertEquals(listOf(MeasurementUnit.KILOGRAM, MeasurementUnit.POUND), unitsOf("body_weight"))
        assertEquals(
            listOf(MeasurementUnit.CENTIMETER, MeasurementUnit.FOOT, MeasurementUnit.INCH), unitsOf("body_height")
        )
        assertEquals(
            listOf(MeasurementUnit.MILLIGRAM_PER_DECILITER, MeasurementUnit.MILLIMOL_PER_LITER), unitsOf("blood_glucose")
        )
        assertEquals(
            listOf(MeasurementUnit.MILLILITER, MeasurementUnit.LITER, MeasurementUnit.FLUID_OUNCE), unitsOf("fluid_intake")
        )
    }

    // ---- Vorauswahl der Einheit ----

    private val weight get() = template("body_weight").fields.first { it.id == "value" } as NumberFieldDefinition
    private val dose get() = template("medication_intake").fields.first { it.id == "dose" } as NumberFieldDefinition

    // Test 18: Zuletzt gewählte Einheit der Gruppe hat Vorrang vor der Region
    @Test
    fun initialUnit_prefersLastChosen() {
        assertEquals(MeasurementUnit.POUND, UnitSelection.initialUnit(weight, MeasurementUnit.POUND, regionCode = "DE"))
        assertEquals(MeasurementUnit.KILOGRAM, UnitSelection.initialUnit(weight, MeasurementUnit.KILOGRAM, regionCode = "US"))
    }

    // Test 19: Ohne gemerkte Einheit entscheidet die Region, ohne Region gilt metrisch
    @Test
    fun initialUnit_usesRegionalDefault() {
        assertEquals(MeasurementUnit.POUND, UnitSelection.initialUnit(weight, null, "US"))
        assertEquals(MeasurementUnit.KILOGRAM, UnitSelection.initialUnit(weight, null, "DE"))
        assertEquals(MeasurementUnit.KILOGRAM, UnitSelection.initialUnit(weight, null, null))
    }

    // Test 20: Eine gemerkte Einheit, die das Feld nicht zulässt, wird ignoriert
    @Test
    fun initialUnit_ignoresUnitsNotAllowedInField() {
        assertEquals(MeasurementUnit.KILOGRAM, UnitSelection.initialUnit(weight, MeasurementUnit.CELSIUS, "DE"))
    }

    // Test 21: Regionale Voreinstellungen für Blutzucker
    @Test
    fun regionalDefaults_forGlucose() {
        assertEquals(MeasurementUnit.MILLIGRAM_PER_DECILITER, RegionalUnitDefaults.unitFor(UnitGroup.BLOOD_GLUCOSE, "DE"))
        assertEquals(MeasurementUnit.MILLIMOL_PER_LITER, RegionalUnitDefaults.unitFor(UnitGroup.BLOOD_GLUCOSE, "GB"))
    }

    // Test 22: Bei Dosierungen gibt es nie eine Vorauswahl, auch nicht aus Erinnerung oder Region
    @Test
    fun initialUnit_neverPreselectsDose() {
        assertNull(UnitSelection.initialUnit(dose, MeasurementUnit.DOSE_TABLETS, "US"))
        assertNull(RegionalUnitDefaults.unitFor(UnitGroup.DOSE, "DE"))
        assertEquals(false, UnitGroup.DOSE.remembersLastChoice)
    }

    // Test 23: Felder mit nur einer Einheit und Felder ohne Einheiten
    @Test
    fun initialUnit_singleUnitAndNoUnits() {
        val bloodPressure = template("blood_pressure").fields.first { it.id == "systolic" } as NumberFieldDefinition

        assertEquals(MeasurementUnit.MILLIMETER_MERCURY, UnitSelection.initialUnit(bloodPressure, null, null))
        assertNull(UnitSelection.initialUnit(NumberFieldDefinition("count", "Anzahl"), null, "DE"))
    }

    // Test 24: Die Vorauswahl betrifft nur die Einheit. Das Feld hat keinen Zahlenwert, und eine Vorlage ohne Eingabe ist unbenutzt.
    @Test
    fun measurementStartsWithoutValue() {
        val fields = template("body_weight").fields

        assertEquals(false, FieldValueValidator.isUsed(emptyMap()))
        assertEquals(emptyList(), FieldValueValidator.validate(fields, emptyMap()))
        assertNotNull(UnitSelection.initialUnit(weight, null, "DE"))
    }
}
