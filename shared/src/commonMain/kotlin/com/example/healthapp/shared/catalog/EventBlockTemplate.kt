package com.example.healthapp.shared.catalog

import com.example.healthapp.shared.data.event.EventDefinitionEntity
import com.example.healthapp.shared.data.event.EventType
import com.example.healthapp.shared.data.event.field.FieldDefinition
import com.example.healthapp.shared.data.event.field.FieldJson
import kotlin.time.Instant

/** Thematische Gruppen des Katalogs (Abschnitte A bis H der Fachvorgabe). */
enum class BlockGroup {
    /** A: Beschwerden, Schmerzen, Neurologie. */
    COMPLAINTS_PAIN_NEUROLOGY,

    /** B: Medikamente und Behandlung. */
    MEDICATION_TREATMENT,

    /** C: Körperliche Messwerte. */
    MEASUREMENTS,

    /** D: Verdauung, Lebensmittel, Ausscheidung. */
    DIGESTION_FOOD_EXCRETION,

    /** E: Schlaf, Energie, Stimmung, Alltag. */
    SLEEP_ENERGY_MOOD_DAILY,

    /** F: Zyklus, Hormone, körperliche Veränderungen. */
    CYCLE_HORMONES,

    /** G: Atemwege, Allergien und Haut. */
    RESPIRATORY_ALLERGY_SKIN,

    /** H: Weitere Themen. */
    FURTHER
}

/**
 * Ein fertiger Eventbaustein im Code: eine Vorlage für eine [EventDefinitionEntity].
 *
 * Vorlagen werden nicht in die Datenbank geschrieben. Erst wenn ein Trackable angelegt wird, wird die
 * Vorlage als eigene Definition **kopiert** ([toEventDefinition]). Mehrere Trackables mit derselben Vorlage
 * haben danach voneinander unabhängige Definitionen.
 *
 * @property id Stabile Kennung der Vorlage im Code, z. B. `"blood_pressure"`. Nie ändern.
 * @property name Deutscher Name, wie ihn die Nutzerin sieht (Rückfall, bis es String-Ressourcen gibt).
 * @property eventType Eventtyp der Definition. Auswertungen hängen daran, nicht am Namen.
 * @property group Thematische Gruppe für die Auswahl.
 * @property fields Geordnete Felder. Jede Vorlage endet mit dem eingeklappten Feld "Anmerkung".
 * @property repeatable `true`, wenn die Oberfläche mehrere Einträge sammeln darf (z. B. Medikamente).
 *   Jeder bestätigte Eintrag wird beim Speichern ein eigenes Event. `false` = ein Event je Erfassung.
 *   Wichtig: Dieses Kennzeichen existiert bisher nur in der Vorlage. Nach dem Kopieren gibt es dafür
 *   noch keinen Speicherort (siehe DATA_MODEL, Abschnitt 8).
 * @property needsReview `true`, wenn Felder oder Antwortlisten Vorschläge sind, die noch fachlich
 *   geprüft werden müssen.
 */
data class EventBlockTemplate(
    val id: String,
    val name: String,
    val eventType: EventType,
    val group: BlockGroup,
    val fields: List<FieldDefinition>,
    val repeatable: Boolean = false,
    val needsReview: Boolean = true
) {

    /**
     * Erzeugt aus der Vorlage eine neue Definition (Kopie). Die Funktion schreibt nichts in die Datenbank,
     * das Speichern übernimmt später das Repository beim Anlegen des Trackables.
     *
     * @param definitionId Neue, eindeutige ID der Kopie.
     * @param now Zeitpunkt der Erstellung.
     */
    fun toEventDefinition(definitionId: String, now: Instant): EventDefinitionEntity =
        EventDefinitionEntity(
            id = definitionId,
            name = name,
            eventType = eventType,
            fieldsJson = FieldJson.encodeFields(fields),
            isPredefined = true,
            updatedAt = now
        )
}
