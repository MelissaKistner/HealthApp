package com.example.healthapp.shared.data.event.field

/**
 * Wird geworfen, wenn die Werte eines Events nicht zur Definition passen. Die [problems] nennen, welches Feld
 * aus welchem Grund abgelehnt wurde, sodass die Oberfläche sie dem Feld zuordnen kann.
 *
 * Eine `IllegalArgumentException`, wie die übrigen Prüfungen im Repository: Der Aufruf ist fehlerhaft, nicht das System.
 */
class InvalidEventValuesException(val problems: List<ValidationProblem>) : IllegalArgumentException(
    "Die Werte passen nicht zur Eventdefinition: " +
        problems.joinToString { "${it.fieldId} (${it.type})" }
)

/**
 * Prüft die gespeicherte Form (JSON-Text) eines Events gegen die gespeicherte Form seiner Definition.
 *
 * Das Repository nutzt es vor dem Speichern, und es ist genauso für das spätere Bearbeiten eines vorhandenen
 * Events gedacht: Die Regeln stehen in [FieldValueValidator], hier kommt nur das Lesen des JSON dazu.
 *
 * Ein Event ohne beantwortete Felder (`{}`) ist immer gültig. Pflichtfelder gelten erst, sobald der Baustein
 * benutzt wird (siehe [FieldValueValidator]).
 */
object EventValuesValidator {

    /**
     * @param fieldsJson Felder der Definition (`EventDefinition.fieldsJson`).
     * @param valuesJson Werte des Events (`Event.valuesJson`).
     * @return Alle Probleme, eine leere Liste heißt: speicherbar.
     * @throws kotlinx.serialization.SerializationException wenn eines der beiden JSON-Texte nicht lesbar ist.
     */
    fun validate(fieldsJson: String, valuesJson: String): List<ValidationProblem> {
        val fields = FieldJson.decodeFields(fieldsJson)
        val values = FieldJson.decodeValues(valuesJson)
        return FieldValueValidator.validate(fields, values)
    }

    /** Wie [validate], wirft aber [InvalidEventValuesException], wenn es Probleme gibt. */
    fun requireValid(fieldsJson: String, valuesJson: String) {
        val problems = validate(fieldsJson, valuesJson)
        if (problems.isNotEmpty()) throw InvalidEventValuesException(problems)
    }
}
