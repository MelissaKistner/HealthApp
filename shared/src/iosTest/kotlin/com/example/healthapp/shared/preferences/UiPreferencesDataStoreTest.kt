package com.example.healthapp.shared.preferences

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Probe-Tests für DataStore Preferences auf dem iOS-Simulator: Schreiben, Lesen und Überleben eines "Neustarts"
 * (neue DataStore-Instanz auf derselben Datei). Der Schlüssel entspricht dem späteren Einsatz (Einheit je Gruppe).
 */
@OptIn(ExperimentalUuidApi::class)
class UiPreferencesDataStoreTest {

    private val temperatureKey = stringPreferencesKey("unit_temperature")

    private fun newTestPath() = (NSTemporaryDirectory() + "/ui_prefs_${Uuid.random()}.preferences_pb").toPath()

    private fun newScope() = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Test 1: Ohne gespeicherte Einstellung gibt es keinen Wert (nichts ist vorausgewählt, bis die Nutzerin wählt)
    @Test
    fun emptyStore_hasNoValue() = runBlocking {
        val path = newTestPath()
        val scope = newScope()
        val store = createIosUiPreferencesDataStore(producePath = { path }, scope = scope)

        assertNull(store.data.first()[temperatureKey])

        scope.cancel()
        FileSystem.SYSTEM.delete(path)
    }

    // Test 2: Die gespeicherte Einstellung bleibt nach einem "Neustart" erhalten
    @Test
    fun savedPreference_survivesNewDataStoreInstance() = runBlocking {
        val path = newTestPath()

        val firstScope = newScope()
        val first = createIosUiPreferencesDataStore(producePath = { path }, scope = firstScope)
        first.edit { it[temperatureKey] = "fahrenheit" }
        firstScope.cancel()

        val secondScope = newScope()
        val second = createIosUiPreferencesDataStore(producePath = { path }, scope = secondScope)
        assertEquals("fahrenheit", second.data.first()[temperatureKey])

        secondScope.cancel()
        FileSystem.SYSTEM.delete(path)
    }

    // Test 3: Eine neue Wahl überschreibt die alte
    @Test
    fun newChoice_overwritesOldOne() = runBlocking {
        val path = newTestPath()
        val scope = newScope()
        val store = createIosUiPreferencesDataStore(producePath = { path }, scope = scope)

        store.edit { it[temperatureKey] = "fahrenheit" }
        store.edit { it[temperatureKey] = "celsius" }

        assertEquals("celsius", store.data.first()[temperatureKey])

        scope.cancel()
        FileSystem.SYSTEM.delete(path)
    }
}
