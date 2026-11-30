package com.example.healthapp.shared.data.event

/**
 * System-IDs: Keinesfalls ändern, bestehende Datenbankeinträge greifen auf diese IDs zu
 * bei weiteren System-EventDefinitionen,
 * hier aufsteigend weitere IDs vergeben
 * Garantiert, dass keine UUIDs doppelt vergeben werden
 */
object SystemEventDefinitionIds {
    const val FREE_TEXT = "00000000-0000-0000-0000-000000000101"
}
