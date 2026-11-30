package com.example.healthapp.shared.data.trackable

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import com.example.healthapp.shared.data.event.EventDefinitionEntity
import kotlin.time.Instant

@Entity(
    //Name der Tabelle in der Datenbank (Plural, wie bei event_trackables)
    tableName = "trackable_blocks",
    //Zusammengesetzter Primärschlüssel: Derselbe Baustein kann nur einmal in einer Maske liegen
    primaryKeys = ["trackableId", "definitionId"],
    foreignKeys = [
        ForeignKey(
            entity = TrackableEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackableId"],
            //Wird ein Trackable gelöscht, verschwindet auch seine Maskenkonfiguration
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = EventDefinitionEntity::class,
            parentColumns = ["id"],
            childColumns = ["definitionId"],
            //Eine Definition, die noch in einer Maske steckt, darf nicht gelöscht werden
            onDelete = ForeignKey.RESTRICT
        )
    ],
    //Kein Index für trackableId, da sie als erste Spalte des Primärschlüssels schon einen hat
    //definitionId braucht einen eigenen Index, weil der Fremdschlüssel auch in dieser Richtung prüft.
    indices = [Index("definitionId")]
)
data class TrackableBlockEntity(
    val trackableId: String,
    val definitionId: String,
    //Reihenfolge in der Maske (0, 1, 2, ...) bewusst nicht eindeutig
    val position: Int,
    //Für späteren Sync: Wann würde die Zeile zuletzt geändert (zB beim Umsortieren)
    val updatedAt: Instant
)