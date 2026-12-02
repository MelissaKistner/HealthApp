package com.example.healthapp.shared.catalog

import com.example.healthapp.shared.data.event.EventType.ACTIVITY
import com.example.healthapp.shared.data.event.EventType.OBSERVATION
import com.example.healthapp.shared.data.event.EventType.SLEEP_RECOVERY

/**
 * Gruppe E: Schlaf, Energie, Stimmung, Alltag.
 *
 * Erschöpfung/Fatigue und Konzentration stehen bereits in Gruppe A und werden dort wiederverwendet.
 * Stimmung hat bewusst keine Intensitätsskala. Angst, Stress und innere Unruhe sind eigene Bausteine.
 */
internal object SleepAndMoodTemplates {

    private val group = BlockGroup.SLEEP_ENERGY_MOOD_DAILY

    /** Feld-IDs des Schlaf-Bausteins. Die Schlafdauer-Berechnung ([SleepDuration]) greift darauf zu. */
    const val SLEEP_BEDTIME_ID = "bedtime"
    const val SLEEP_WAKE_TIME_ID = "wake_time"
    const val SLEEP_AWAKE_MINUTES_ID = "awake_minutes"

    val all = listOf(
        // Einschlaf- und Aufwachzeit sind Pflicht. Im Kalender zählt später das Aufwachdatum.
        template(
            id = "sleep", name = "Schlaf", eventType = SLEEP_RECOVERY, group = group,
            fields = listOf(
                dateTimeField(SLEEP_BEDTIME_ID, "Schlafbeginn", required = true),
                dateTimeField(SLEEP_WAKE_TIME_ID, "Aufgewacht", required = true),
                numberField("interruptions", "Anzahl Unterbrechungen", min = 0.0, max = 50.0, isCounter = true),
                durationField(SLEEP_AWAKE_MINUTES_ID, "Wachphasen insgesamt (ungefähr)"),
                scale0to10(id = "quality", label = "Schlafqualität")
            )
        ),
        template(
            id = "sleep_quality", name = "Schlafqualität", eventType = SLEEP_RECOVERY, group = group,
            fields = listOf(scale0to10(id = "quality", label = "Schlafqualität", required = true))
        ),
        template(
            id = "falling_asleep_problems", name = "Einschlafprobleme", eventType = SLEEP_RECOVERY, group = group,
            fields = listOf(
                triStateField("problems_present", "Einschlafprobleme", required = true),
                durationField(label = "Dauer bis zum Einschlafen")
            )
        ),
        template(
            id = "night_waking", name = "Nächtliches Erwachen", eventType = SLEEP_RECOVERY, group = group,
            fields = listOf(
                numberField("count", "Anzahl", min = 0.0, max = 50.0, isCounter = true),
                durationField(label = "Gesamtdauer (ungefähr)")
            )
        ),
        template(
            id = "daytime_sleepiness", name = "Tagesmüdigkeit", eventType = SLEEP_RECOVERY, group = group,
            fields = listOf(scale0to10(required = true))
        ),
        template(
            id = "sleep_irregularity", name = "Schlafbezogene Auffälligkeit", eventType = SLEEP_RECOVERY, group = group,
            fields = listOf(
                choiceField(
                    "irregularity", "Auffälligkeit",
                    listOf(
                        "restless" to "Unruhiger Schlaf", "snoring" to "Schnarchen", "nightmares" to "Albträume",
                        "early_waking" to "Sehr frühes Erwachen", "teeth_grinding" to "Zähneknirschen"
                    ),
                    multiple = true, allowOther = true
                ),
                textField("irregularity_text", "Beschreibung", multiline = true)
            )
        ),
        template(
            id = "energy_level", name = "Energielevel", eventType = OBSERVATION, group = group,
            fields = listOf(scale0to10(id = "level", label = "Energielevel", required = true))
        ),
        template(
            id = "exertion_tolerance", name = "Belastbarkeit", eventType = OBSERVATION, group = group,
            fields = listOf(
                scale0to10(id = "level", label = "Belastbarkeit", required = true),
                choiceField(
                    "load_type", "Belastungsart",
                    listOf("physical" to "Körperlich", "mental" to "Geistig", "social" to "Sozial"),
                    allowOther = true
                )
            )
        ),
        template(
            id = "recovery_after_exertion", name = "Erholung nach Belastung", eventType = SLEEP_RECOVERY, group = group,
            fields = listOf(
                choiceField(
                    "change", "Erholung",
                    listOf(
                        "faster" to "Schneller als gewöhnlich", "usual" to "Wie gewöhnlich",
                        "slower" to "Langsamer als gewöhnlich", "not_recovered" to "Noch nicht erholt"
                    ),
                    required = true
                ),
                durationField()
            )
        ),
        template(
            id = "mood", name = "Stimmung", eventType = OBSERVATION, group = group,
            fields = listOf(
                choiceField(
                    "moods", "Stimmung",
                    listOf(
                        "balanced" to "Ausgeglichen", "good" to "Gut", "cheerful" to "Fröhlich", "calm" to "Ruhig",
                        "tense" to "Angespannt", "irritable" to "Gereizt", "sad" to "Traurig",
                        "tearful" to "Den Tränen nahe", "restless" to "Unruhig"
                    ),
                    required = true, multiple = true, allowOther = true
                )
            )
        ),
        template(
            id = "stress", name = "Stress/Anspannung", eventType = OBSERVATION, group = group,
            fields = listOf(scale0to10(required = true))
        ),
        template(
            id = "anxiety", name = "Angstgefühl", eventType = OBSERVATION, group = group,
            fields = listOf(scale0to10(required = true), durationField())
        ),
        template(
            id = "inner_restlessness", name = "Innere Unruhe", eventType = OBSERVATION, group = group,
            fields = listOf(scale0to10(required = true))
        ),
        template(
            id = "motivation", name = "Motivation/Antrieb", eventType = OBSERVATION, group = group,
            fields = listOf(scale0to10(id = "level", label = "Antrieb", required = true))
        ),
        template(
            id = "daily_impact", name = "Einfluss auf den Alltag", eventType = OBSERVATION, group = group,
            fields = listOf(
                choiceField(
                    "impact", "Einschränkung",
                    listOf(
                        "none" to "Keine", "mild" to "Leichte", "moderate" to "Mittlere",
                        "strong" to "Starke", "complete" to "Vollständige"
                    ),
                    required = true
                )
            )
        ),
        template(
            id = "daily_capacity", name = "Arbeits-/Schul-/Alltagsfähigkeit", eventType = OBSERVATION, group = group,
            fields = listOf(
                choiceField(
                    "capacity", "Fähigkeit",
                    listOf("normal" to "Normal", "limited" to "Eingeschränkt", "not_possible" to "Nicht möglich"),
                    required = true
                ),
                choiceField(
                    "area", "Bereich",
                    listOf("work" to "Arbeit", "school" to "Schule", "everyday" to "Alltag")
                )
            )
        ),
        template(
            id = "physical_activity", name = "Aktivität/Bewegung", eventType = ACTIVITY, group = group,
            fields = listOf(
                termsField("activity", "Art", required = true, maxTerms = 1),
                durationField(),
                choiceField(
                    "intensity", "Intensität",
                    listOf("light" to "Leicht", "moderate" to "Mittel", "strong" to "Intensiv")
                )
            ),
            repeatable = true
        ),
        template(
            id = "rest_phase", name = "Ruhe-/Erholungsphase", eventType = SLEEP_RECOVERY, group = group,
            fields = listOf(
                durationField(required = true),
                choiceField(
                    "effect", "Wirkung",
                    listOf(
                        "none" to "Keine", "slight" to "Leicht", "moderate" to "Mäßig", "clear" to "Deutlich"
                    )
                )
            )
        )
    )
}
