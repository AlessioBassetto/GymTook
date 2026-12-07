package com.example.sport.core.database.relation

import androidx.room.ColumnInfo
import com.example.sport.core.model.SessionRecord
import java.time.Instant

/**
 * Record personali di un allenamento: si legge per confrontare il calcolo nuovo con quello salvato
 * e si scrive con un aggiornamento parziale di `workout_sessions` (solo queste due colonne).
 */
data class SessionRecordState(
    val id: Long,

    @ColumnInfo(name = "has_personal_record")
    val hasPersonalRecord: Boolean,

    @ColumnInfo(name = "personal_records")
    val personalRecords: List<SessionRecord>,
)

/** Allenamento concluso come lo mostra il calendario: un pallino per giorno e il riepilogo al tocco. */
data class CalendarSessionRow(
    val id: Long,

    val title: String,

    @ColumnInfo(name = "started_at")
    val startedAt: Instant,

    @ColumnInfo(name = "ended_at")
    val endedAt: Instant?,

    @ColumnInfo(name = "calories_burned")
    val caloriesBurned: Int?,

    @ColumnInfo(name = "has_personal_record")
    val hasPersonalRecord: Boolean,

    @ColumnInfo(name = "personal_records")
    val personalRecords: List<SessionRecord>,
)
