package com.example.healthapp.shared.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.FileStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesFileSerializer

/** Android: Die Datei der UI-Einstellungen liegt im privaten Dateiordner der App. */
fun createAndroidUiPreferencesDataStore(context: Context): DataStore<Preferences> =
    createUiPreferencesDataStore(
        FileStorage(
            serializer = PreferencesFileSerializer,
            produceFile = { context.filesDir.resolve(UI_PREFERENCES_FILE_NAME) }
        )
    )
