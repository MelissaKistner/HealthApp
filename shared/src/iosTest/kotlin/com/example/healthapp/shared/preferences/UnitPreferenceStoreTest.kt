package com.example.healthapp.shared.preferences

import com.example.healthapp.shared.data.event.field.MeasurementUnit
import com.example.healthapp.shared.data.event.field.UnitGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Der Speicher für die zuletzt gewählte Einheit mit echtem DataStore auf dem iOS-Simulator, und die Geräteregion. */
@OptIn(ExperimentalUuidApi::class)
class UnitPreferenceStoreTest {

    private fun newTestPath(): Path = (NSTemporaryDirectory() + "/unit_prefs_${Uuid.random()}.preferences_pb").toPath()

    private fun newScope() = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Test 1: Ohne gespeicherte Wahl liefert der Speicher nichts
    @Test
    fun emptyStore_returnsNull() = runBlocking {
        val path = newTestPath()
        val scope = newScope()
        val store = DataStoreUnitPreferenceStore(createIosUiPreferencesDataStore({ path }, scope))

        assertNull(store.getLastChosenUnit(UnitGroup.TEMPERATURE))

        scope.cancel()
        FileSystem.SYSTEM.delete(path)
    }

    // Test 2: Die Wahl bleibt nach einem "Neustart" erhalten, je Gruppe getrennt
    @Test
    fun chosenUnits_surviveRestart_perGroup() = runBlocking {
        val path = newTestPath()
        val firstScope = newScope()
        val first = DataStoreUnitPreferenceStore(createIosUiPreferencesDataStore({ path }, firstScope))
        first.setLastChosenUnit(MeasurementUnit.FAHRENHEIT)
        first.setLastChosenUnit(MeasurementUnit.KILOGRAM)
        firstScope.cancel()

        val secondScope = newScope()
        val second = DataStoreUnitPreferenceStore(createIosUiPreferencesDataStore({ path }, secondScope))
        assertEquals(MeasurementUnit.FAHRENHEIT, second.getLastChosenUnit(UnitGroup.TEMPERATURE))
        assertEquals(MeasurementUnit.KILOGRAM, second.getLastChosenUnit(UnitGroup.BODY_WEIGHT))
        assertNull(second.getLastChosenUnit(UnitGroup.LENGTH))

        secondScope.cancel()
        FileSystem.SYSTEM.delete(path)
    }

    // Test 3: Eine neue Wahl in derselben Gruppe überschreibt die alte
    @Test
    fun newChoice_overwritesOldOneInGroup() = runBlocking {
        val path = newTestPath()
        val scope = newScope()
        val store = DataStoreUnitPreferenceStore(createIosUiPreferencesDataStore({ path }, scope))

        store.setLastChosenUnit(MeasurementUnit.FAHRENHEIT)
        store.setLastChosenUnit(MeasurementUnit.CELSIUS)

        assertEquals(MeasurementUnit.CELSIUS, store.getLastChosenUnit(UnitGroup.TEMPERATURE))

        scope.cancel()
        FileSystem.SYSTEM.delete(path)
    }

    // Test 4: Dosierungseinheiten werden nie gemerkt
    @Test
    fun doseUnits_areNeverStored() = runBlocking {
        val path = newTestPath()
        val scope = newScope()
        val store = DataStoreUnitPreferenceStore(createIosUiPreferencesDataStore({ path }, scope))

        store.setLastChosenUnit(MeasurementUnit.DOSE_TABLETS)

        assertNull(store.getLastChosenUnit(UnitGroup.DOSE))

        scope.cancel()
        FileSystem.SYSTEM.delete(path)
    }

    // Test 5: Alle merkbaren Einheiten lassen sich speichern und wieder lesen (Kennungen sind eindeutig und vollständig)
    @Test
    fun everyRememberedUnit_roundtrips() = runBlocking {
        val path = newTestPath()
        val scope = newScope()
        val store = DataStoreUnitPreferenceStore(createIosUiPreferencesDataStore({ path }, scope))

        for (unit in MeasurementUnit.entries.filter { it.group.remembersLastChoice }) {
            store.setLastChosenUnit(unit)
            assertEquals(unit, store.getLastChosenUnit(unit.group), "Einheit $unit")
        }

        scope.cancel()
        FileSystem.SYSTEM.delete(path)
    }

    // Test 6: Die Geräteregion ist auf dem iOS-Simulator ein zweistelliger Ländercode in Großbuchstaben.
    // Das belegt, dass die iOS-Funktion tatsächlich einen Wert liefert (nicht nur dass sie kompiliert).
    @Test
    fun deviceRegion_isTwoLetterUppercaseCode() {
        val region = deviceRegionCode()

        assertNotNull(region, "Auf dem Simulator wird eine Region erwartet")
        println("Geräteregion im iOS-Simulator: $region")
        assertEquals(2, region.length)
        assertTrue(region.all { it in 'A'..'Z' }, "Erwartet Großbuchstaben, war: $region")
    }
}
