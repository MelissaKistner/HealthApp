package com.example.healthapp.shared.catalog

import com.example.healthapp.shared.data.event.EventType.ACTIVITY
import com.example.healthapp.shared.data.event.EventType.MEDICATION
import com.example.healthapp.shared.data.event.EventType.OBSERVATION

/**
 * Gruppe B: Medikamente und Behandlung.
 *
 * Nur [medication_intake] hat den Typ `MEDICATION`. Die Medikamenten-Einnahmetage-Statistik hängt an diesem
 * Typ. Eine ausgelassene Einnahme oder eine Änderung der Medikation ist keine Einnahme und darf deshalb
 * nicht als `MEDICATION` zählen.
 */
internal object MedicationTemplates {

    private val group = BlockGroup.MEDICATION_TREATMENT

    private fun medicationNameField(required: Boolean) =
        termsField("medication", "Medikament", required = required, maxTerms = 1)

    val all = listOf(
        // Zusammengesetzter Baustein: Name, Dosierung und Wirkung gehören in dasselbe Event.
        // Erforderlich ist nur der Name. Die Dosierung ist eingeklappt, und wenn sie angegeben wird,
        // gehören Menge und Einheit zusammen. Wiederholbar: Jede bestätigte Einnahme wird ein eigenes Event.
        template(
            id = "medication_intake", name = "Medikamenteneinnahme", eventType = MEDICATION, group = group,
            fields = listOf(
                medicationNameField(required = true),
                doseField(),
                effectField(),
                dateTimeField("taken_at", "Einnahmezeitpunkt", collapsed = true)
            ),
            repeatable = true
        ),
        template(
            id = "suspected_side_effect", name = "Vermutete Nebenwirkung", eventType = OBSERVATION, group = group,
            fields = listOf(
                medicationNameField(required = false),
                termsField("complaint", "Beschwerde", required = true, maxTerms = 1),
                scale0to10(),
                dateTimeField("occurred_at", "Zeitpunkt")
            )
        ),
        template(
            id = "missed_intake", name = "Ausgelassene Einnahme", eventType = OBSERVATION, group = group,
            fields = listOf(
                medicationNameField(required = true),
                doseField(),
                choiceField(
                    "reason", "Grund",
                    listOf(
                        "forgotten" to "Vergessen", "unavailable" to "Nicht verfügbar",
                        "felt_unwell" to "Nicht vertragen oder unwohl", "deliberate" to "Bewusst ausgelassen"
                    ),
                    allowOther = true, collapsed = true
                )
            )
        ),
        template(
            id = "medication_change", name = "Medikationsänderung", eventType = OBSERVATION, group = group,
            fields = listOf(
                medicationNameField(required = true),
                choiceField(
                    "change_type", "Art der Änderung",
                    listOf("start" to "Beginn", "end" to "Ende", "dose_change" to "Dosisänderung"),
                    required = true
                ),
                dateTimeField("change_date", "Datum"),
                doseField(id = "old_dose", label = "Bisherige Dosierung"),
                doseField(id = "new_dose", label = "Neue Dosierung")
            )
        ),
        template(
            id = "treatment", name = "Behandlung/Therapie", eventType = ACTIVITY, group = group,
            fields = listOf(
                termsField("treatment_type", "Behandlungsart", required = true, maxTerms = 1),
                dateTimeField("treated_at", "Zeitpunkt"),
                durationField(),
                effectField(label = "Subjektive Wirkung")
            )
        ),
        template(
            id = "aid_application", name = "Hilfsmittel/Anwendung", eventType = ACTIVITY, group = group,
            fields = listOf(
                termsField("aid_type", "Art", required = true, maxTerms = 1),
                durationField(),
                effectField(label = "Subjektive Wirkung")
            )
        )
    )
}
