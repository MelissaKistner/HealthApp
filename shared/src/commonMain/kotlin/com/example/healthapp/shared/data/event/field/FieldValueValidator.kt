package com.example.healthapp.shared.data.event.field

/** Warum ein Wert nicht zur Felddefinition passt. */
enum class ValidationProblemType {
    /** Der Baustein wird benutzt, aber ein Pflichtfeld ist nicht beantwortet. */
    REQUIRED_MISSING,

    /** Für diese Feld-ID gibt es kein Feld in der Definition. */
    UNKNOWN_FIELD,

    /** Die Art des Wertes passt nicht zur Feldart (z. B. Text bei einer Skala). */
    WRONG_VALUE_TYPE,

    /** Zahl oder Skalenwert außerhalb des erlaubten Bereichs, oder nicht auf einem Skalenschritt. */
    OUT_OF_RANGE,

    /** Mehr Nachkommastellen als das Feld (bzw. die gewählte Einheit) erlaubt. */
    TOO_MANY_DECIMALS,

    /** Das Feld verlangt eine Einheit, der Wert hat aber keine (z. B. Dosis "2" ohne "Tabletten"). */
    UNIT_MISSING,

    /** Die gewählte Einheit ist in diesem Feld nicht zulässig, oder das Feld hat gar keine Einheiten. */
    UNIT_NOT_ALLOWED,

    /** Eine gewählte Option gibt es im Feld nicht. */
    UNKNOWN_OPTION,

    /** Mehrere Optionen bei einer Einfachauswahl. */
    MULTIPLE_NOT_ALLOWED,

    /** Eigener Text bei "Anders", obwohl das Feld das nicht erlaubt. */
    OTHER_NOT_ALLOWED,

    /** Mehr Begriffe als das Feld erlaubt. */
    TOO_MANY_TERMS
}

data class ValidationProblem(val fieldId: String, val type: ValidationProblemType)

/**
 * Prüft erfasste Werte gegen die Felddefinitionen eines Bausteins.
 *
 * Regeln:
 * - Ein fehlender oder leerer Wert ist "nicht beantwortet", nie ein Fehler und nie eine 0 oder ein Nein.
 * - Ein Baustein gilt als **benutzt**, sobald mindestens ein Feld beantwortet ist ([isUsed]).
 *   Nur ein benutzter Baustein erzeugt ein Event.
 * - Ist der Baustein benutzt, müssen alle Pflichtfelder beantwortet sein und alle Werte zu ihrem Feld passen.
 */
object FieldValueValidator {

    /** `true`, wenn mindestens ein Wert tatsächlich beantwortet ist. Nur dann entsteht ein Event. */
    fun isUsed(values: Map<String, FieldValue>): Boolean = values.values.any { isAnswered(it) }

    /**
     * Gibt alle Probleme zurück. Eine leere Liste heißt: speicherbar (oder gar nicht benutzt).
     * Ein unbenutzter Baustein ist immer problemlos, denn er wird einfach nicht gespeichert.
     */
    fun validate(fields: List<FieldDefinition>, values: Map<String, FieldValue>): List<ValidationProblem> {
        if (!isUsed(values)) return emptyList()

        val problems = mutableListOf<ValidationProblem>()
        val fieldsById = fields.associateBy { it.id }

        // Werte ohne passendes Feld und Werte mit falscher Art
        for ((fieldId, value) in values) {
            val field = fieldsById[fieldId]
            if (field == null) {
                problems.add(ValidationProblem(fieldId, ValidationProblemType.UNKNOWN_FIELD))
            } else if (isAnswered(value)) {
                problems.addAll(checkValue(field, value))
            }
        }

        // Pflichtfelder
        for (field in fields) {
            val value = values[field.id]
            if (field.required && (value == null || !isAnswered(value))) {
                problems.add(ValidationProblem(field.id, ValidationProblemType.REQUIRED_MISSING))
            }
        }
        return problems
    }

    /**
     * Ist der Wert eine echte Antwort? Leerer Text, leere Begriffsliste und eine Auswahl ohne Option
     * zählen als nicht beantwortet. Eine 0 oder ein "Nein" sind dagegen Antworten.
     */
    fun isAnswered(value: FieldValue): Boolean = when (value) {
        is TextValue -> value.text.isNotBlank()
        is TermsValue -> value.terms.any { it.isNotBlank() }
        is ChoiceValue -> value.optionIds.isNotEmpty() || !value.otherText.isNullOrBlank()
        is NumberValue, is ScaleValue, is TriStateValue, is DateTimeValue, is DurationValue, ConfirmedValue -> true
    }

    private fun checkValue(field: FieldDefinition, value: FieldValue): List<ValidationProblem> {
        val wrongType = listOf(ValidationProblem(field.id, ValidationProblemType.WRONG_VALUE_TYPE))
        return when (field) {
            is TextFieldDefinition -> if (value is TextValue) emptyList() else wrongType
            is TermsFieldDefinition -> if (value is TermsValue) checkTerms(field, value) else wrongType
            is NumberFieldDefinition -> if (value is NumberValue) checkNumber(field, value) else wrongType
            is ScaleFieldDefinition -> if (value is ScaleValue) checkScale(field, value) else wrongType
            is ChoiceFieldDefinition -> if (value is ChoiceValue) checkChoice(field, value) else wrongType
            is TriStateFieldDefinition -> if (value is TriStateValue) emptyList() else wrongType
            is DateTimeFieldDefinition -> if (value is DateTimeValue) emptyList() else wrongType
            is DurationFieldDefinition -> if (value is DurationValue) checkDuration(field, value) else wrongType
            is ConfirmationFieldDefinition -> if (value is ConfirmedValue) emptyList() else wrongType
        }
    }

    private fun checkTerms(field: TermsFieldDefinition, value: TermsValue): List<ValidationProblem> {
        val maxTerms = field.maxTerms ?: return emptyList()
        val termCount = value.terms.count { it.isNotBlank() }
        return if (termCount > maxTerms) {
            listOf(ValidationProblem(field.id, ValidationProblemType.TOO_MANY_TERMS))
        } else {
            emptyList()
        }
    }

    private fun checkNumber(field: NumberFieldDefinition, value: NumberValue): List<ValidationProblem> {
        // Grenzen und Nachkommastellen: bei Feldern mit Einheiten kommen sie von der gewählten Einheit
        val decimals: Int
        val min: Double?
        val max: Double?
        if (field.units.isEmpty()) {
            if (value.unit != null) {
                return listOf(ValidationProblem(field.id, ValidationProblemType.UNIT_NOT_ALLOWED))
            }
            decimals = field.decimals
            min = field.min
            max = field.max
        } else {
            val unit = value.unit
                ?: return listOf(ValidationProblem(field.id, ValidationProblemType.UNIT_MISSING))
            val allowed = field.units.firstOrNull { it.unit == unit }
                ?: return listOf(ValidationProblem(field.id, ValidationProblemType.UNIT_NOT_ALLOWED))
            decimals = allowed.decimals
            min = allowed.min
            max = allowed.max
        }

        val problems = mutableListOf<ValidationProblem>()
        val number = value.number
        if (min != null && number < min) {
            problems.add(ValidationProblem(field.id, ValidationProblemType.OUT_OF_RANGE))
        } else if (max != null && number > max) {
            problems.add(ValidationProblem(field.id, ValidationProblemType.OUT_OF_RANGE))
        }
        if (hasMoreDecimalsThanAllowed(number, decimals)) {
            problems.add(ValidationProblem(field.id, ValidationProblemType.TOO_MANY_DECIMALS))
        }
        return problems
    }

    /**
     * Prüft, ob die Zahl nach Verschieben des Kommas um [decimals] Stellen eine ganze Zahl ist.
     * Kleine Rundungsfehler der Gleitkommazahl (z. B. 36.6 * 10 = 366.00000000000006) werden toleriert.
     */
    private fun hasMoreDecimalsThanAllowed(number: Double, decimals: Int): Boolean {
        var factor = 1.0
        repeat(decimals) { factor *= 10.0 }
        val scaled = number * factor
        val nearestWholeNumber = kotlin.math.round(scaled)
        return kotlin.math.abs(scaled - nearestWholeNumber) > 1e-6
    }

    private fun checkScale(field: ScaleFieldDefinition, value: ScaleValue): List<ValidationProblem> {
        val isInRange = value.value in field.min..field.max
        val isOnStep = (value.value - field.min) % field.step == 0
        return if (isInRange && isOnStep) {
            emptyList()
        } else {
            listOf(ValidationProblem(field.id, ValidationProblemType.OUT_OF_RANGE))
        }
    }

    private fun checkChoice(field: ChoiceFieldDefinition, value: ChoiceValue): List<ValidationProblem> {
        val problems = mutableListOf<ValidationProblem>()
        val knownOptionIds = field.options.map { it.id }.toSet()
        if (value.optionIds.any { it !in knownOptionIds }) {
            problems.add(ValidationProblem(field.id, ValidationProblemType.UNKNOWN_OPTION))
        }
        if (!field.allowMultiple && value.optionIds.size > 1) {
            problems.add(ValidationProblem(field.id, ValidationProblemType.MULTIPLE_NOT_ALLOWED))
        }
        if (!field.allowOther && !value.otherText.isNullOrBlank()) {
            problems.add(ValidationProblem(field.id, ValidationProblemType.OTHER_NOT_ALLOWED))
        }
        return problems
    }

    private fun checkDuration(field: DurationFieldDefinition, value: DurationValue): List<ValidationProblem> {
        return if (value.minutes >= 1) {
            emptyList()
        } else {
            listOf(ValidationProblem(field.id, ValidationProblemType.OUT_OF_RANGE))
        }
    }
}
