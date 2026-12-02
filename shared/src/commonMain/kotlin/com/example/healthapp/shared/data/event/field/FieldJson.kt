package com.example.healthapp.shared.data.event.field

import kotlinx.serialization.json.Json

/**
 * Wandelt Felddefinitionen und Werte zwischen Kotlin-Objekten und JSON-Text um.
 * Die Datenbank speichert nur den Text (`fieldsJson`, `valuesJson`), die Umwandlung geschieht hier.
 *
 * Der Typ steht im JSON unter dem Schlüssel `kind`, z. B. `{"kind":"scale","id":"intensity",...}`.
 * Unbekannte Schlüssel oder Typen führen zu einem Fehler. So fällt ein Format, das nicht mehr
 * zum Code passt, sofort auf und wird nicht stillschweigend falsch gelesen.
 */
object FieldJson {

    private val json = Json {
        classDiscriminator = "kind"
    }

    fun encodeFields(fields: List<FieldDefinition>): String = json.encodeToString(fields)

    fun decodeFields(text: String): List<FieldDefinition> = json.decodeFromString(text)

    fun encodeValues(values: Map<String, FieldValue>): String = json.encodeToString(values)

    fun decodeValues(text: String): Map<String, FieldValue> = json.decodeFromString(text)
}
