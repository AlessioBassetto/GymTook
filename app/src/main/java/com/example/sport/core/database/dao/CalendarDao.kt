package com.example.sport.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import com.example.sport.core.database.relation.CalendarSessionRow
import kotlinx.coroutines.flow.Flow

/** Allenamenti conclusi per il calendario della costanza (heatmap annuale). */
@Dao
interface CalendarDao {

    /**
     * Tutti gli allenamenti conclusi, dal più vecchio: poche colonne per riga, quindi anche anni di
     * storico restano una lettura leggera. Il Flow si aggiorna a ogni allenamento salvato, corretto
     * o eliminato e a ogni ricalcolo dei record.
     */
    @Query(
        """
        SELECT id, title, started_at, ended_at, calories_burned, has_personal_record, personal_records
        FROM workout_sessions
        WHERE status = 'COMPLETED'
        ORDER BY started_at ASC, id ASC
        """,
    )
    fun observeCompletedSessions(): Flow<List<CalendarSessionRow>>
}
