package com.example.healthapp.shared.catalog

import com.example.healthapp.shared.data.event.EventType
import com.example.healthapp.shared.data.event.field.ChoiceFieldDefinition
import com.example.healthapp.shared.data.event.field.ConfirmationFieldDefinition
import com.example.healthapp.shared.data.event.field.DateTimeValue
import com.example.healthapp.shared.data.event.field.DurationValue
import com.example.healthapp.shared.data.event.field.FieldJson
import com.example.healthapp.shared.data.event.field.NumberFieldDefinition
import com.example.healthapp.shared.data.event.field.ScaleFieldDefinition
import com.example.healthapp.shared.data.event.field.TextFieldDefinition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Prüft, dass der Katalog in sich stimmig ist. Jede neue Vorlage läuft automatisch durch diese Regeln. */
class EventBlockCatalogTest {

    private val templates = EventBlockCatalog.all

    // Test 1: Vorlagen-IDs sind eindeutig (sie sind stabile Kennungen)
    @Test
    fun templateIds_areUnique() {
        val duplicates = templates.groupBy { it.id }.filter { it.value.size > 1 }.keys
        assertEquals(emptySet(), duplicates)
    }

    // Test 2: Namen sind eindeutig, sonst gäbe es sachlich doppelte Vorlagen
    @Test
    fun templateNames_areUnique() {
        val duplicates = templates.groupBy { it.name }.filter { it.value.size > 1 }.keys
        assertEquals(emptySet(), duplicates)
    }

    // Test 3: Innerhalb einer Vorlage sind Feld-IDs eindeutig
    @Test
    fun fieldIds_areUniqueWithinTemplate() {
        for (template in templates) {
            val ids = template.fields.map { it.id }
            assertEquals(ids.distinct(), ids, "Doppelte Feld-IDs in ${template.id}")
        }
    }

    // Test 4: Jede Vorlage endet mit der eingeklappten Anmerkung
    @Test
    fun everyTemplate_endsWithCollapsedRemark() {
        for (template in templates) {
            val last = template.fields.last()
            assertEquals(REMARK_FIELD_ID, last.id, "Anmerkung fehlt in ${template.id}")
            assertTrue(last is TextFieldDefinition && last.multiline, "Anmerkung ist kein mehrzeiliger Text in ${template.id}")
            assertTrue(last.collapsedByDefault, "Anmerkung ist nicht eingeklappt in ${template.id}")
            assertEquals(false, last.required, "Anmerkung darf nie Pflicht sein in ${template.id}")
        }
    }

    // Test 5: Jede Gruppe enthält mindestens eine Vorlage, und die Gruppen ergeben zusammen den ganzen Katalog
    @Test
    fun groups_areNotEmpty_andCoverCatalog() {
        for (group in BlockGroup.entries) {
            assertTrue(EventBlockCatalog.inGroup(group).isNotEmpty(), "Gruppe $group ist leer")
        }
        assertEquals(templates.size, BlockGroup.entries.sumOf { EventBlockCatalog.inGroup(it).size })
    }

    // Test 6: Zugriff über die ID
    @Test
    fun findById_returnsTemplateOrNull() {
        assertEquals("Blutdruck", EventBlockCatalog.findById("blood_pressure")?.name)
        assertNull(EventBlockCatalog.findById("gibt_es_nicht"))
    }

    // Test 7: Sinnvolle Feldkonfiguration (Skalen, Zahlen, Auswahlen)
    @Test
    fun fieldConfiguration_isConsistent() {
        for (template in templates) {
            for (field in template.fields) {
                when (field) {
                    is ScaleFieldDefinition -> {
                        assertTrue(field.min < field.max, "Skala ${template.id}.${field.id}")
                        assertTrue(field.step > 0, "Skalenschritt ${template.id}.${field.id}")
                    }
                    is NumberFieldDefinition -> {
                        if (field.min != null && field.max != null) {
                            assertTrue(field.min <= field.max, "Zahlenbereich ${template.id}.${field.id}")
                        }
                        assertTrue(field.decimals >= 0, "Nachkommastellen ${template.id}.${field.id}")
                    }
                    is ChoiceFieldDefinition -> {
                        assertTrue(field.options.isNotEmpty(), "Keine Optionen in ${template.id}.${field.id}")
                        val optionIds = field.options.map { it.id }
                        assertEquals(optionIds.distinct(), optionIds, "Doppelte Optionen in ${template.id}.${field.id}")
                    }
                    else -> Unit
                }
            }
        }
    }

    // Test 8: Es gibt keine Vorauswahl. Die Feldmodelle haben keinen Vorgabewert, und Skalen haben
    // kein "Start bei 0", also kann kein Feld "ausgefüllt" starten. Hier prüfen wir die sichtbare Folge:
    // Eine Vorlage ohne Werte ist unbenutzt.
    @Test
    fun everyTemplate_startsUnanswered() {
        for (template in templates) {
            assertEquals(
                emptyList(),
                com.example.healthapp.shared.data.event.field.FieldValueValidator.validate(template.fields, emptyMap()),
                "Vorlage ${template.id} beginnt nicht unbeantwortet"
            )
        }
    }

    // Test 9: Nur die Medikamenteneinnahme hat den Typ MEDICATION. Die Medikamenten-Statistik hängt an diesem Typ.
    @Test
    fun onlyMedicationIntake_hasMedicationType() {
        val medicationTemplates = templates.filter { it.eventType == EventType.MEDICATION }
        assertEquals(listOf("medication_intake"), medicationTemplates.map { it.id })
    }

    // Test 10: Zusammengesetzte Bausteine halten die Werte in einem Event, wiederholbare Bausteine sind markiert
    @Test
    fun repeatableAndComposedBlocks_areDistinguished() {
        val medication = checkNotNull(EventBlockCatalog.findById("medication_intake"))
        val bloodPressure = checkNotNull(EventBlockCatalog.findById("blood_pressure"))
        val foodItem = checkNotNull(EventBlockCatalog.findById("food_item"))
        val sleep = checkNotNull(EventBlockCatalog.findById("sleep"))

        assertTrue(medication.repeatable)
        assertTrue(foodItem.repeatable)
        assertEquals(false, bloodPressure.repeatable)
        assertEquals(false, sleep.repeatable)
        // Blutdruck ist ein Event mit mehreren Feldern, nicht mehrere Events
        assertTrue(bloodPressure.fields.count { it is NumberFieldDefinition } >= 3)
    }

    // Test 11: Bausteine mit bewusster Ereignisbestätigung
    @Test
    fun confirmationBlocks_haveConfirmationField() {
        val ids = listOf("bowel_movement", "urination", "vomiting", "urinary_leakage", "hot_flash")
        for (id in ids) {
            val template = checkNotNull(EventBlockCatalog.findById(id))
            assertTrue(template.fields.any { it is ConfirmationFieldDefinition }, "Keine Bestätigung in $id")
        }
    }

    // Test 12: Eine Kopie als Definition ist verwendbar: Felder überleben das JSON, die Kopie ist vordefiniert
    @Test
    fun toEventDefinition_copiesTemplate_andFieldsSurviveJson() {
        val now = Instant.fromEpochSeconds(1_700_000_000)
        for (template in templates) {
            val definition = template.toEventDefinition("definition-id", now)

            assertEquals(template.name, definition.name)
            assertEquals(template.eventType, definition.eventType)
            assertEquals(true, definition.isPredefined)
            assertNull(definition.archivedAt)
            assertEquals(template.fields, FieldJson.decodeFields(definition.fieldsJson), "Roundtrip ${template.id}")
        }
    }

    // Test 13: Zwei Kopien derselben Vorlage sind voneinander unabhängige Definitionen
    @Test
    fun toEventDefinition_twoCopies_haveIndependentIds() {
        val template = checkNotNull(EventBlockCatalog.findById("pain_intensity"))
        val now = Instant.fromEpochSeconds(1_700_000_000)

        val first = template.toEventDefinition("copy-1", now)
        val second = template.toEventDefinition("copy-2", now)

        assertEquals("copy-1", first.id)
        assertEquals("copy-2", second.id)
        assertEquals(first.fieldsJson, second.fieldsJson)
    }

    // Test 14: Schlafdauer = Gesamtzeit minus Wachphasen
    @Test
    fun sleepDuration_isTotalTimeMinusAwakePhases() {
        val bedtime = DateTimeValue(0)
        val wake = DateTimeValue(8 * 60 * 60 * 1000L) // 8 Stunden später

        val plain = SleepDuration.estimateMinutes(mapOf("bedtime" to bedtime, "wake_time" to wake))
        val withAwake = SleepDuration.estimateMinutes(
            mapOf("bedtime" to bedtime, "wake_time" to wake, "awake_minutes" to DurationValue(30))
        )

        assertEquals(480L, plain)
        assertEquals(450L, withAwake)
    }

    // Test 15: Schlafdauer: fehlende oder unsinnige Angaben ergeben keinen Wert
    @Test
    fun sleepDuration_missingOrInvalidInput_returnsNull() {
        val bedtime = DateTimeValue(8 * 60 * 60 * 1000L)
        val wake = DateTimeValue(0)

        assertNull(SleepDuration.estimateMinutes(emptyMap()))
        assertNull(SleepDuration.estimateMinutes(mapOf("bedtime" to bedtime)))
        // Aufwachen vor dem Einschlafen
        assertNull(SleepDuration.estimateMinutes(mapOf("bedtime" to bedtime, "wake_time" to wake)))
        // Wachphasen länger als die Gesamtzeit
        assertNull(
            SleepDuration.estimateMinutes(
                mapOf("bedtime" to wake, "wake_time" to DateTimeValue(60_000), "awake_minutes" to DurationValue(30))
            )
        )
        assertNotNull(SleepDuration.estimateMinutes(mapOf("bedtime" to wake, "wake_time" to bedtime)))
    }
}
