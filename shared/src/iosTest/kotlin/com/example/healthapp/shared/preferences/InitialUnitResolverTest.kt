package com.example.healthapp.shared.preferences

import com.example.healthapp.shared.catalog.EventBlockCatalog
import com.example.healthapp.shared.data.event.field.MeasurementUnit
import com.example.healthapp.shared.data.event.field.NumberFieldDefinition
import com.example.healthapp.shared.data.event.field.UnitGroup
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Die Vorauswahl der Einheit: zuletzt gewählt, dann Geräteregion, dann Standard des Feldes. */
class InitialUnitResolverTest {

    /** Merkt sich nur im Speicher und verhält sich wie der echte Speicher bei Gruppen ohne Merken. */
    private class InMemoryUnitPreferenceStore : UnitPreferenceStore {
        private val lastChosen = mutableMapOf<UnitGroup, MeasurementUnit>()

        override suspend fun getLastChosenUnit(group: UnitGroup): MeasurementUnit? =
            if (group.remembersLastChoice) lastChosen[group] else null

        override suspend fun setLastChosenUnit(unit: MeasurementUnit) {
            if (unit.group.remembersLastChoice) lastChosen[unit.group] = unit
        }
    }

    private fun field(templateId: String, fieldId: String = "value") =
        checkNotNull(EventBlockCatalog.findById(templateId)).fields
            .first { it.id == fieldId } as NumberFieldDefinition

    // Test 1: Ohne gemerkte Einheit und ohne Region gilt der Standard des Feldes (die erste Einheit)
    @Test
    fun noPreferenceNoRegion_usesFieldDefault() = runBlocking<Unit> {
        val resolver = InitialUnitResolver(InMemoryUnitPreferenceStore()) { null }

        assertEquals(MeasurementUnit.CELSIUS, resolver.resolve(field("body_temperature")))
    }

    // Test 2: Ohne gemerkte Einheit entscheidet die Geräteregion
    @Test
    fun noPreference_usesDeviceRegion() = runBlocking<Unit> {
        val resolverUs = InitialUnitResolver(InMemoryUnitPreferenceStore()) { "US" }
        val resolverDe = InitialUnitResolver(InMemoryUnitPreferenceStore()) { "DE" }

        assertEquals(MeasurementUnit.FAHRENHEIT, resolverUs.resolve(field("body_temperature")))
        assertEquals(MeasurementUnit.CELSIUS, resolverDe.resolve(field("body_temperature")))
    }

    // Test 3: Die zuletzt gewählte Einheit schlägt die Region
    @Test
    fun lastChosenUnit_beatsRegion() = runBlocking<Unit> {
        val store = InMemoryUnitPreferenceStore()
        store.setLastChosenUnit(MeasurementUnit.CELSIUS)
        val resolver = InitialUnitResolver(store) { "US" }

        assertEquals(MeasurementUnit.CELSIUS, resolver.resolve(field("body_temperature")))
    }

    // Test 4: Die Wahl gilt für die ganze Einheitengruppe: Basaltemperatur übernimmt die Wahl der Körpertemperatur
    @Test
    fun lastChosenUnit_appliesToWholeGroup() = runBlocking<Unit> {
        val store = InMemoryUnitPreferenceStore()
        store.setLastChosenUnit(MeasurementUnit.FAHRENHEIT)
        val resolver = InitialUnitResolver(store) { "DE" }

        assertEquals(MeasurementUnit.FAHRENHEIT, resolver.resolve(field("basal_temperature")))
    }

    // Test 5: Eine Wahl in einer Gruppe beeinflusst andere Gruppen nicht
    @Test
    fun groupsAreIndependent() = runBlocking<Unit> {
        val store = InMemoryUnitPreferenceStore()
        store.setLastChosenUnit(MeasurementUnit.POUND)
        val resolver = InitialUnitResolver(store) { "DE" }

        assertEquals(MeasurementUnit.CELSIUS, resolver.resolve(field("body_temperature")))
        assertEquals(MeasurementUnit.POUND, resolver.resolve(field("body_weight")))
    }

    // Test 6: Bei Dosierungen gibt es nie eine Vorauswahl, auch wenn eine Dosierungseinheit "gewählt" wurde
    @Test
    fun dose_isNeverPreselected() = runBlocking<Unit> {
        val store = InMemoryUnitPreferenceStore()
        store.setLastChosenUnit(MeasurementUnit.DOSE_TABLETS)
        val resolver = InitialUnitResolver(store) { "US" }

        assertNull(resolver.resolve(field("medication_intake", "dose")))
    }

    // Test 7: Der Messwert bleibt unbeantwortet: Die Vorauswahl liefert nur eine Einheit, nie eine Zahl
    @Test
    fun resolver_returnsOnlyUnit() = runBlocking<Unit> {
        val resolver = InitialUnitResolver(InMemoryUnitPreferenceStore()) { "DE" }

        val result: MeasurementUnit? = resolver.resolve(field("blood_pressure", "systolic"))

        assertEquals(MeasurementUnit.MILLIMETER_MERCURY, result)
    }
}
