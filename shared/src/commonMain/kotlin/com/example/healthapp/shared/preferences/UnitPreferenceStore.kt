package com.example.healthapp.shared.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.healthapp.shared.data.event.field.MeasurementUnit
import com.example.healthapp.shared.data.event.field.NumberFieldDefinition
import com.example.healthapp.shared.data.event.field.UnitGroup
import com.example.healthapp.shared.data.event.field.UnitSelection
import kotlinx.coroutines.flow.first

/**
 * Speichert dauerhaft, welche Einheit die Nutzerin je Einheitengruppe zuletzt bewusst gewählt hat
 * (z. B. Temperatur: °F). Das ist eine UI-Einstellung und kein Gesundheits-Event.
 *
 * Einheiten von Gruppen, die sich nichts merken ([UnitGroup.remembersLastChoice] ist `false`, das sind Dosierungen),
 * werden weder gespeichert noch geliefert.
 */
interface UnitPreferenceStore {

    /** Die zuletzt gewählte Einheit der Gruppe, oder `null`, wenn es keine gibt oder die Gruppe sich nichts merkt. */
    suspend fun getLastChosenUnit(group: UnitGroup): MeasurementUnit?

    /** Merkt sich die Einheit als zuletzt gewählte ihrer Gruppe. Bei Gruppen ohne Merken passiert nichts. */
    suspend fun setLastChosenUnit(unit: MeasurementUnit)
}

/** Umsetzung mit DataStore Preferences. Pro Einheitengruppe gibt es einen Eintrag mit der stabilen Kennung der Einheit. */
class DataStoreUnitPreferenceStore(
    private val dataStore: DataStore<Preferences>
) : UnitPreferenceStore {

    override suspend fun getLastChosenUnit(group: UnitGroup): MeasurementUnit? {
        if (!group.remembersLastChoice) return null
        val storedUnitId = dataStore.data.first()[keyFor(group)] ?: return null
        // Eine unbekannte Kennung (z. B. aus einer späteren App-Version) wird wie "nichts gemerkt" behandelt
        return MeasurementUnit.entries.firstOrNull { stableId(it) == storedUnitId && it.group == group }
    }

    override suspend fun setLastChosenUnit(unit: MeasurementUnit) {
        if (!unit.group.remembersLastChoice) return
        dataStore.edit { preferences -> preferences[keyFor(unit.group)] = stableId(unit) }
    }

    private fun keyFor(group: UnitGroup) =
        stringPreferencesKey("last_unit_" + stableId(group))

    // Die stabile Kennung steht als @SerialName an jedem Eintrag und ist dieselbe wie im JSON der Felder.
    // Hier wird sie aus der Beschreibung des Serializers gelesen, damit es keine zweite Liste gibt.
    private fun stableId(unit: MeasurementUnit): String =
        MeasurementUnit.serializer().descriptor.getElementName(unit.ordinal)

    private fun stableId(group: UnitGroup): String =
        UnitGroup.serializer().descriptor.getElementName(group.ordinal)
}

/**
 * Bestimmt die vorausgewählte Einheit eines Zahlenfeldes: zuletzt gewählte Einheit, sonst Geräteregion,
 * sonst Standard des Feldes (siehe [UnitSelection.initialUnit]). Der Zahlenwert bleibt immer leer.
 *
 * @param regionCode Liefert die Geräteregion, normalerweise [deviceRegionCode].
 */
class InitialUnitResolver(
    private val store: UnitPreferenceStore,
    private val regionCode: () -> String? = ::deviceRegionCode
) {

    suspend fun resolve(field: NumberFieldDefinition): MeasurementUnit? {
        val group = field.units.firstOrNull()?.unit?.group
        val lastChosen = group?.let { store.getLastChosenUnit(it) }
        return UnitSelection.initialUnit(field, lastChosen, regionCode())
    }
}
