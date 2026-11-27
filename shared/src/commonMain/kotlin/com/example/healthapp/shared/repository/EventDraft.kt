package com.example.healthapp.shared.repository

import com.example.healthapp.shared.data.quicknote.QuickNoteEntity
import kotlin.time.Instant

data class EventDraft(
    val sourceQuickNoteId: String?,
    val definitionId: String?,
    val note: String?,
    val occurredAt: Instant,
    val durationMinutes: Int?,
    val trackableIds: List<String>,
    val valuesJson: String = "{}"
) {
    companion object {
        fun fromQuickNote(quickNote: QuickNoteEntity): EventDraft{
            return EventDraft(
                sourceQuickNoteId = quickNote.id,
                definitionId = null,
                note = quickNote.text,
                occurredAt =quickNote.enteredAt,
                durationMinutes = null,
                trackableIds = emptyList(),
            )
        }
        fun fromTrackable(trackableId: String, now: Instant): EventDraft{
            return EventDraft(
                sourceQuickNoteId = null,
                definitionId = null,
                note = null,
                occurredAt = now,
                durationMinutes = null,
                trackableIds = listOf(trackableId)
            )
        }
    }

    }

