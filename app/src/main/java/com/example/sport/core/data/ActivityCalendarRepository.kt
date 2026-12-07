package com.example.sport.core.data

import com.example.sport.core.data.calendar.ActivityCalendar
import com.example.sport.core.data.calendar.CalendarSession
import com.example.sport.core.data.calendar.buildActivityCalendar
import com.example.sport.core.database.dao.CalendarDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Calendario della costanza: giorni di riposo (grigi), di allenamento (blu) e da record (gialli).
 *
 * Legge gli allenamenti conclusi con i record già calcolati ([PersonalRecordRepository]): il Flow
 * si aggiorna da solo quando un allenamento viene salvato, corretto o eliminato e quando i record
 * vengono ricalcolati, quindi il colore dei giorni resta sempre coerente con lo storico.
 */
@Singleton
class ActivityCalendarRepository @Inject constructor(
    private val calendarDao: CalendarDao,
    private val clock: Clock,
) {
    /** La data di oggi è letta a ogni aggiornamento: la UI si ri-sottoscrive tornando in primo piano. */
    fun observeCalendar(): Flow<ActivityCalendar> =
        calendarDao.observeCompletedSessions()
            .map { rows ->
                val sessions = rows.map { row ->
                    CalendarSession(
                        id = row.id,
                        title = row.title,
                        startedAt = row.startedAt,
                        endedAt = row.endedAt,
                        caloriesBurned = row.caloriesBurned,
                        // La colonna booleana e la lista coincidono; la lista è la fonte del dettaglio.
                        records = if (row.hasPersonalRecord) row.personalRecords else emptyList(),
                    )
                }
                buildActivityCalendar(sessions, clock.zone, LocalDate.now(clock))
            }
            .flowOn(Dispatchers.Default)
}
