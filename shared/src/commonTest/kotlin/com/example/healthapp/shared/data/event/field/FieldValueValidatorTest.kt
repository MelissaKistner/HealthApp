package com.example.healthapp.shared.data.event.field

import com.example.healthapp.shared.catalog.EventBlockCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Prüft die Regeln für unbeantwortete, benutzte und ungültige Werte. */
class FieldValueValidatorTest {

    private val scale = ScaleFieldDefinition("pain", "Schmerz", min = 0, max = 10, step = 1)
    private val tri = TriStateFieldDefinition("aura", "Aura")
    private val choice = ChoiceFieldDefinition(
        "kind", "Art",
        options = listOf(ChoiceOption("a", "A"), ChoiceOption("b", "B"))
    )

    private fun problemTypes(fields: List<FieldDefinition>, values: Map<String, FieldValue>) =
        FieldValueValidator.validate(fields, values).map { it.type }

    // Test 1: Ohne jede Angabe gilt der Baustein als unbenutzt und ist nie ein Fehler,
    // auch wenn er Pflichtfelder hat. Er erzeugt dann kein Event.
    @Test
    fun noValues_blockIsUnused_andHasNoProblems() {
        val fields = listOf(scale.copy(required = true))

        assertFalse(FieldValueValidator.isUsed(emptyMap()))
        assertEquals(emptyList(), FieldValueValidator.validate(fields, emptyMap()))
    }

    // Test 2: Leerer Text, leere Begriffe und leere Auswahl zählen als nicht beantwortet
    @Test
    fun emptyValues_countAsUnanswered() {
        val values = mapOf(
            "text" to TextValue("   "),
            "terms" to TermsValue(listOf("", " ")),
            "choice" to ChoiceValue()
        )

        assertFalse(FieldValueValidator.isUsed(values))
    }

    // Test 3: Eine bewusste 0 und ein bewusstes "Nein" sind echte Antworten (der Baustein ist benutzt)
    @Test
    fun deliberateZeroAndNo_countAsAnswers() {
        assertTrue(FieldValueValidator.isUsed(mapOf("pain" to ScaleValue(0))))
        assertTrue(FieldValueValidator.isUsed(mapOf("aura" to TriStateValue(TriState.NO))))
        assertTrue(FieldValueValidator.isUsed(mapOf("n" to NumberValue(0.0))))
    }

    // Test 4: Ein benutzter Baustein ohne Pflichtfeld ist ungültig
    @Test
    fun usedBlock_missingRequiredField_isReported() {
        val fields = listOf(tri.copy(required = true), scale)
        val values = mapOf("pain" to ScaleValue(3))

        assertEquals(listOf(ValidationProblemType.REQUIRED_MISSING), problemTypes(fields, values))
    }

    // Test 5: Blutdruck braucht beide Werte. Ein einzelner Wert reicht nicht, Puls ist freiwillig.
    @Test
    fun bloodPressure_needsSystolicAndDiastolic() {
        val fields = checkNotNull(EventBlockCatalog.findById("blood_pressure")).fields

        val onlySystolic = problemTypes(fields, mapOf("systolic" to NumberValue(120.0, MeasurementUnit.MILLIMETER_MERCURY)))
        val both = problemTypes(fields, mapOf(
                "systolic" to NumberValue(120.0, MeasurementUnit.MILLIMETER_MERCURY),
                "diastolic" to NumberValue(80.0, MeasurementUnit.MILLIMETER_MERCURY)
            ))

        assertEquals(listOf(ValidationProblemType.REQUIRED_MISSING), onlySystolic)
        assertEquals(emptyList(), both)
    }

    // Test 6: Eine Medikamenteneinnahme braucht den Namen, Dosis und Wirkung dürfen fehlen
    @Test
    fun medicationIntake_needsOnlyName() {
        val fields = checkNotNull(EventBlockCatalog.findById("medication_intake")).fields

        val withoutName = problemTypes(fields, mapOf("dose" to NumberValue(100.0, MeasurementUnit.DOSE_MILLIGRAM)))
        val onlyName = problemTypes(fields, mapOf("medication" to TermsValue(listOf("Sumatriptan"))))

        assertEquals(listOf(ValidationProblemType.REQUIRED_MISSING), withoutName)
        assertEquals(emptyList(), onlyName)
    }

    // Test 7: Skalenwert außerhalb des Bereichs und neben dem Skalenschritt
    @Test
    fun scale_outOfRangeOrOffStep_isRejected() {
        val stepTwo = ScaleFieldDefinition("s", "Skala", min = 0, max = 10, step = 2)

        assertEquals(listOf(ValidationProblemType.OUT_OF_RANGE), problemTypes(listOf(scale), mapOf("pain" to ScaleValue(11))))
        assertEquals(listOf(ValidationProblemType.OUT_OF_RANGE), problemTypes(listOf(stepTwo), mapOf("s" to ScaleValue(3))))
        assertEquals(emptyList(), problemTypes(listOf(stepTwo), mapOf("s" to ScaleValue(4))))
    }

    // Test 8: Zahlen: Bereich und Nachkommastellen
    @Test
    fun number_rangeAndDecimals_areChecked() {
        val temperature = NumberFieldDefinition("t", "Temperatur", decimals = 1, min = 30.0, max = 45.0)

        assertEquals(listOf(ValidationProblemType.OUT_OF_RANGE), problemTypes(listOf(temperature), mapOf("t" to NumberValue(50.0))))
        assertEquals(listOf(ValidationProblemType.TOO_MANY_DECIMALS), problemTypes(listOf(temperature), mapOf("t" to NumberValue(36.65))))
        // 36.6 ist in Gleitkommazahlen nicht exakt darstellbar, muss aber trotzdem gültig sein
        assertEquals(emptyList(), problemTypes(listOf(temperature), mapOf("t" to NumberValue(36.6))))
    }

    // Test 9: Auswahl: unbekannte Option, Mehrfachwahl bei Einfachauswahl, "Anders" nur wenn erlaubt
    @Test
    fun choice_rulesAreChecked() {
        assertEquals(
            listOf(ValidationProblemType.UNKNOWN_OPTION),
            problemTypes(listOf(choice), mapOf("kind" to ChoiceValue(listOf("zzz"))))
        )
        assertEquals(
            listOf(ValidationProblemType.MULTIPLE_NOT_ALLOWED),
            problemTypes(listOf(choice), mapOf("kind" to ChoiceValue(listOf("a", "b"))))
        )
        assertEquals(
            listOf(ValidationProblemType.OTHER_NOT_ALLOWED),
            problemTypes(listOf(choice), mapOf("kind" to ChoiceValue(otherText = "Sonstiges")))
        )
        assertEquals(
            emptyList(),
            problemTypes(listOf(choice.copy(allowOther = true)), mapOf("kind" to ChoiceValue(otherText = "Sonstiges")))
        )
    }

    // Test 10: Falsche Wertart und unbekannte Feld-ID
    @Test
    fun wrongTypeAndUnknownField_areReported() {
        val fields = listOf(scale)

        assertEquals(
            listOf(ValidationProblemType.WRONG_VALUE_TYPE),
            problemTypes(fields, mapOf("pain" to TextValue("viel")))
        )
        assertEquals(
            listOf(ValidationProblemType.UNKNOWN_FIELD),
            problemTypes(fields, mapOf("pain" to ScaleValue(2), "ghost" to ScaleValue(1)))
        )
    }

    // Test 11: Begriffsfeld mit Höchstzahl (Medikamentenname hat genau einen Begriff)
    @Test
    fun terms_tooManyTerms_isRejected() {
        val name = TermsFieldDefinition("medication", "Medikament", maxTerms = 1)

        assertEquals(
            listOf(ValidationProblemType.TOO_MANY_TERMS),
            problemTypes(listOf(name), mapOf("medication" to TermsValue(listOf("A", "B"))))
        )
    }

    // Test 12: Dauer muss mindestens eine Minute sein
    @Test
    fun duration_zeroMinutes_isRejected() {
        val duration = DurationFieldDefinition("d", "Dauer")

        assertEquals(listOf(ValidationProblemType.OUT_OF_RANGE), problemTypes(listOf(duration), mapOf("d" to DurationValue(0))))
        assertEquals(emptyList(), problemTypes(listOf(duration), mapOf("d" to DurationValue(1))))
    }

    // Test 13: Eine Bestätigung allein reicht für einen Baustein wie Stuhlgang, alle anderen Angaben sind freiwillig
    @Test
    fun confirmationAlone_isEnoughForEvent() {
        val fields = checkNotNull(EventBlockCatalog.findById("bowel_movement")).fields
        val values = mapOf("occurred" to ConfirmedValue)

        assertTrue(FieldValueValidator.isUsed(values))
        assertEquals(emptyList(), FieldValueValidator.validate(fields, values))
    }

    // Test 14: Aus der Anmerkung allein entsteht kein gültiges Event, wenn der Baustein Pflichtfelder hat
    @Test
    fun remarkAlone_doesNotSatisfyRequiredFields() {
        val template = assertNotNull(EventBlockCatalog.findById("pain_intensity"))

        val problems = problemTypes(template.fields, mapOf("remark" to TextValue("nur eine Anmerkung")))

        assertEquals(listOf(ValidationProblemType.REQUIRED_MISSING), problems)
    }
}
