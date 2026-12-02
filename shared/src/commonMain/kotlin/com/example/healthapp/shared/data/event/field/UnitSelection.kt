package com.example.healthapp.shared.data.event.field

/**
 * Regionale Voreinstellungen für Einheiten. Sie bestimmen nur, welche Einheit **vorausgewählt** ist.
 * Die Nutzerin kann innerhalb der zulässigen Einheiten eines Feldes jederzeit wechseln.
 *
 * Die Zuordnung ist ein Vorschlag zur Prüfung. Ohne Regionsangabe gelten die metrischen Standardwerte.
 */
object RegionalUnitDefaults {

    // Regionen, in denen Blutzucker üblicherweise in mmol/L angegeben wird (Vorschlag).
    private val millimolGlucoseRegions = setOf("GB", "CA", "AU", "NZ", "SE", "NO", "DK", "FI", "NL")

    /**
     * @param regionCode Ländercode wie "DE" oder "US", oder `null`, wenn unbekannt.
     * @return Die voreingestellte Einheit der Gruppe, oder `null`, wenn es keine Voreinstellung gibt (Dosierung).
     */
    fun unitFor(group: UnitGroup, regionCode: String?): MeasurementUnit? {
        val isUnitedStates = regionCode == "US"
        return when (group) {
            UnitGroup.TEMPERATURE -> if (isUnitedStates) MeasurementUnit.FAHRENHEIT else MeasurementUnit.CELSIUS
            UnitGroup.BODY_WEIGHT -> if (isUnitedStates) MeasurementUnit.POUND else MeasurementUnit.KILOGRAM
            UnitGroup.LENGTH -> if (isUnitedStates) MeasurementUnit.INCH else MeasurementUnit.CENTIMETER
            UnitGroup.BLOOD_GLUCOSE ->
                if (regionCode in millimolGlucoseRegions) {
                    MeasurementUnit.MILLIMOL_PER_LITER
                } else {
                    MeasurementUnit.MILLIGRAM_PER_DECILITER
                }
            UnitGroup.VOLUME -> if (isUnitedStates) MeasurementUnit.FLUID_OUNCE else MeasurementUnit.MILLILITER
            UnitGroup.BLOOD_PRESSURE -> MeasurementUnit.MILLIMETER_MERCURY
            UnitGroup.HEART_RATE -> MeasurementUnit.BEATS_PER_MINUTE
            UnitGroup.PERCENT -> MeasurementUnit.PERCENT
            UnitGroup.FLOW_RATE -> MeasurementUnit.LITERS_PER_MINUTE
            UnitGroup.RESPIRATORY_RATE -> MeasurementUnit.BREATHS_PER_MINUTE
            UnitGroup.DOSE -> null
        }
    }
}

/**
 * Bestimmt, welche Einheit in einem Zahlenfeld zu Beginn vorausgewählt ist. Es geht nur um die Einheit,
 * der Zahlenwert beginnt immer leer.
 */
object UnitSelection {

    /**
     * Reihenfolge:
     * 1. Hat das Feld nur eine Einheit, ist es diese.
     * 2. Dosierungen haben nie eine Vorauswahl (`null`), die Nutzerin wählt jedes Mal selbst.
     * 3. Die zuletzt gewählte Einheit der Gruppe, falls das Feld sie zulässt.
     * 4. Die regionale Voreinstellung, falls das Feld sie zulässt.
     * 5. Die erste zulässige Einheit des Feldes.
     *
     * @param lastChosenInGroup Zuletzt gewählte Einheit derselben Einheitengruppe, oder `null`.
     * @return Die Vorauswahl, oder `null` für "keine Vorauswahl" (Dosierung) bzw. ein Feld ohne Einheiten.
     */
    fun initialUnit(
        field: NumberFieldDefinition,
        lastChosenInGroup: MeasurementUnit?,
        regionCode: String?
    ): MeasurementUnit? {
        val allowed = field.units.map { it.unit }
        if (allowed.isEmpty()) return null
        if (allowed.size == 1) return allowed.single()

        val group = allowed.first().group
        if (!group.remembersLastChoice) return null

        if (lastChosenInGroup != null && lastChosenInGroup in allowed) return lastChosenInGroup

        val regionalDefault = RegionalUnitDefaults.unitFor(group, regionCode)
        if (regionalDefault != null && regionalDefault in allowed) return regionalDefault

        return allowed.first()
    }
}
