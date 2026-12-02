package com.example.healthapp.shared.preferences

import java.util.Locale

/**
 * Android: Land des eingestellten Gerätegebietsschemas (z. B. "Deutsch (Deutschland)" ergibt "DE").
 * Hinweis: Die offizielle Dokumentation bestätigt nicht ausdrücklich, dass dies auf jedem Gerät der in den
 * Systemeinstellungen gewählten Region entspricht. Ist das Land leer, gilt "unbekannt".
 */
actual fun deviceRegionCode(): String? =
    Locale.getDefault().country.uppercase().ifBlank { null }
