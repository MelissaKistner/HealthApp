package com.example.healthapp.shared.preferences

/**
 * Die Region des Geräts als zweistelliger Ländercode in Großbuchstaben (z. B. "DE", "US"), oder `null`, wenn
 * sie nicht bekannt ist. Sie dient nur als anfängliche Voreinstellung für Einheiten, nicht allein die Gerätesprache.
 *
 * Auf jeder Plattform liefert eine andere Systemfunktion den Wert, deshalb `expect`/`actual`.
 */
expect fun deviceRegionCode(): String?
