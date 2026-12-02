package com.example.healthapp.shared.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Storage
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope

/** Dateiname der UI-Einstellungen. Die Datei liegt je Plattform in einem eigenen Ordner, siehe `androidMain` und `iosMain`. */
internal const val UI_PREFERENCES_FILE_NAME = "ui_preferences.preferences_pb"

/**
 * Erzeugt den DataStore für UI-Einstellungen (z. B. die zuletzt gewählte Einheit je Einheitengruppe).
 * Nur der [storage] (wo liegt die Datei?) unterscheidet sich je Plattform, wie beim Datenbank-Builder.
 *
 * Wichtig: Es darf pro Datei nur **eine** DataStore-Instanz geben. Die App muss sie einmal erzeugen und weitergeben.
 */
fun createUiPreferencesDataStore(
    storage: Storage<Preferences>,
    scope: CoroutineScope? = null
): DataStore<Preferences> {
    // Ohne eigenen Scope nimmt DataStore seinen Standard (Hintergrund-Dispatcher). Ein eigener Scope ist für Tests gedacht.
    return if (scope == null) {
        DataStoreFactory.create(storage = storage)
    } else {
        DataStoreFactory.create(storage = storage, scope = scope)
    }
}
