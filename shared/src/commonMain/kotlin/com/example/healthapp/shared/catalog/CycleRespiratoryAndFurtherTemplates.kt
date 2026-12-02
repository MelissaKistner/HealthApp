package com.example.healthapp.shared.catalog

import com.example.healthapp.shared.data.event.EventType.BODILY_PROCESS
import com.example.healthapp.shared.data.event.EventType.EXPOSURE
import com.example.healthapp.shared.data.event.EventType.MEASUREMENT
import com.example.healthapp.shared.data.event.EventType.OBSERVATION
import com.example.healthapp.shared.data.event.EventType.SYMPTOM
import com.example.healthapp.shared.data.event.field.MeasurementUnit

/**
 * Gruppe F: Zyklus, Hormone, körperliche Veränderungen.
 *
 * Menstruationsblutung und Blutungsstärke sind hier nur als Bausteine vorbereitet. Die fortlaufende
 * Zeitraumlogik (Beginn, automatische Tageseinträge, bewusstes Ende) ist fachlich beschlossen, technisch
 * aber noch nicht spezifiziert und steht in DATA_MODEL, Abschnitt 8. "Zyklusbeschwerden" ist keine eigene
 * Vorlage, sondern die "Allgemeine Beschwerde" in einem Zyklus-Trackable.
 */
internal object CycleTemplates {

    private val group = BlockGroup.CYCLE_HORMONES

    val all = listOf(
        template(
            id = "menstrual_bleeding", name = "Menstruationsblutung", eventType = BODILY_PROCESS, group = group,
            fields = listOf(
                choiceField(
                    "bleeding_step", "Blutung",
                    listOf("begin" to "Beginn", "end" to "Ende"),
                    required = true
                )
            )
        ),
        // "Keine Blutung" ist eine gültige Antwort. Nicht beantwortet ist etwas anderes.
        template(
            id = "bleeding_intensity", name = "Blutungsstärke", eventType = BODILY_PROCESS, group = group,
            fields = listOf(
                choiceField(
                    "strength", "Stärke",
                    listOf(
                        "none" to "Keine Blutung", "spotting" to "Schmierblutung", "light" to "Leicht",
                        "medium" to "Mittel", "heavy" to "Stark", "very_heavy" to "Sehr stark"
                    ),
                    required = true
                )
            )
        ),
        template(
            id = "intermenstrual_bleeding", name = "Zwischenblutung", eventType = BODILY_PROCESS, group = group,
            fields = listOf(
                choiceField(
                    "strength", "Stärke",
                    listOf(
                        "spotting" to "Schmierblutung", "light" to "Leicht", "medium" to "Mittel", "heavy" to "Stark"
                    )
                ),
                durationField()
            )
        ),
        template(
            id = "pelvic_cramps", name = "Unterleibskrämpfe", eventType = SYMPTOM, group = group,
            fields = listOf(scale0to10(label = "Intensität"), durationField())
        ),
        template(
            id = "cervical_mucus", name = "Zervixschleim", eventType = BODILY_PROCESS, group = group,
            fields = listOf(
                choiceField(
                    "observation", "Beobachtung",
                    listOf(
                        "dry" to "Trocken", "sticky" to "Klebrig", "creamy" to "Cremig",
                        "watery" to "Wässrig", "stretchy" to "Spinnbar, eiweißartig"
                    ),
                    required = true
                )
            )
        ),
        template(
            id = "basal_temperature", name = "Basaltemperatur", eventType = MEASUREMENT, group = group,
            fields = listOf(
                measurementField(
                    "value", "Temperatur",
                    listOf(
                        unit(MeasurementUnit.CELSIUS, 30.0, 45.0, decimals = 2),
                        unit(MeasurementUnit.FAHRENHEIT, 86.0, 113.0, decimals = 2)
                    ),
                    required = true
                )
            )
        ),
        template(
            id = "hot_flash", name = "Hitzewallung", eventType = SYMPTOM, group = group,
            fields = listOf(
                confirmationField("occurred", "Hitzewallung hat stattgefunden"),
                scale0to10(),
                durationField()
            ),
            repeatable = true
        ),
        template(
            id = "night_sweats", name = "Nächtliches Schwitzen", eventType = SYMPTOM, group = group,
            fields = listOf(
                scale0to10(),
                numberField("frequency", "Häufigkeit in der Nacht", min = 1.0, max = 50.0, isCounter = true)
            )
        ),
        template(
            id = "body_changes", name = "Körperliche Veränderungen", eventType = OBSERVATION, group = group,
            fields = listOf(
                choiceField(
                    "changes", "Veränderungen",
                    listOf(
                        "breast_tenderness" to "Brustspannen", "skin" to "Hautveränderungen",
                        "sleep" to "Schlafveränderungen", "libido" to "Libidoveränderungen",
                        "appetite" to "Appetitveränderungen", "energy" to "Energieveränderungen"
                    ),
                    required = true, multiple = true, allowOther = true
                )
            )
        )
    )
}

/**
 * Gruppe G: Atemwege, Allergien und Haut. Alle Felder und Antwortlisten sind Vorschläge zur Prüfung.
 *
 * Beobachtete Beschwerden ([SYMPTOM]) und möglicher Umweltkontakt ([EXPOSURE]) sind getrennte Bausteine.
 * Ein Zusammenhang wird nie im Baustein selbst als Ursache gespeichert.
 */
internal object RespiratoryAllergySkinTemplates {

    private val group = BlockGroup.RESPIRATORY_ALLERGY_SKIN

    val all = listOf(
        template(
            id = "cough", name = "Husten", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "cough_type", "Art",
                    listOf("dry" to "Trocken", "productive" to "Mit Auswurf", "fits" to "Anfallsartig"),
                    allowOther = true
                ),
                scale0to10(),
                durationField()
            )
        ),
        template(
            id = "shortness_of_breath", name = "Atemnot", eventType = SYMPTOM, group = group,
            fields = listOf(
                scale0to10(),
                choiceField(
                    "situation", "Situation",
                    listOf("rest" to "In Ruhe", "exertion" to "Bei Belastung", "lying" to "Im Liegen"),
                    multiple = true, allowOther = true
                ),
                durationField()
            )
        ),
        template(
            id = "respiratory_complaints", name = "Atemwegsbeschwerden", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "complaint_type", "Art",
                    listOf(
                        "tightness" to "Engegefühl", "wheezing" to "Pfeifende Atmung",
                        "blocked_nose" to "Verstopfte Nase", "sore_throat" to "Halsbeschwerden",
                        "irritation" to "Reizgefühl"
                    ),
                    multiple = true, allowOther = true
                ),
                scale0to10(),
                durationField()
            )
        ),
        template(
            id = "asthma_symptoms", name = "Asthmasymptome", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "symptoms", "Symptome",
                    listOf(
                        "wheezing" to "Pfeifende Atmung", "tightness" to "Engegefühl in der Brust",
                        "cough" to "Husten", "breathlessness" to "Kurzatmigkeit"
                    ),
                    multiple = true
                ),
                scale0to10(),
                durationField()
            )
        ),
        template(
            id = "allergic_complaints", name = "Allergische Beschwerden", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "allergic_type", "Art",
                    listOf(
                        "sneezing" to "Niesen", "runny_nose" to "Fließschnupfen", "itchy_eyes" to "Juckende Augen",
                        "skin" to "Hautreaktion", "breathing" to "Atembeschwerden"
                    ),
                    multiple = true, allowOther = true
                ),
                scale0to10(),
                durationField()
            )
        ),
        template(
            id = "skin_reaction", name = "Hautreaktion", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "reaction_type", "Art",
                    listOf(
                        "redness" to "Rötung", "hives" to "Quaddeln", "rash" to "Ausschlag",
                        "swelling" to "Schwellung", "dryness" to "Trockenheit"
                    ),
                    multiple = true, allowOther = true
                ),
                bodyRegionField(multiple = true),
                scale0to10(),
                durationField()
            )
        ),
        template(
            id = "itch", name = "Juckreiz", eventType = SYMPTOM, group = group,
            fields = listOf(scale0to10(), bodyRegionField(multiple = true), durationField())
        ),
        template(
            id = "skin_condition", name = "Hautzustand", eventType = OBSERVATION, group = group,
            fields = listOf(
                choiceField(
                    "condition", "Zustand",
                    listOf(
                        "normal" to "Unauffällig", "dry" to "Trocken", "irritated" to "Gereizt",
                        "reddened" to "Gerötet", "inflamed" to "Entzündet wirkend"
                    ),
                    required = true, multiple = true
                ),
                bodyRegionField(multiple = true)
            )
        ),
        template(
            id = "wound_healing", name = "Wund-/Heilungsverlauf", eventType = OBSERVATION, group = group,
            fields = listOf(
                bodyRegionField(),
                choiceField(
                    "course", "Verlauf",
                    listOf("better" to "Besser", "unchanged" to "Unverändert", "worse" to "Schlechter"),
                    required = true
                )
            )
        ),
        template(
            id = "fever_chills", name = "Fiebergefühl/Schüttelfrost", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "feeling", "Empfinden",
                    listOf("feverish" to "Fiebergefühl", "chills" to "Schüttelfrost", "sweating" to "Schwitzen"),
                    multiple = true
                ),
                scale0to10(),
                durationField()
            )
        ),
        template(
            id = "infection_symptoms", name = "Infektsymptome", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "infection_type", "Symptome",
                    listOf(
                        "sore_throat" to "Halsschmerzen", "runny_nose" to "Schnupfen", "cough" to "Husten",
                        "aching_limbs" to "Gliederschmerzen", "fatigue" to "Abgeschlagenheit"
                    ),
                    required = true, multiple = true, allowOther = true
                ),
                scale0to10(label = "Gesamtgefühl, wie stark belastet")
            )
        ),
        template(
            id = "environmental_exposure", name = "Kontakt mit möglichen Umweltfaktoren", eventType = EXPOSURE, group = group,
            fields = listOf(
                termsField("term", "Begriff", required = true, maxTerms = 1),
                choiceField(
                    "category", "Kategorie",
                    listOf(
                        "pollen" to "Pollen", "dust" to "Staub", "animals" to "Tiere", "mold" to "Schimmel",
                        "smoke" to "Rauch", "chemicals" to "Chemikalien"
                    ),
                    allowOther = true
                ),
                dateTimeField("occurred_at", "Zeitpunkt")
            ),
            repeatable = true
        )
    )
}

/**
 * Gruppe H: Weitere Themen. Körperliche Aktivität steht in Gruppe E, Infektverläufe sind durch
 * "Infektsymptome" und "Fiebergefühl/Schüttelfrost" abgedeckt.
 */
internal object FurtherTemplates {

    private val group = BlockGroup.FURTHER

    val all = listOf(
        template(
            id = "mobility", name = "Beweglichkeit", eventType = OBSERVATION, group = group,
            fields = listOf(
                bodyRegionField(),
                choiceField(
                    "mobility_level", "Beweglichkeit",
                    listOf(
                        "normal" to "Wie gewöhnlich", "slightly_limited" to "Leicht eingeschränkt",
                        "clearly_limited" to "Deutlich eingeschränkt", "not_possible" to "Nicht möglich"
                    ),
                    required = true
                )
            )
        ),
        template(
            id = "swelling", name = "Schwellung", eventType = SYMPTOM, group = group,
            fields = listOf(
                bodyRegionField(),
                choiceField(
                    "swelling_level", "Ausmaß",
                    listOf("slight" to "Leicht", "moderate" to "Mäßig", "strong" to "Stark")
                ),
                durationField()
            )
        )
    )
}
