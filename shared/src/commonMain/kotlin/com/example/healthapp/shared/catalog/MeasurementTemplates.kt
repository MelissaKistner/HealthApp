package com.example.healthapp.shared.catalog

import com.example.healthapp.shared.data.event.EventType.MEASUREMENT
import com.example.healthapp.shared.data.event.field.MeasurementUnit
import com.example.healthapp.shared.data.event.field.NumberUnit

/**
 * Gruppe C: Körperliche Messwerte.
 *
 * Jeder Messwert hat die zulässigen Einheiten seiner Einheitengruppe. Gespeichert wird der Zahlenwert
 * zusammen mit der gewählten Einheit. Vorausgewählt wird nur die Einheit (zuletzt gewählt, sonst regional),
 * nie ein Zahlenwert. Die Grenzen sind weite technische Eingabegrenzen gegen Tippfehler, keine medizinische
 * Bewertung, und sie sind je Einheit angegeben.
 */
internal object MeasurementTemplates {

    private val group = BlockGroup.MEASUREMENTS

    private val temperatureUnits = listOf(
        unit(MeasurementUnit.CELSIUS, 30.0, 45.0, decimals = 1),
        unit(MeasurementUnit.FAHRENHEIT, 86.0, 113.0, decimals = 1)
    )

    private val volumeUnitsUpTo10Liters = listOf(
        unit(MeasurementUnit.MILLILITER, 0.0, 10000.0),
        unit(MeasurementUnit.LITER, 0.0, 10.0, decimals = 2),
        unit(MeasurementUnit.FLUID_OUNCE, 0.0, 340.0, decimals = 1)
    )

    private val volumeUnitsUpTo5Liters = listOf(
        unit(MeasurementUnit.MILLILITER, 0.0, 5000.0),
        unit(MeasurementUnit.LITER, 0.0, 5.0, decimals = 2),
        unit(MeasurementUnit.FLUID_OUNCE, 0.0, 170.0, decimals = 1)
    )

    private val lengthUnitsForCircumference = listOf(
        unit(MeasurementUnit.CENTIMETER, 0.0, 300.0, decimals = 1),
        unit(MeasurementUnit.INCH, 0.0, 120.0, decimals = 1)
    )

    /** Vorlage mit genau einem Pflicht-Messwert. */
    private fun singleValue(
        id: String,
        name: String,
        label: String,
        units: List<NumberUnit>,
        repeatable: Boolean = false
    ) = template(
        id = id, name = name, eventType = MEASUREMENT, group = group,
        fields = listOf(measurementField("value", label, units, required = true)),
        repeatable = repeatable
    )

    val all = listOf(
        // Zusammengesetzt: Beide Werte gehören in ein Event, Puls ist optional.
        template(
            id = "blood_pressure", name = "Blutdruck", eventType = MEASUREMENT, group = group,
            fields = listOf(
                measurementField(
                    "systolic", "Systolisch",
                    listOf(unit(MeasurementUnit.MILLIMETER_MERCURY, 30.0, 300.0)), required = true
                ),
                measurementField(
                    "diastolic", "Diastolisch",
                    listOf(unit(MeasurementUnit.MILLIMETER_MERCURY, 20.0, 200.0)), required = true
                ),
                measurementField(
                    "pulse", "Puls",
                    listOf(unit(MeasurementUnit.BEATS_PER_MINUTE, 20.0, 300.0))
                )
            ),
            needsReview = false
        ),
        singleValue(
            "heart_rate", "Herzfrequenz", "Herzfrequenz",
            listOf(unit(MeasurementUnit.BEATS_PER_MINUTE, 20.0, 300.0))
        ),
        singleValue(
            "oxygen_saturation", "Sauerstoffsättigung", "SpO₂",
            listOf(unit(MeasurementUnit.PERCENT, 0.0, 100.0))
        ),
        singleValue("body_temperature", "Körpertemperatur", "Temperatur", temperatureUnits),
        singleValue(
            "blood_glucose", "Blutzucker", "Blutzucker",
            listOf(
                unit(MeasurementUnit.MILLIGRAM_PER_DECILITER, 0.0, 1000.0),
                unit(MeasurementUnit.MILLIMOL_PER_LITER, 0.0, 55.0, decimals = 1)
            )
        ),
        singleValue(
            "body_weight", "Körpergewicht", "Gewicht",
            listOf(
                unit(MeasurementUnit.KILOGRAM, 0.0, 500.0, decimals = 1),
                unit(MeasurementUnit.POUND, 0.0, 1100.0, decimals = 1)
            )
        ),
        // Körpergröße in ft und in sind getrennte Einheiten. Eine Angabe wie "5 ft 10 in" in einem Wert gibt es nicht.
        singleValue(
            "body_height", "Körpergröße", "Größe",
            listOf(
                unit(MeasurementUnit.CENTIMETER, 30.0, 260.0, decimals = 1),
                unit(MeasurementUnit.FOOT, 1.0, 8.5, decimals = 2),
                unit(MeasurementUnit.INCH, 12.0, 102.0, decimals = 1)
            )
        ),
        singleValue(
            "peak_flow", "Peak-Flow", "Peak-Flow",
            listOf(unit(MeasurementUnit.LITERS_PER_MINUTE, 0.0, 900.0))
        ),
        singleValue(
            "respiratory_rate", "Atemfrequenz", "Atemfrequenz",
            listOf(unit(MeasurementUnit.BREATHS_PER_MINUTE, 0.0, 100.0))
        ),
        singleValue("fluid_intake", "Flüssigkeitsmenge", "Menge", volumeUnitsUpTo10Liters, repeatable = true),
        singleValue("urine_amount", "Urinmenge", "Menge", volumeUnitsUpTo5Liters, repeatable = true),
        template(
            id = "body_circumference", name = "Körperumfang", eventType = MEASUREMENT, group = group,
            fields = listOf(
                choiceField(
                    "region", "Körperregion",
                    listOf(
                        "neck" to "Hals", "chest" to "Brust", "waist" to "Taille", "hip" to "Hüfte",
                        "upper_arm" to "Oberarm", "thigh" to "Oberschenkel", "calf" to "Wade"
                    ),
                    allowOther = true
                ),
                measurementField("value", "Umfang", lengthUnitsForCircumference, required = true)
            )
        ),
        // Der Einzige mit freier Einheit: Name und Einheit sind Text, weil sie nicht im Katalog stehen können.
        template(
            id = "custom_measurement", name = "Individueller Messwert", eventType = MEASUREMENT, group = group,
            fields = listOf(
                textField("measurement_name", "Name", required = true),
                numberField("value", "Wert", decimals = 4, required = true),
                textField("measurement_unit", "Einheit")
            )
        )
    )
}
