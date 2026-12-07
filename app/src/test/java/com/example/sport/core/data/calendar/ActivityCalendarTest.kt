package com.example.sport.core.data.calendar

import com.example.sport.core.model.SessionRecord
import com.example.sport.core.model.SessionRecordKind
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ActivityCalendarTest {

    private val utc: ZoneId = ZoneOffset.UTC

    /** Lunedì 7 dicembre 2026. */
    private val today: LocalDate = LocalDate.of(2026, 12, 7)

    private val benchRecord = SessionRecord(
        exerciseId = "barbell_bench_press",
        exerciseName = "Panca piana",
        kind = SessionRecordKind.MAX_WEIGHT,
        value = 102.5,
        reps = 5,
        previous = 100.0,
        previousReps = 5,
    )

    private fun session(id: Long, start: String, minutes: Long = 60, records: List<SessionRecord> = emptyList()): CalendarSession {
        val startedAt = Instant.parse(start)
        return CalendarSession(id, "Allenamento $id", startedAt, startedAt.plus(Duration.ofMinutes(minutes)), 300, records)
    }

    private fun calendar(vararg sessions: CalendarSession, zone: ZoneId = utc, on: LocalDate = today) =
        buildActivityCalendar(sessions.toList(), zone, on)

    // ------------------------------------------------------------------ Giorni

    @Test
    fun days_areColouredByTheirWorkouts() {
        val calendar = calendar(
            session(1, "2026-12-01T07:00:00Z"),
            session(2, "2026-12-03T18:00:00Z", records = listOf(benchRecord)),
            session(3, "2026-12-03T07:00:00Z"),
        )
        assertEquals(DayActivity.WORKOUT, calendar.activityOn(LocalDate.of(2026, 12, 1)))
        assertEquals(DayActivity.RECORD, calendar.activityOn(LocalDate.of(2026, 12, 3)))
        assertEquals(DayActivity.REST, calendar.activityOn(LocalDate.of(2026, 12, 2)))
        val recordDay = calendar.days.getValue(LocalDate.of(2026, 12, 3))
        assertEquals("Allenamenti del giorno in ordine di orario", listOf(3L, 2L), recordDay.sessions.map { it.id })
        assertEquals(listOf(benchRecord), recordDay.records)
        assertEquals(Duration.ofMinutes(60), recordDay.sessions.first().duration)
        assertEquals(YearSummary(workoutDays = 2, recordDays = 1), calendar.summaryOf(2026))
    }

    @Test
    fun aWorkout_belongsToTheLocalDayItStarted() {
        // 23:30 UTC del 10 marzo sono le 00:30 dell'11 a Roma.
        val rome = calendar(session(1, "2026-03-10T23:30:00Z"), zone = ZoneId.of("Europe/Rome"))
        assertEquals(setOf(LocalDate.of(2026, 3, 11)), rome.days.keys)
        val london = calendar(session(1, "2026-03-10T23:30:00Z"), zone = ZoneId.of("Europe/London"))
        assertEquals(setOf(LocalDate.of(2026, 3, 10)), london.days.keys)
    }

    @Test
    fun years_goFromTheMostRecent_includingTheCurrentAndTheEmptyOnes() {
        val calendar = calendar(session(1, "2024-05-20T07:00:00Z"), session(2, "2026-01-05T07:00:00Z"))
        assertEquals(listOf(2026, 2025, 2024), calendar.years)
        assertEquals(YearSummary(0, 0), calendar.summaryOf(2025))
        assertEquals(1, calendar.summaryOf(2024).workoutDays)
    }

    @Test
    fun noWorkouts_showOnlyTheCurrentYear() {
        val calendar = calendar()
        assertEquals(listOf(2026), calendar.years)
        assertTrue(calendar.days.isEmpty())
        assertEquals(ConsistencyStreak(weeks = 0, activeDays = 0, includesCurrentWeek = false), calendar.streak)
    }

    // ------------------------------------------------------------------ Serie di costanza

    @Test
    fun streak_countsConsecutiveWeeksWithAWorkout() {
        val wednesday = LocalDate.of(2026, 12, 9)
        val streak = weeklyStreak(
            listOf(
                LocalDate.of(2026, 12, 7), // questa settimana
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3), // settimana scorsa
                LocalDate.of(2026, 11, 25),
                // 16–22 novembre: nessun allenamento, la serie si ferma qui
                LocalDate.of(2026, 11, 10),
            ),
            wednesday,
        )
        assertEquals(ConsistencyStreak(weeks = 3, activeDays = 4, includesCurrentWeek = true), streak)
    }

    @Test
    fun streak_isStillAlive_whenThisWeekHasNoWorkoutYet() {
        val streak = weeklyStreak(listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 24)), LocalDate.of(2026, 12, 9))
        assertEquals(ConsistencyStreak(weeks = 2, activeDays = 2, includesCurrentWeek = false), streak)
    }

    @Test
    fun streak_isBroken_afterAWholeWeekWithoutWorkouts() {
        assertEquals(0, weeklyStreak(listOf(LocalDate.of(2026, 11, 24)), LocalDate.of(2026, 12, 9)).weeks)
    }

    @Test
    fun streak_ignoresFutureDates_andCountsEachDayOnce() {
        val sunday = LocalDate.of(2026, 12, 13)
        val wednesday = LocalDate.of(2026, 12, 9)
        val future = weeklyStreak(listOf(sunday), wednesday)
        assertEquals(ConsistencyStreak(0, 0, includesCurrentWeek = false), future)
        val twice = weeklyStreak(listOf(wednesday, wednesday, sunday), sunday)
        assertEquals(ConsistencyStreak(weeks = 1, activeDays = 2, includesCurrentWeek = true), twice)
    }

    @Test
    fun weeksStartOnMonday() {
        assertEquals(LocalDate.of(2026, 12, 7), weekStart(LocalDate.of(2026, 12, 13)))
        assertEquals(LocalDate.of(2026, 12, 7), weekStart(LocalDate.of(2026, 12, 7)))
        assertEquals(LocalDate.of(2025, 12, 29), weekStart(LocalDate.of(2026, 1, 1)))
    }

    // ------------------------------------------------------------------ Griglia annuale

    @Test
    fun yearGrid_2026_startsOnTheMondayBeforeTheFirstOfJanuary() {
        val grid = calendar().yearGrid(2026)
        // Il 1° gennaio 2026 è giovedì: la prima colonna parte da lunedì 29 dicembre 2025.
        assertEquals(LocalDate.of(2025, 12, 29), grid.firstMonday)
        assertEquals(53, grid.weekCount)
        repeat(3) { day -> assertEquals(CellState.OUTSIDE, grid.stateAt(0, day)) }
        assertNull(grid.dateAt(0, 2))
        assertEquals(0, grid.dayOfMonthAt(0, 2))
        assertEquals(LocalDate.of(2026, 1, 1), grid.dateAt(0, 3))
        assertEquals(1, grid.dayOfMonthAt(0, 3))
        // Il 31 dicembre è giovedì: venerdì, sabato e domenica dell'ultima colonna sono del 2027.
        assertEquals(LocalDate.of(2026, 12, 31), grid.dateAt(52, 3))
        repeat(3) { offset -> assertEquals(CellState.OUTSIDE, grid.stateAt(52, 4 + offset)) }
    }

    @Test
    fun yearGrid_monthLabelsSitOnTheColumnOfTheFirstDay() {
        val grid = calendar().yearGrid(2026)
        assertArrayEquals(intArrayOf(0, 4, 8, 13, 17, 22, 26, 30, 35, 39, 43, 48), grid.monthStartWeeks)
        (1..12).forEach { month ->
            val first = LocalDate.of(2026, month, 1)
            val week = grid.monthStartWeeks[month - 1]
            assertTrue("1/$month nella colonna $week", (0 until 7).any { grid.dateAt(week, it) == first })
        }
    }

    @Test
    fun yearGrid_leapYearStartingOnSunday_needs54Columns() {
        // 2012: bisestile, inizia di domenica e finisce di lunedì.
        val grid = calendar(on = LocalDate.of(2012, 6, 1)).yearGrid(2012)
        assertEquals(YearGrid.MAX_WEEKS, grid.weekCount)
        assertEquals(LocalDate.of(2012, 1, 1), grid.dateAt(0, 6))
        assertEquals(LocalDate.of(2012, 12, 31), grid.dateAt(53, 0))
    }

    @Test
    fun yearGrid_marksWorkouts_records_rest_today_andTheFuture() {
        val calendar = calendar(
            session(1, "2026-12-01T07:00:00Z"),
            session(2, "2026-12-03T07:00:00Z", records = listOf(benchRecord)),
        )
        val grid = calendar.yearGrid(2026)
        fun state(date: LocalDate): CellState {
            val week = grid.weekOf(date)
            val day = (0 until 7).first { grid.dateAt(week, it) == date }
            return grid.stateAt(week, day)
        }
        assertEquals(CellState.WORKOUT, state(LocalDate.of(2026, 12, 1)))
        assertEquals(CellState.RECORD, state(LocalDate.of(2026, 12, 3)))
        assertEquals(CellState.REST, state(LocalDate.of(2026, 12, 2)))
        assertEquals("Oggi è ancora da vivere ma non è futuro", CellState.REST, state(today))
        assertEquals(CellState.FUTURE, state(LocalDate.of(2026, 12, 8)))
        // Oggi (lunedì 7 dicembre) è la prima riga della colonna 49.
        assertEquals(49, grid.todayWeek)
        assertEquals(0, grid.todayDay)
        assertEquals(today, grid.dateAt(grid.todayWeek, grid.todayDay))
    }

    @Test
    fun yearGrid_ofAPastYear_hasNoTodayAndNoFuture() {
        val grid = calendar(session(1, "2025-02-14T07:00:00Z")).yearGrid(2025)
        assertEquals(-1, grid.todayWeek)
        assertEquals(-1, grid.todayDay)
        val states = (0 until grid.weekCount).flatMap { week -> (0 until 7).map { grid.stateAt(week, it) } }
        assertFalse(CellState.FUTURE in states)
        assertEquals(1, states.count { it == CellState.WORKOUT })
        assertEquals(365, states.count { it != CellState.OUTSIDE })
    }

    @Test
    fun yearGrid_outOfRangeCells_areOutside() {
        val grid = calendar().yearGrid(2026)
        assertEquals(CellState.OUTSIDE, grid.stateAt(-1, 0))
        assertEquals(CellState.OUTSIDE, grid.stateAt(grid.weekCount, 0))
        assertEquals(CellState.OUTSIDE, grid.stateAt(10, 7))
        assertEquals(0, grid.dayOfMonthAt(10, -1))
        assertEquals("Anche fuori dall'anno, per centrare la vista", -1, grid.weekOf(LocalDate.of(2025, 12, 28)))
    }
}
