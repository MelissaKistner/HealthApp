package com.example.healthapp.shared.catalog

/**
 * Der Katalog aller fertigen Eventbausteine. Er liegt im Code und wird nicht in die Datenbank geschrieben.
 * Beim Anlegen eines Trackables wird die gewünschte Vorlage mit [EventBlockTemplate.toEventDefinition] kopiert.
 *
 * Die Vorlagen für ganze Trackables (Migräne, Menstruation, ...) gehören nicht hierher, sie kommen separat.
 */
object EventBlockCatalog {

    /** Alle Vorlagen, in der Reihenfolge der Gruppen. */
    val all: List<EventBlockTemplate> =
        ComplaintTemplates.all +
            MedicationTemplates.all +
            MeasurementTemplates.all +
            DigestionTemplates.all +
            SleepAndMoodTemplates.all +
            CycleTemplates.all +
            RespiratoryAllergySkinTemplates.all +
            FurtherTemplates.all

    private val byId: Map<String, EventBlockTemplate> = all.associateBy { it.id }

    /** Die Vorlage mit dieser Kennung, oder `null`, wenn es keine gibt. */
    fun findById(templateId: String): EventBlockTemplate? = byId[templateId]

    /** Alle Vorlagen einer Gruppe, in Katalogreihenfolge. */
    fun inGroup(group: BlockGroup): List<EventBlockTemplate> = all.filter { it.group == group }
}
