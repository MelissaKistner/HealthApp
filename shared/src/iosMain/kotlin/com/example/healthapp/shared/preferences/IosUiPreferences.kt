package com.example.healthapp.shared.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

/** iOS: Die Datei der UI-Einstellungen liegt im Dokumentenordner der App. */
@OptIn(ExperimentalForeignApi::class)
fun createIosUiPreferencesDataStore(): DataStore<Preferences> =
    createIosUiPreferencesDataStore(producePath = {
        val documentDirectory = NSFileManager.defaultManager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = false,
            error = null
        )
        (requireNotNull(documentDirectory).path + "/$UI_PREFERENCES_FILE_NAME").toPath()
    })

/** Wie oben, aber mit frei wählbarem Pfad und Scope. Gedacht für Tests, die in einem temporären Ordner arbeiten. */
fun createIosUiPreferencesDataStore(
    producePath: () -> Path,
    scope: CoroutineScope? = null
): DataStore<Preferences> =
    createUiPreferencesDataStore(
        storage = OkioStorage(
            fileSystem = FileSystem.SYSTEM,
            serializer = PreferencesSerializer,
            producePath = producePath
        ),
        scope = scope
    )
