package com.example.healthapp.shared.data.event.field

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** JSON-Roundtrips: Was als JSON gespeichert wird, muss unverändert wieder gelesen werden. */
class FieldJsonTest {

    // Test 1: Jede Feldart überlebt den Weg über JSON, auch mit allen optionalen Eigenschaften
    @Test
    fun fields_everyKind_surviveRoundtrip() {
        val fields: List<FieldDefinition> = listOf(
            TextFieldDefinition("t", "Text", required = true, collapsedByDefault = true, multiline = true),
            TermsFieldDefinition("terms", "Begriffe", maxTerms = 1),
            NumberFieldDefinition("n", "Zahl", decimals = 2, min = 0.5, max = 9.5, isCounter = true),
            NumberFieldDefinition(
                "temp", "Temperatur",
                units = listOf(
                    NumberUnit(MeasurementUnit.CELSIUS, decimals = 1, min = 30.0, max = 45.0),
                    NumberUnit(MeasurementUnit.FAHRENHEIT, decimals = 1, min = 86.0, max = 113.0)
                )
            ),
            ScaleFieldDefinition("s", "Skala", min = 0, max = 10, step = 2, minLabel = "wenig", maxLabel = "viel"),
            ChoiceFieldDefinition(
                "c", "Auswahl",
                options = listOf(ChoiceOption("a", "A"), ChoiceOption("b", "B")),
                allowMultiple = true, allowOther = true
            ),
            TriStateFieldDefinition("tri", "Ja/Nein"),
            DateTimeFieldDefinition("dt", "Zeitpunkt"),
            DurationFieldDefinition("d", "Dauer"),
            ConfirmationFieldDefinition("conf", "Bestätigung")
        )

        val decoded = FieldJson.decodeFields(FieldJson.encodeFields(fields))

        assertEquals(fields, decoded)
    }

    // Test 2: Die Reihenfolge der Felder bleibt erhalten
    @Test
    fun fields_keepOrder() {
        val fields: List<FieldDefinition> = listOf(
            DurationFieldDefinition("z", "Z"),
            DateTimeFieldDefinition("a", "A"),
            TriStateFieldDefinition("m", "M")
        )

        val decoded = FieldJson.decodeFields(FieldJson.encodeFields(fields))

        assertEquals(listOf("z", "a", "m"), decoded.map { it.id })
    }

    // Test 3: Der Feldtyp steht im JSON unter "kind"
    @Test
    fun fields_encodedJson_containsKindDiscriminator() {
        val json = FieldJson.encodeFields(listOf(ScaleFieldDefinition("s", "Skala", min = 0, max = 10)))

        assertTrue(json.contains("\"kind\":\"scale\""), "Typ-Schlüssel fehlt: $json")
    }

    // Test 4: Bestehende Einträge mit "[]" (so wurden bisher alle Definitionen angelegt) bleiben lesbar
    @Test
    fun fields_existingEmptyList_decodesToEmptyList() {
        assertEquals(emptyList(), FieldJson.decodeFields("[]"))
    }

    // Test 5: Ein unbekannter Feldtyp wird nicht stillschweigend ignoriert
    @Test
    fun fields_unknownKind_isRejected() {
        assertFailsWith<Exception> {
            FieldJson.decodeFields("""[{"kind":"hologram","id":"x","label":"X"}]""")
        }
    }

    // Test 6: Jede Wertart überlebt den Weg über JSON, einschließlich bewusster 0, Nein und Bestätigung
    @Test
    fun values_everyKind_surviveRoundtrip() {
        val values: Map<String, FieldValue> = mapOf(
            "text" to TextValue("Pochend"),
            "terms" to TermsValue(listOf("Sumatriptan")),
            "number" to NumberValue(36.6, MeasurementUnit.CELSIUS),
            "count" to NumberValue(3.0),
            "zero" to ScaleValue(0),
            "choice" to ChoiceValue(listOf("a", "b"), otherText = "etwas anderes"),
            "no" to TriStateValue(TriState.NO),
            "time" to DateTimeValue(1_700_000_000_000),
            "duration" to DurationValue(90),
            "confirmed" to ConfirmedValue
        )

        val decoded = FieldJson.decodeValues(FieldJson.encodeValues(values))

        assertEquals(values, decoded)
    }

    // Test 7: Eine bewusste 0 bleibt eine Antwort und wird nicht zu "nicht beantwortet"
    @Test
    fun values_deliberateZero_isKeptAfterRoundtrip() {
        val decoded = FieldJson.decodeValues(FieldJson.encodeValues(mapOf("pain" to ScaleValue(0))))

        assertEquals(ScaleValue(0), decoded["pain"])
    }

    // Test 8: Keine Werte ergeben ein leeres JSON-Objekt und lassen sich wieder lesen
    @Test
    fun values_empty_roundtrip() {
        assertEquals(emptyMap(), FieldJson.decodeValues(FieldJson.encodeValues(emptyMap())))
    }
}
