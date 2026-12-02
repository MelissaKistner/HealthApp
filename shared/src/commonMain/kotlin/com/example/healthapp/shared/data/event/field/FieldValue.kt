package com.example.healthapp.shared.data.event.field

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Ein erfasster Wert. In `Event.valuesJson` steht eine Zuordnung von Feld-ID zu [FieldValue].
 * **Ein fehlender Eintrag bedeutet "nicht beantwortet".** Eine bewusste 0 ([ScaleValue], [NumberValue])
 * oder ein bewusstes "Nein" ([TriStateValue]) sind dagegen echte Antworten.
 */
@Serializable
sealed interface FieldValue

@Serializable
@SerialName("text")
data class TextValue(val text: String) : FieldValue

@Serializable
@SerialName("terms")
data class TermsValue(val terms: List<String>) : FieldValue

/**
 * Zahlenwert mit der tatsächlich gewählten Einheit. Bei Feldern ohne Einheit ist [unit] `null`.
 * Es wird nie automatisch umgerechnet.
 */
@Serializable
@SerialName("number")
data class NumberValue(val number: Double, val unit: MeasurementUnit? = null) : FieldValue

@Serializable
@SerialName("scale")
data class ScaleValue(val value: Int) : FieldValue

/**
 * @property optionIds Gewählte Optionen (bei Einfachauswahl höchstens eine).
 * @property otherText Eigener Text bei "Anders", sonst `null`.
 */
@Serializable
@SerialName("choice")
data class ChoiceValue(
    val optionIds: List<String> = emptyList(),
    val otherText: String? = null
) : FieldValue

@Serializable
enum class TriState { YES, NO, UNKNOWN }

@Serializable
@SerialName("triState")
data class TriStateValue(val state: TriState) : FieldValue

/**
 * Zeitpunkt als Millisekunden seit 1970 (UTC). Als Zahl gespeichert, damit das JSON einfach bleibt.
 */
@Serializable
@SerialName("dateTime")
data class DateTimeValue(val epochMilliseconds: Long) : FieldValue

/** Dauer in ganzen Minuten. */
@Serializable
@SerialName("duration")
data class DurationValue(val minutes: Int) : FieldValue

/** Das Ereignis wurde bewusst bestätigt. */
@Serializable
@SerialName("confirmation")
data object ConfirmedValue : FieldValue
