package com.example.healthapp.shared.data.trackable

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.healthapp.shared.data.event.EventDefinitionEntity
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

@Dao
interface TrackableBlockDao {
    //Legt einen Baustein an. Gibt es ihn in dieser Maske schon, bricht Room mit einem Fehler ab
    @Insert
    suspend fun insert(block: TrackableBlockEntity)

    //Entfernt einen Baustein aus einer Maske. Die Definition selbst bleibt bestehen.
    @Query("DELETE FROM trackable_blocks WHERE trackableId = :trackableId AND definitionID = :definitionId")
    suspend fun delete(trackableId: String, definitionId: String)

    //Ändert die Position eines Bausteins und merkt sich den Zeitpunkt der Änderung
    @Query("UPDATE trackable_blocks SET position = :position, updatedAt = :updatedAt WHERE trackableId = :trackableId AND definitionId = :definitionId")
    suspend fun updatePosition(trackableId: String, definitionId: String, position: Int, updatedAt: Instant)

    //Die Bausteine einer Maske in der eingestellten Reihenfolge
    @Query("SELECT * FROM trackable_blocks WHERE trackableId = :trackableId ORDER BY position")
    suspend fun getBlocks(trackableId: String): List<TrackableBlockEntity>

    //Die Definition der Bausteine einer Maske in der eingestellten Reihenfolge
    //JOIN verbindet beide Tabellen: Zu jeder Zeile aus trackable_blocks wird die passende Definition gesucht
    @Query("SELECT event_definitions.* FROM event_definitions INNER JOIN trackable_blocks ON event_definitions.id = trackable_blocks.definitionId WHERE trackable_blocks.trackableId = :trackableId ORDER BY trackable_blocks.position")
    fun observeDefinitions(trackableId: String): Flow<List<EventDefinitionEntity>>
}