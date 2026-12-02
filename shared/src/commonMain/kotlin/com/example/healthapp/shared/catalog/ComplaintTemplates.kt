package com.example.healthapp.shared.catalog

import com.example.healthapp.shared.data.event.EventType.SYMPTOM

/** Gruppe A: Beschwerden, Schmerzen, Neurologie. */
internal object ComplaintTemplates {

    private val group = BlockGroup.COMPLAINTS_PAIN_NEUROLOGY

    val all = listOf(
        template(
            id = "general_complaint", name = "Allgemeine Beschwerde", eventType = SYMPTOM, group = group,
            fields = listOf(
                termsField("term", "Begriff", required = true, maxTerms = 1),
                scale0to10(),
                durationField()
            )
        ),
        // Bewusst getrennt von "Schmerz": nur die Stärke, für die schnelle Erfassung.
        template(
            id = "pain_intensity", name = "Schmerzintensität", eventType = SYMPTOM, group = group,
            fields = listOf(scale0to10(id = "intensity", label = "Schmerzintensität", required = true)),
            needsReview = false
        ),
        template(
            id = "pain", name = "Schmerz", eventType = SYMPTOM, group = group,
            fields = listOf(
                bodyRegionField(),
                choiceField(
                    "pain_type", "Schmerzart",
                    listOf(
                        "dull" to "Dumpf", "stabbing" to "Stechend", "throbbing" to "Pochend",
                        "burning" to "Brennend", "pressing" to "Drückend", "cramping" to "Krampfartig"
                    ),
                    multiple = true, allowOther = true
                ),
                scale0to10(label = "Schmerzintensität"),
                durationField(),
                bodyRegionField(id = "radiation", label = "Ausstrahlung in", multiple = true).copy(collapsedByDefault = true)
            )
        ),
        template(
            id = "physical_limitation", name = "Körperliche Einschränkung", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "limitation_type", "Art",
                    listOf(
                        "walking" to "Gehen", "standing" to "Stehen", "gripping" to "Greifen",
                        "lifting" to "Heben", "bending" to "Bücken", "speaking" to "Sprechen"
                    ),
                    multiple = true, allowOther = true
                ),
                scale0to10(),
                durationField()
            )
        ),
        // Erschöpfung/Fatigue kommt auch in Gruppe E vor. Es gibt nur diese eine Vorlage.
        template(
            id = "fatigue", name = "Erschöpfung/Fatigue", eventType = SYMPTOM, group = group,
            fields = listOf(scale0to10(), durationField())
        ),
        template(
            id = "dizziness", name = "Schwindel", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "dizziness_type", "Art",
                    listOf(
                        "spinning" to "Drehschwindel", "swaying" to "Schwankschwindel",
                        "lightheaded" to "Benommenheit", "faint" to "Gefühl, ohnmächtig zu werden"
                    ),
                    allowOther = true
                ),
                scale0to10(),
                durationField()
            )
        ),
        template(
            id = "visual_disturbance", name = "Sehstörung", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "visual_type", "Art",
                    listOf(
                        "blurred" to "Verschwommen", "double" to "Doppelbilder",
                        "flickering" to "Flimmern oder Lichtblitze", "field_loss" to "Teile des Sichtfelds fehlen"
                    ),
                    allowOther = true
                ),
                choiceField(
                    "side", "Betroffene Seite",
                    listOf("left" to "Linkes Auge", "right" to "Rechtes Auge", "both" to "Beide Augen")
                ),
                durationField()
            )
        ),
        template(
            id = "sensory_disturbance", name = "Sensibilitätsstörung", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "sensory_type", "Art",
                    listOf(
                        "tingling" to "Kribbeln", "numbness" to "Taubheitsgefühl",
                        "burning" to "Brennen", "hypersensitivity" to "Überempfindlichkeit"
                    ),
                    allowOther = true
                ),
                bodyRegionField(multiple = true),
                scale0to10(),
                durationField()
            )
        ),
        // Eigene Ja/Nein-Auswahl. Ein Aura-Tag zählt nur bei bewusster Angabe, nicht allein durch das Trackable.
        template(
            id = "aura", name = "Aura", eventType = SYMPTOM, group = group,
            fields = listOf(
                triStateField("aura_present", "Aura aufgetreten", required = true),
                textField("aura_description", "Beschreibung", multiline = true)
            ),
            needsReview = false
        ),
        template(
            id = "sensitivity", name = "Reizempfindlichkeit", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "stimuli", "Reize",
                    listOf("light" to "Licht", "sound" to "Geräusche", "smell" to "Gerüche", "touch" to "Berührung"),
                    multiple = true
                ),
                scale0to10()
            )
        ),
        template(
            id = "nausea", name = "Übelkeit", eventType = SYMPTOM, group = group,
            fields = listOf(scale0to10(), durationField())
        ),
        template(
            id = "balance_problems", name = "Gleichgewichtsprobleme", eventType = SYMPTOM, group = group,
            fields = listOf(scale0to10(), durationField())
        ),
        // Deckt auch "Konzentrationsfähigkeit" aus Gruppe E ab (sachlich dieselbe Beobachtung).
        template(
            id = "concentration_problems", name = "Konzentrationsprobleme", eventType = SYMPTOM, group = group,
            fields = listOf(scale0to10(), durationField())
        )
    )
}
