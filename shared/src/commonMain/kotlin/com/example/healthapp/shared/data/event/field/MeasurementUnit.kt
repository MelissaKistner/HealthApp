package com.example.healthapp.shared.data.event.field

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Eine Einheitengruppe fasst Einheiten zusammen, zwischen denen die Nutzerin wählen kann
 * (z. B. °C und °F). Die Gruppe bestimmt auch, was sich die App merkt: Die zuletzt gewählte Einheit
 * gilt für die ganze Gruppe, nicht für einzelne Felder.
 *
 * Die [id] ist stabil und steht im JSON. Sie darf nie geändert werden.
 *
 * @property remembersLastChoice `false` heißt: Die App merkt sich die Einheit nicht und wählt sie auch
 *   nicht vor. Das gilt für Dosierungen.
 */
@Serializable
enum class UnitGroup(val remembersLastChoice: Boolean = true) {
    @SerialName("temperature") TEMPERATURE,
    @SerialName("body_weight") BODY_WEIGHT,
    @SerialName("length") LENGTH,
    @SerialName("blood_glucose") BLOOD_GLUCOSE,
    @SerialName("volume") VOLUME,
    @SerialName("blood_pressure") BLOOD_PRESSURE,
    @SerialName("heart_rate") HEART_RATE,
    @SerialName("percent") PERCENT,
    @SerialName("flow_rate") FLOW_RATE,
    @SerialName("respiratory_rate") RESPIRATORY_RATE,
    @SerialName("dose") DOSE(remembersLastChoice = false)
}

/**
 * Eine Maßeinheit mit stabiler Kennung. Gespeichert wird immer die **tatsächlich gewählte** Einheit
 * zusammen mit dem Zahlenwert ([NumberValue]). Die App rechnet nie stillschweigend um.
 *
 * Die `@SerialName`-Kennung steht im JSON und bleibt auch dann gleich, wenn der Kotlin-Name sich ändert.
 *
 * Dosierungseinheiten (Gruppe [UnitGroup.DOSE]) sind eigene Einträge, auch wenn es dieselbe Einheit
 * als Messgröße gibt (z. B. `dose_milliliter` und `milliliter`). Zwischen Wirkstoffmenge (mg) und
 * Darreichungsmenge (Tabletten) wird nie umgerechnet.
 *
 * @property fallbackLabel Deutsche Kurzbezeichnung, bis es String-Ressourcen gibt.
 */
@Serializable
enum class MeasurementUnit(val fallbackLabel: String, val group: UnitGroup) {
    // Temperatur
    @SerialName("celsius") CELSIUS("°C", UnitGroup.TEMPERATURE),
    @SerialName("fahrenheit") FAHRENHEIT("°F", UnitGroup.TEMPERATURE),

    // Körpergewicht
    @SerialName("kilogram") KILOGRAM("kg", UnitGroup.BODY_WEIGHT),
    @SerialName("pound") POUND("lb", UnitGroup.BODY_WEIGHT),

    // Länge
    @SerialName("centimeter") CENTIMETER("cm", UnitGroup.LENGTH),
    @SerialName("foot") FOOT("ft", UnitGroup.LENGTH),
    @SerialName("inch") INCH("in", UnitGroup.LENGTH),

    // Blutzucker
    @SerialName("mg_per_dl") MILLIGRAM_PER_DECILITER("mg/dL", UnitGroup.BLOOD_GLUCOSE),
    @SerialName("mmol_per_l") MILLIMOL_PER_LITER("mmol/L", UnitGroup.BLOOD_GLUCOSE),

    // Volumen (Flüssigkeit, Urin)
    @SerialName("milliliter") MILLILITER("ml", UnitGroup.VOLUME),
    @SerialName("liter") LITER("L", UnitGroup.VOLUME),
    @SerialName("fluid_ounce") FLUID_OUNCE("fl oz", UnitGroup.VOLUME),

    // Einheiten mit nur einer Möglichkeit
    @SerialName("mmhg") MILLIMETER_MERCURY("mmHg", UnitGroup.BLOOD_PRESSURE),
    @SerialName("beats_per_minute") BEATS_PER_MINUTE("Schläge/min", UnitGroup.HEART_RATE),
    @SerialName("percent") PERCENT("%", UnitGroup.PERCENT),
    @SerialName("liters_per_minute") LITERS_PER_MINUTE("L/min", UnitGroup.FLOW_RATE),
    @SerialName("breaths_per_minute") BREATHS_PER_MINUTE("Atemzüge/min", UnitGroup.RESPIRATORY_RATE),

    // Dosierung
    @SerialName("dose_milligram") DOSE_MILLIGRAM("mg", UnitGroup.DOSE),
    @SerialName("dose_microgram") DOSE_MICROGRAM("µg", UnitGroup.DOSE),
    @SerialName("dose_gram") DOSE_GRAM("g", UnitGroup.DOSE),
    @SerialName("dose_milliliter") DOSE_MILLILITER("ml", UnitGroup.DOSE),
    @SerialName("dose_drops") DOSE_DROPS("Tropfen", UnitGroup.DOSE),
    @SerialName("dose_puffs") DOSE_PUFFS("Hübe", UnitGroup.DOSE),
    @SerialName("dose_tablets") DOSE_TABLETS("Tabletten", UnitGroup.DOSE),
    @SerialName("dose_capsules") DOSE_CAPSULES("Kapseln", UnitGroup.DOSE),
    @SerialName("dose_patches") DOSE_PATCHES("Pflaster", UnitGroup.DOSE),
    @SerialName("dose_suppositories") DOSE_SUPPOSITORIES("Zäpfchen", UnitGroup.DOSE),
    @SerialName("dose_sachets") DOSE_SACHETS("Beutel", UnitGroup.DOSE),
    @SerialName("dose_units") DOSE_UNITS("Einheiten", UnitGroup.DOSE)
}

/**
 * Eine zulässige Einheit eines Zahlenfeldes mit den zu dieser Einheit passenden Grenzen.
 * Die Grenzen gehören zur Einheit, weil 98,6 °F und 37 °C dieselbe Temperatur sind, aber verschiedene Zahlen.
 * Sie sind technische Eingabegrenzen gegen Tippfehler, keine medizinische Bewertung.
 */
@Serializable
data class NumberUnit(
    val unit: MeasurementUnit,
    val decimals: Int = 0,
    val min: Double? = null,
    val max: Double? = null
)
