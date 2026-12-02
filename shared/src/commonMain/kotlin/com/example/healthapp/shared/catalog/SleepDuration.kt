package com.example.healthapp.shared.catalog

import com.example.healthapp.shared.data.event.field.DateTimeValue
import com.example.healthapp.shared.data.event.field.DurationValue
import com.example.healthapp.shared.data.event.field.FieldValue

/**
 * Berechnet die geschätzte Schlafdauer aus den Werten eines Schlaf-Events:
 * Gesamtzeit von Schlafbeginn bis Aufwachen, abzüglich der angegebenen Wachphasen.
 */
object SleepDuration {

    /**
     * @return Geschätzte Schlafdauer in Minuten, oder `null`, wenn Schlafbeginn oder Aufwachzeit fehlen
     *   oder das Ergebnis nicht sinnvoll ist (Aufwachen vor dem Einschlafen, Wachphasen länger als die Gesamtzeit).
     */
    fun estimateMinutes(values: Map<String, FieldValue>): Long? {
        val bedtime = values[SleepAndMoodTemplates.SLEEP_BEDTIME_ID] as? DateTimeValue ?: return null
        val wakeTime = values[SleepAndMoodTemplates.SLEEP_WAKE_TIME_ID] as? DateTimeValue ?: return null
        val awakeMinutes = (values[SleepAndMoodTemplates.SLEEP_AWAKE_MINUTES_ID] as? DurationValue)?.minutes ?: 0

        val totalMinutes = (wakeTime.epochMilliseconds - bedtime.epochMilliseconds) / 60_000
        val sleepMinutes = totalMinutes - awakeMinutes
        return if (totalMinutes > 0 && sleepMinutes >= 0) sleepMinutes else null
    }
}
