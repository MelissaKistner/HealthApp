package com.example.healthapp.shared.preferences

import platform.Foundation.NSLocale
import platform.Foundation.countryCode
import platform.Foundation.currentLocale

/** iOS: Ländercode des aktuellen Gebietsschemas (die Region in den Einstellungen, nicht nur die Sprache). */
actual fun deviceRegionCode(): String? =
    NSLocale.currentLocale.countryCode?.uppercase()?.ifBlank { null }
