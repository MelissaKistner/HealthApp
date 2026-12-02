package com.example.healthapp.shared.catalog

import com.example.healthapp.shared.data.event.EventType.BODILY_PROCESS
import com.example.healthapp.shared.data.event.EventType.EXPOSURE
import com.example.healthapp.shared.data.event.EventType.OBSERVATION
import com.example.healthapp.shared.data.event.EventType.SYMPTOM

/**
 * Gruppe D: Verdauung, Lebensmittel, Ausscheidung.
 *
 * Übelkeit ist keine eigene Vorlage hier, sie steht bereits in Gruppe A und wird wiederverwendet.
 * Lebensmittel, Mahlzeit und vermutete Exposition sind Expositionen: Sie halten fest, was vorkam,
 * und behaupten keine Ursache.
 */
internal object DigestionTemplates {

    private val group = BlockGroup.DIGESTION_FOOD_EXCRETION

    private val amountOptions = listOf("small" to "Wenig", "normal" to "Normal", "large" to "Viel")

    val all = listOf(
        template(
            id = "general_digestive", name = "Allgemeine Verdauungsbeschwerden", eventType = SYMPTOM, group = group,
            fields = listOf(
                triStateField("digestive_present", "Verdauungsbeschwerden", required = true),
                choiceField(
                    "digestive_type", "Art",
                    listOf("stomach" to "Magen", "bowel" to "Darm", "appetite" to "Appetit"),
                    multiple = true, allowOther = true
                ),
                scale0to10()
            )
        ),
        template(
            id = "abdominal_pain", name = "Bauchschmerzen/Krämpfe", eventType = SYMPTOM, group = group,
            fields = listOf(
                scale0to10(label = "Intensität"),
                choiceField(
                    "location", "Lokalisation",
                    listOf(
                        "upper" to "Oberbauch", "lower" to "Unterbauch", "left" to "Links", "right" to "Rechts",
                        "navel" to "Um den Nabel", "whole" to "Gesamter Bauch"
                    ),
                    multiple = true
                ),
                durationField()
            )
        ),
        // Die bewusste Bestätigung reicht für ein Event. Konsistenz und Dringlichkeit sind freiwillig.
        template(
            id = "bowel_movement", name = "Stuhlgang", eventType = BODILY_PROCESS, group = group,
            fields = listOf(
                confirmationField("occurred", "Stuhlgang hat stattgefunden"),
                choiceField(
                    "bristol_type", "Stuhlform (Bristol-Skala)",
                    listOf(
                        "type_1" to "Typ 1: Einzelne harte Klumpen",
                        "type_2" to "Typ 2: Klumpig, wurstartig",
                        "type_3" to "Typ 3: Wurstartig mit Rissen",
                        "type_4" to "Typ 4: Wurst- oder schlangenartig, glatt",
                        "type_5" to "Typ 5: Weiche Klümpchen",
                        "type_6" to "Typ 6: Breiig, unscharf begrenzt",
                        "type_7" to "Typ 7: Flüssig, ohne feste Bestandteile"
                    )
                ),
                choiceField(
                    "urgency", "Dringlichkeit",
                    listOf("normal" to "Wie gewöhnlich", "increased" to "Erhöht", "very_urgent" to "Sehr dringend")
                )
            ),
            repeatable = true
        ),
        template(
            id = "vomiting", name = "Erbrechen", eventType = SYMPTOM, group = group,
            fields = listOf(
                confirmationField("occurred", "Erbrechen hat stattgefunden"),
                numberField("count", "Anzahl", min = 1.0, max = 100.0, isCounter = true),
                dateTimeField("occurred_at", "Zeitpunkt")
            ),
            repeatable = true
        ),
        template(
            id = "bloating", name = "Blähungen/Völlegefühl", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "bloating_type", "Art",
                    listOf("gas" to "Blähungen", "fullness" to "Völlegefühl", "pressure" to "Druckgefühl"),
                    multiple = true
                ),
                scale0to10(),
                durationField()
            )
        ),
        template(
            id = "heartburn", name = "Sodbrennen/Reflux", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "heartburn_type", "Art",
                    listOf("heartburn" to "Sodbrennen", "regurgitation" to "Aufstoßen", "reflux" to "Rückfluss"),
                    multiple = true
                ),
                scale0to10(),
                durationField()
            )
        ),
        // Eine ganze Mahlzeit ohne Einzelauflistung. Keine Kalorien oder Nährwerte.
        template(
            id = "meal", name = "Mahlzeit", eventType = EXPOSURE, group = group,
            fields = listOf(
                choiceField(
                    "meal_type", "Mahlzeit",
                    listOf(
                        "breakfast" to "Frühstück", "lunch" to "Mittagessen", "dinner" to "Abendessen",
                        "snack" to "Zwischenmahlzeit"
                    )
                ),
                textField("description", "Beschreibung", multiline = true),
                dateTimeField("eaten_at", "Zeitpunkt", collapsed = true)
            ),
            repeatable = true
        ),
        // Sichtbar ist zuerst nur der Name. Menge und Zeitpunkt sind eingeklappt.
        template(
            id = "food_item", name = "Einzelnes Lebensmittel", eventType = EXPOSURE, group = group,
            fields = listOf(
                termsField("food", "Lebensmittel", required = true, maxTerms = 1),
                textField("amount", "Menge", collapsed = true),
                dateTimeField("eaten_at", "Zeitpunkt", collapsed = true)
            ),
            repeatable = true
        ),
        template(
            id = "suspected_exposure", name = "Vermutete Exposition", eventType = EXPOSURE, group = group,
            fields = listOf(
                termsField("term", "Begriff", required = true, maxTerms = 1),
                choiceField(
                    "category", "Kategorie",
                    listOf(
                        "food" to "Lebensmittel", "drink" to "Getränk", "environment" to "Umgebung",
                        "substance" to "Stoff", "situation" to "Situation"
                    ),
                    allowOther = true
                ),
                dateTimeField("occurred_at", "Zeitpunkt")
            ),
            repeatable = true
        ),
        template(
            id = "appetite", name = "Appetit", eventType = OBSERVATION, group = group,
            fields = listOf(
                choiceField(
                    "appetite_level", "Appetit",
                    listOf("less" to "Weniger als gewöhnlich", "normal" to "Wie gewöhnlich", "more" to "Mehr als gewöhnlich"),
                    required = true
                )
            )
        ),
        template(
            id = "stool_irregularity", name = "Stuhlunregelmäßigkeit", eventType = OBSERVATION, group = group,
            fields = listOf(
                choiceField(
                    "irregularity_type", "Art",
                    listOf(
                        "constipation" to "Verstopfung", "diarrhea" to "Durchfall",
                        "alternating" to "Wechselnd"
                    ),
                    required = true, allowOther = true
                )
            )
        ),
        template(
            id = "urination", name = "Wasserlassen", eventType = BODILY_PROCESS, group = group,
            fields = listOf(
                confirmationField("occurred", "Wasserlassen hat stattgefunden"),
                choiceField("amount", "Menge", amountOptions),
                choiceField(
                    "abnormalities", "Auffälligkeiten",
                    listOf(
                        "burning" to "Brennen", "cloudy" to "Trüb", "color" to "Auffällige Farbe",
                        "smell" to "Auffälliger Geruch"
                    ),
                    multiple = true, allowOther = true
                )
            ),
            repeatable = true
        ),
        template(
            id = "urinary_urgency", name = "Harndrang", eventType = SYMPTOM, group = group,
            fields = listOf(
                scale0to10(),
                choiceField(
                    "onset", "Verlauf",
                    listOf("sudden" to "Plötzlich", "usual" to "Wie gewöhnlich")
                )
            )
        ),
        template(
            id = "bladder_complaints", name = "Blasenbeschwerden", eventType = SYMPTOM, group = group,
            fields = listOf(
                choiceField(
                    "bladder_type", "Art",
                    listOf(
                        "burning" to "Brennen", "pressure" to "Druckgefühl", "pain" to "Schmerzen",
                        "frequent" to "Häufiges Wasserlassen"
                    ),
                    multiple = true, allowOther = true
                ),
                scale0to10(label = "Intensität"),
                durationField()
            )
        ),
        template(
            id = "urinary_leakage", name = "Urinverlust", eventType = SYMPTOM, group = group,
            fields = listOf(
                confirmationField("occurred", "Urinverlust hat stattgefunden"),
                choiceField("amount", "Menge", amountOptions),
                choiceField(
                    "circumstances", "Umstände",
                    listOf(
                        "cough_sneeze" to "Husten oder Niesen", "exertion" to "Anstrengung",
                        "urge" to "Plötzlicher Drang"
                    ),
                    multiple = true, allowOther = true
                )
            ),
            repeatable = true
        )
    )
}
