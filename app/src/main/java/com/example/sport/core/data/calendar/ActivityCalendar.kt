package com.example.sport.core.data.calendar

import com.example.sport.core.model.SessionRecord
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/*
 * Calendario della costanza (heatmap annuale): funzioni pure, senza Android né database. Il
 * calendario si ricostruisce da zero a ogni cambio dello storico, quindi un allenamento eliminato
 * o un record ricalcolato cambiano colore al giorno senza altri passaggi.
 */

/** I tre stati di un giorno passato. */
enum class DayActivity {
    /** Nessun allenamento registrato (grigio). */
    REST,

    /** Almeno un allenamento concluso (blu). */
    WORKOUT,

    /** Almeno un allenamento con un record personale battuto (giallo). */
    RECORD,
}

/** Allenamento concluso, con quanto serve al riepilogo del giorno. */
data class CalendarSession(
    val id: Long,
    val title: String,
    val startedAt: Instant,
    val endedAt: Instant?,
    val caloriesBurned: Int?,
    val records: List<SessionRecord>,
) {
    val duration: Duration? get() = endedAt?.let { Duration.between(startedAt, it) }
}

/** Un giorno con almeno un allenamento (i giorni di riposo non hanno righe). */
data class CalendarDay(val date: LocalDate, val sessions: List<CalendarSession>) {
    val activity: DayActivity
        get() = if (sessions.any { it.records.isNotEmpty() }) DayActivity.RECORD else DayActivity.WORKOUT

    val records: List<SessionRecord> get() = sessions.flatMap { it.records }
}

/**
 * Serie di costanza: settimane consecutive (da lunedì a domenica) con almeno un allenamento.
 * In palestra i giorni di riposo fanno parte del programma, quindi la serie si conta a settimane.
 *
 * @property activeDays giorni di allenamento dentro la serie.
 * @property includesCurrentWeek false se in questa settimana non ci si è ancora allenati: la serie
 *   è ancora viva (la settimana non è finita), ma va continuata entro domenica.
 */
data class ConsistencyStreak(
    val weeks: Int,
    val activeDays: Int,
    val includesCurrentWeek: Boolean,
)

/** Giorni di allenamento e giorni da record di un anno. */
data class YearSummary(val workoutDays: Int, val recordDays: Int)

/** Tutto ciò che serve alla schermata Calendario. */
data class ActivityCalendar(
    val today: LocalDate,
    /** Fuso dell'utente: orari di inizio e fine degli allenamenti nel riepilogo del giorno. */
    val zone: ZoneId,
    /** Solo i giorni con almeno un allenamento. */
    val days: Map<LocalDate, CalendarDay>,
    /** Anni da mostrare, dal più recente (l'anno corrente c'è sempre). */
    val years: List<Int>,
    val streak: ConsistencyStreak,
    val yearSummaries: Map<Int, YearSummary>,
) {
    fun activityOn(date: LocalDate): DayActivity = days[date]?.activity ?: DayActivity.REST

    fun summaryOf(year: Int): YearSummary = yearSummaries[year] ?: YearSummary(0, 0)
}

/**
 * Costruisce il calendario dagli allenamenti conclusi: ogni allenamento cade nel giorno in cui è
 * iniziato, nel fuso [zone] (un allenamento iniziato alle 23:30 resta di quel giorno).
 */
fun buildActivityCalendar(sessions: List<CalendarSession>, zone: ZoneId, today: LocalDate): ActivityCalendar {
    val days = sessions
        .groupBy { it.startedAt.atZone(zone).toLocalDate() }
        .mapValues { (date, daySessions) -> CalendarDay(date, daySessions.sortedBy { it.startedAt }) }
    val firstYear = minOf(days.keys.minOfOrNull { it.year } ?: today.year, today.year)
    val lastYear = maxOf(days.keys.maxOfOrNull { it.year } ?: today.year, today.year)
    val summaries = days.values.groupBy { it.date.year }.mapValues { (_, yearDays) ->
        YearSummary(workoutDays = yearDays.size, recordDays = yearDays.count { it.activity == DayActivity.RECORD })
    }
    return ActivityCalendar(
        today = today,
        zone = zone,
        days = days,
        years = (lastYear downTo firstYear).toList(),
        streak = weeklyStreak(days.keys, today),
        yearSummaries = summaries,
    )
}

/** Lunedì della settimana di [date]. */
fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/**
 * Serie di settimane consecutive con almeno un allenamento, fino a oggi. Se questa settimana non
 * ha ancora allenamenti la serie parte dalla settimana scorsa: non è interrotta finché la
 * settimana non finisce. Gli allenamenti con data futura (orologio cambiato) non contano.
 */
fun weeklyStreak(activeDates: Collection<LocalDate>, today: LocalDate): ConsistencyStreak {
    val daysByWeek = activeDates.asSequence()
        .filter { !it.isAfter(today) }
        .distinct()
        .groupBy(::weekStart)
    val currentWeek = weekStart(today)
    val includesCurrentWeek = currentWeek in daysByWeek
    var week = if (includesCurrentWeek) currentWeek else currentWeek.minusWeeks(1)
    var weeks = 0
    var activeDays = 0
    while (true) {
        val weekDays = daysByWeek[week] ?: break
        weeks++
        activeDays += weekDays.size
        week = week.minusWeeks(1)
    }
    return ConsistencyStreak(weeks = weeks, activeDays = activeDays, includesCurrentWeek = includesCurrentWeek)
}

// ---------------------------------------------------------------------------- Griglia annuale

/** Stato di una cella della griglia annuale. */
enum class CellState {
    /** Giorno dell'anno precedente o successivo nella prima o nell'ultima colonna: non si disegna. */
    OUTSIDE,
    REST,
    WORKOUT,
    RECORD,

    /** Giorno dopo oggi: ancora da vivere. */
    FUTURE,
}

/**
 * Griglia di un anno stile heatmap: una colonna per settimana, sette righe da lunedì (0) a
 * domenica (6). La prima colonna è la settimana del 1° gennaio, l'ultima quella del 31 dicembre.
 * Gli stati sono precalcolati in un array: il disegno di centinaia di celle per fotogramma (zoom
 * con due dita) non crea oggetti.
 */
class YearGrid internal constructor(
    val year: Int,
    val firstMonday: LocalDate,
    val weekCount: Int,
    private val states: ByteArray,
    private val daysOfMonth: ByteArray,
    /** Colonna che contiene il giorno 1 di ogni mese (indice 0 = gennaio). */
    val monthStartWeeks: IntArray,
    /** Colonna e riga di oggi, o -1 se oggi non è in quest'anno. */
    val todayWeek: Int,
    val todayDay: Int,
) {
    fun stateAt(week: Int, day: Int): CellState =
        if (week !in 0 until weekCount || day !in 0 until DAYS_PER_WEEK) CellState.OUTSIDE else CELL_STATES[states[week * DAYS_PER_WEEK + day].toInt()]

    /** Giorno del mese (1–31) della cella, 0 per le celle fuori dall'anno. */
    fun dayOfMonthAt(week: Int, day: Int): Int =
        if (week !in 0 until weekCount || day !in 0 until DAYS_PER_WEEK) 0 else daysOfMonth[week * DAYS_PER_WEEK + day].toInt()

    /** Data della cella, null se fuori dall'anno. */
    fun dateAt(week: Int, day: Int): LocalDate? =
        if (stateAt(week, day) == CellState.OUTSIDE) null else firstMonday.plusDays(week * DAYS_PER_WEEK.toLong() + day)

    /** Colonna della settimana che contiene [date] (anche fuori dall'anno: utile per centrare la vista). */
    fun weekOf(date: LocalDate): Int = Math.floorDiv(ChronoUnit.DAYS.between(firstMonday, date), DAYS_PER_WEEK.toLong()).toInt()

    companion object {
        const val DAYS_PER_WEEK = 7

        /** Le settimane di un anno occupano al massimo 54 colonne (anno bisestile da domenica). */
        const val MAX_WEEKS = 54

        private val CELL_STATES = CellState.entries.toTypedArray()
    }
}

/** Griglia di [year] con lo stato di ogni giorno. */
fun ActivityCalendar.yearGrid(year: Int): YearGrid {
    val firstDay = LocalDate.of(year, 1, 1)
    val lastDay = LocalDate.of(year, 12, 31)
    val firstMonday = weekStart(firstDay)
    val weekCount = (ChronoUnit.DAYS.between(firstMonday, lastDay) / YearGrid.DAYS_PER_WEEK + 1).toInt()
    val cells = weekCount * YearGrid.DAYS_PER_WEEK
    val states = ByteArray(cells)
    val daysOfMonth = ByteArray(cells)
    var date = firstMonday
    for (index in 0 until cells) {
        val state = when {
            date.year != year -> CellState.OUTSIDE
            date.isAfter(today) -> CellState.FUTURE
            else -> when (activityOn(date)) {
                DayActivity.REST -> CellState.REST
                DayActivity.WORKOUT -> CellState.WORKOUT
                DayActivity.RECORD -> CellState.RECORD
            }
        }
        states[index] = state.ordinal.toByte()
        daysOfMonth[index] = if (state == CellState.OUTSIDE) 0 else date.dayOfMonth.toByte()
        date = date.plusDays(1)
    }
    val todayIndex = if (today.year == year) ChronoUnit.DAYS.between(firstMonday, today).toInt() else -1
    return YearGrid(
        year = year,
        firstMonday = firstMonday,
        weekCount = weekCount,
        states = states,
        daysOfMonth = daysOfMonth,
        monthStartWeeks = IntArray(12) { month ->
            (ChronoUnit.DAYS.between(firstMonday, LocalDate.of(year, month + 1, 1)) / YearGrid.DAYS_PER_WEEK).toInt()
        },
        todayWeek = if (todayIndex >= 0) todayIndex / YearGrid.DAYS_PER_WEEK else -1,
        todayDay = if (todayIndex >= 0) todayIndex % YearGrid.DAYS_PER_WEEK else -1,
    )
}
