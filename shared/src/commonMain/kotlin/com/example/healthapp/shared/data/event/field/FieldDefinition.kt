package com.example.healthapp.shared.data.event.field

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Beschreibt ein einzelnes Eingabefeld einer EventDefinition. Eine Definition besitzt eine geordnete
 * Liste solcher Felder (gespeichert als JSON in `EventDefinition.fieldsJson`).
 *
 * Die Felddefinition enthält bewusst **keinen Vorgabewert**: Jedes Feld startet unbeantwortet.
 * Ein leeres Feld ist etwas anderes als eine bewusste 0 oder ein bewusstes "Nein".
 *
 * @property id Stabile ID innerhalb der Definition. Gespeicherte Werte hängen an dieser ID, sie darf
 *   nie geändert werden. Die Oberfläche nutzt sie später auch als Schlüssel für übersetzte Beschriftungen.
 * @property label Deutsche Beschriftung. Sie dient als Rückfall, solange es keine String-Ressource gibt.
 * @property required `true`, wenn das Feld ausgefüllt sein muss, sobald der Baustein überhaupt benutzt wird.
 *   Ein komplett leerer Baustein ist nie ein Fehler, er erzeugt nur kein Event.
 * @property collapsedByDefault `true`, wenn die Oberfläche das Feld zunächst eingeklappt zeigen soll.
 *   Eingeklappt heißt nur ausgeblendet: Bereits eingegebene Werte bleiben erhalten.
 */
@Serializable
sealed interface FieldDefinition {
    val id: String
    val label: String
    val required: Boolean
    val collapsedByDefault: Boolean
}

/** Freitext, kurz (eine Zeile) oder mehrzeilig. */
@Serializable
@SerialName("text")
data class TextFieldDefinition(
    override val id: String,
    override val label: String,
    override val required: Boolean = false,
    override val collapsedByDefault: Boolean = false,
    val multiline: Boolean = false
) : FieldDefinition

/**
 * Eigene Begriffe als Chips mit Vorschlägen (z. B. Medikamentenname).
 *
 * @property maxTerms Höchstzahl der Begriffe, `null` heißt unbegrenzt. Ein Medikamentenname hat genau einen Begriff.
 */
@Serializable
@SerialName("terms")
data class TermsFieldDefinition(
    override val id: String,
    override val label: String,
    override val required: Boolean = false,
    override val collapsedByDefault: Boolean = false,
    val maxTerms: Int? = null
) : FieldDefinition

/**
 * Zahlenwert, mit oder ohne Einheit.
 *
 * - **Ohne Einheit** ([units] leer): z. B. Anzahlen. Grenzen und Nachkommastellen stehen am Feld.
 * - **Mit Einheit:** [units] listet die zulässigen Einheiten, alle aus derselben [UnitGroup]. Gespeichert wird
 *   der Zahlenwert **zusammen mit der gewählten Einheit** ([NumberValue]). Eine Zahl ohne Einheit ist dann
 *   unvollständig. Die Grenzen gehören zur jeweiligen Einheit. Hat ein Feld nur eine Einheit, zeigt die
 *   Oberfläche sie nur an.
 *
 * @property decimals Erlaubte Nachkommastellen bei Feldern ohne Einheit (0 = nur ganze Zahlen).
 * @property min Kleinster erlaubter Wert bei Feldern ohne Einheit. Technische Eingabegrenze, keine medizinische Bewertung.
 * @property max Größter erlaubter Wert bei Feldern ohne Einheit.
 * @property isCounter `true` für Zählwerte ("Anzahl"), die Oberfläche kann dann Plus/Minus anbieten.
 * @property units Zulässige Einheiten, siehe oben.
 */
@Serializable
@SerialName("number")
data class NumberFieldDefinition(
    override val id: String,
    override val label: String,
    override val required: Boolean = false,
    override val collapsedByDefault: Boolean = false,
    val decimals: Int = 0,
    val min: Double? = null,
    val max: Double? = null,
    val isCounter: Boolean = false,
    val units: List<NumberUnit> = emptyList()
) : FieldDefinition {

    init {
        require(units.map { it.unit }.distinct().size == units.size) {
            "Feld $id: Eine Einheit darf nur einmal vorkommen."
        }
        require(units.map { it.unit.group }.distinct().size <= 1) {
            "Feld $id: Alle zulässigen Einheiten müssen zur selben Einheitengruppe gehören."
        }
    }
}

/**
 * Skala mit ganzen Zahlen von [min] bis [max] in Schritten von [step].
 * Beginnt nie mit einer Vorauswahl.
 *
 * @property minLabel Beschriftung am unteren Ende, `null` heißt keine.
 * @property maxLabel Beschriftung am oberen Ende, `null` heißt keine.
 */
@Serializable
@SerialName("scale")
data class ScaleFieldDefinition(
    override val id: String,
    override val label: String,
    override val required: Boolean = false,
    override val collapsedByDefault: Boolean = false,
    val min: Int,
    val max: Int,
    val step: Int = 1,
    val minLabel: String? = null,
    val maxLabel: String? = null
) : FieldDefinition

/** Eine Antwortmöglichkeit eines Auswahlfeldes. Die [id] ist stabil, das [label] ist der deutsche Text. */
@Serializable
data class ChoiceOption(
    val id: String,
    val label: String
)

/**
 * Einfach- oder Mehrfachauswahl.
 *
 * @property allowMultiple `true` = mehrere Optionen wählbar.
 * @property allowOther `true` = zusätzlich "Anders" mit eigenem Text.
 */
@Serializable
@SerialName("choice")
data class ChoiceFieldDefinition(
    override val id: String,
    override val label: String,
    override val required: Boolean = false,
    override val collapsedByDefault: Boolean = false,
    val options: List<ChoiceOption>,
    val allowMultiple: Boolean = false,
    val allowOther: Boolean = false
) : FieldDefinition

/** Ja / Nein / Unbekannt. Keine der drei Antworten ist vorausgewählt. */
@Serializable
@SerialName("triState")
data class TriStateFieldDefinition(
    override val id: String,
    override val label: String,
    override val required: Boolean = false,
    override val collapsedByDefault: Boolean = false
) : FieldDefinition

/** Datum und Uhrzeit (z. B. Einnahmezeitpunkt, Einschlafzeit). */
@Serializable
@SerialName("dateTime")
data class DateTimeFieldDefinition(
    override val id: String,
    override val label: String,
    override val required: Boolean = false,
    override val collapsedByDefault: Boolean = false
) : FieldDefinition

/**
 * Dauer in ganzen Minuten. Die Dauer einer konkreten Beobachtung steht ausschließlich hier (im `valuesJson`
 * des Events), nicht mehr als Spalte am Event. Ein Baustein bekommt nur dann ein Dauerfeld, wenn die Dauer
 * für seinen Dokumentationszweck sinnvoll ist (z. B. eine Schwindelepisode, nicht Blutdruck oder Medikament).
 *
 * Gespeichert wird einheitlich in Minuten. Die Oberfläche erfasst und zeigt standardmäßig Stunden und Minuten.
 * Die Dauer eines Events gilt nur für dieses Event. Sie wird nie automatisch als Dauer eines Trackables oder
 * eines Krankheitsbildes gedeutet.
 */
@Serializable
@SerialName("duration")
data class DurationFieldDefinition(
    override val id: String,
    override val label: String,
    override val required: Boolean = false,
    override val collapsedByDefault: Boolean = false
) : FieldDefinition

/**
 * Bewusste Ereignisbestätigung ("Stuhlgang hat stattgefunden"). Das Feld hat nur einen Zustand:
 * bestätigt oder nicht beantwortet. So kann ein Baustein ohne weitere Angaben ein Event erzeugen,
 * ohne dass es eine Sonderregel für leere Events braucht.
 */
@Serializable
@SerialName("confirmation")
data class ConfirmationFieldDefinition(
    override val id: String,
    override val label: String,
    override val required: Boolean = false,
    override val collapsedByDefault: Boolean = false
) : FieldDefinition
