package com.example.healthapp.shared.catalog

import com.example.healthapp.shared.data.event.EventType
import com.example.healthapp.shared.data.event.field.ChoiceFieldDefinition
import com.example.healthapp.shared.data.event.field.ChoiceOption
import com.example.healthapp.shared.data.event.field.ConfirmationFieldDefinition
import com.example.healthapp.shared.data.event.field.DateTimeFieldDefinition
import com.example.healthapp.shared.data.event.field.DurationFieldDefinition
import com.example.healthapp.shared.data.event.field.FieldDefinition
import com.example.healthapp.shared.data.event.field.MeasurementUnit
import com.example.healthapp.shared.data.event.field.NumberFieldDefinition
import com.example.healthapp.shared.data.event.field.NumberUnit
import com.example.healthapp.shared.data.event.field.ScaleFieldDefinition
import com.example.healthapp.shared.data.event.field.TermsFieldDefinition
import com.example.healthapp.shared.data.event.field.TextFieldDefinition
import com.example.healthapp.shared.data.event.field.TriStateFieldDefinition

// Kleine Hilfsfunktionen, damit die Vorlagen kurz und einheitlich bleiben.
// Sie gelten nur für den Katalog, daher `internal`.

/** Feld-ID der Anmerkung, die jede Vorlage am Ende besitzt. */
internal const val REMARK_FIELD_ID = "remark"

/** Baut eine Vorlage und hängt immer das eingeklappte Feld "Anmerkung" an (gehört zum Event des Bausteins). */
internal fun template(
    id: String,
    name: String,
    eventType: EventType,
    group: BlockGroup,
    fields: List<FieldDefinition>,
    repeatable: Boolean = false,
    needsReview: Boolean = true
): EventBlockTemplate {
    val remark = TextFieldDefinition(
        id = REMARK_FIELD_ID,
        label = "Anmerkung",
        multiline = true,
        collapsedByDefault = true
    )
    return EventBlockTemplate(id, name, eventType, group, fields + remark, repeatable, needsReview)
}

/** Skala 0 bis 10 ohne Vorauswahl. */
internal fun scale0to10(
    id: String = "intensity",
    label: String = "Stärke",
    required: Boolean = false
) = ScaleFieldDefinition(id = id, label = label, required = required, min = 0, max = 10)

internal fun durationField(
    id: String = "duration",
    label: String = "Dauer",
    required: Boolean = false,
    collapsed: Boolean = false
) = DurationFieldDefinition(id, label, required, collapsed)

internal fun dateTimeField(
    id: String,
    label: String,
    required: Boolean = false,
    collapsed: Boolean = false
) = DateTimeFieldDefinition(id, label, required, collapsed)

internal fun triStateField(id: String, label: String, required: Boolean = false) =
    TriStateFieldDefinition(id = id, label = label, required = required)

internal fun confirmationField(id: String, label: String) =
    ConfirmationFieldDefinition(id = id, label = label)

internal fun textField(
    id: String,
    label: String,
    required: Boolean = false,
    multiline: Boolean = false,
    collapsed: Boolean = false
) = TextFieldDefinition(id, label, required, collapsed, multiline)

internal fun termsField(
    id: String,
    label: String,
    required: Boolean = false,
    maxTerms: Int? = null,
    collapsed: Boolean = false
) = TermsFieldDefinition(id, label, required, collapsed, maxTerms)

/** Zahl ohne Einheit (z. B. Anzahlen). Für Zahlen mit Einheit siehe [measurementField]. */
internal fun numberField(
    id: String,
    label: String,
    decimals: Int = 0,
    min: Double? = null,
    max: Double? = null,
    required: Boolean = false,
    isCounter: Boolean = false,
    collapsed: Boolean = false
) = NumberFieldDefinition(id, label, required, collapsed, decimals, min, max, isCounter)

/** Eine zulässige Einheit mit ihren Grenzen. */
internal fun unit(unit: MeasurementUnit, min: Double, max: Double, decimals: Int = 0) =
    NumberUnit(unit, decimals, min, max)

/** Zahl mit Einheit. Gespeichert wird der Wert zusammen mit der gewählten Einheit. */
internal fun measurementField(
    id: String,
    label: String,
    units: List<NumberUnit>,
    required: Boolean = false,
    collapsed: Boolean = false
) = NumberFieldDefinition(id = id, label = label, required = required, collapsedByDefault = collapsed, units = units)

/** Auswahl. Die Optionen werden als Paare aus stabiler ID und deutschem Text angegeben. */
internal fun choiceField(
    id: String,
    label: String,
    options: List<Pair<String, String>>,
    required: Boolean = false,
    multiple: Boolean = false,
    allowOther: Boolean = false,
    collapsed: Boolean = false
) = ChoiceFieldDefinition(
    id = id,
    label = label,
    required = required,
    collapsedByDefault = collapsed,
    options = options.map { (optionId, optionLabel) -> ChoiceOption(optionId, optionLabel) },
    allowMultiple = multiple,
    allowOther = allowOther
)

// ---- Antwortlisten, die in mehreren Vorlagen vorkommen ----

/**
 * Körperregionen als Auswahl. Eine eigene Feldart `BodyRegion` ist erst für Stufe 3 vorgesehen,
 * bis dahin ist die Region eine Auswahlliste (Beschluss 30.11.2026).
 */
internal val bodyRegionOptions = listOf(
    "head" to "Kopf",
    "face_jaw" to "Gesicht/Kiefer",
    "neck" to "Nacken/Hals",
    "shoulder" to "Schulter",
    "arm" to "Arm",
    "hand" to "Hand",
    "chest" to "Brust",
    "upper_back" to "Oberer Rücken",
    "lower_back" to "Unterer Rücken",
    "abdomen" to "Bauch",
    "pelvis" to "Becken/Unterleib",
    "hip" to "Hüfte",
    "leg" to "Bein",
    "knee" to "Knie",
    "foot" to "Fuß",
    "whole_body" to "Ganzer Körper"
)

internal fun bodyRegionField(
    id: String = "region",
    label: String = "Körperregion",
    multiple: Boolean = false
) = choiceField(id, label, bodyRegionOptions, multiple = multiple, allowOther = true)

/** Subjektive Wirkung einer Einnahme oder Anwendung. "Noch nicht beurteilt" kann später ersetzt werden. */
internal val effectOptions = listOf(
    "not_assessed" to "Noch nicht beurteilt",
    "none" to "Keine Wirkung",
    "low" to "Geringe Wirkung",
    "moderate" to "Mäßige Wirkung",
    "good" to "Gute Wirkung",
    "complete" to "Vollständige Wirkung"
)

internal fun effectField(id: String = "effect", label: String = "Wirkung") =
    choiceField(id, label, effectOptions)

/** Zulässige Dosierungseinheiten mit Grenzen. Zwei Nachkommastellen erlauben z. B. 0,5 Tabletten. */
private val doseUnits = listOf(
    MeasurementUnit.DOSE_MILLIGRAM, MeasurementUnit.DOSE_MICROGRAM, MeasurementUnit.DOSE_GRAM,
    MeasurementUnit.DOSE_MILLILITER, MeasurementUnit.DOSE_DROPS, MeasurementUnit.DOSE_PUFFS,
    MeasurementUnit.DOSE_TABLETS, MeasurementUnit.DOSE_CAPSULES, MeasurementUnit.DOSE_PATCHES,
    MeasurementUnit.DOSE_SUPPOSITORIES, MeasurementUnit.DOSE_SACHETS, MeasurementUnit.DOSE_UNITS
).map { unit(it, min = 0.01, max = 100000.0, decimals = 2) }

/**
 * Dosierung: Menge und Einheit sind **ein** Wert. Eine Zahl ohne Einheit ist nie eine vollständige Dosierung.
 * Das Feld ist standardmäßig eingeklappt ("Dosierung angeben"). Die App merkt sich weder Dosierungen noch
 * die zuletzt gewählte Dosierungseinheit und rechnet nie zwischen Wirkstoffmenge und Darreichungsmenge um.
 */
internal fun doseField(id: String = "dose", label: String = "Dosierung") =
    measurementField(id, label, doseUnits, collapsed = true)
