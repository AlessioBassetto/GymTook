package com.example.sport.feature.calendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.sport.core.data.ActivityCalendarRepository
import com.example.sport.core.data.LoggedSet
import com.example.sport.core.data.ProgressRepository
import com.example.sport.core.data.WorkoutRepository
import com.example.sport.core.data.calendar.DayActivity
import com.example.sport.core.data.logSession
import com.example.sport.core.database.DatabaseTest
import com.example.sport.core.database.T0
import com.example.sport.core.database.calorieRepository
import com.example.sport.core.workout.TestClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Calendario sul database reale: giorni selezionabili e riepilogo coerente con lo storico. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CalendarViewModelTest : DatabaseTest() {

    private val clock = TestClock(T0)
    private lateinit var workout: WorkoutRepository
    private lateinit var progress: ProgressRepository

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        seedBundledCatalog()
        workout = WorkoutRepository(db.workoutSessionDao(), db.machineSetupDao(), db.calorieRepository(clock), clock)
        progress = ProgressRepository(db.workoutSessionDao(), db.bodyWeightDao(), db.progressDao(), db.exerciseDao(), db.calorieRepository(clock), clock)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun log(dayOffset: Long, vararg exercises: Pair<String, List<LoggedSet>>) =
        logSession(workout, db.workoutSessionDao(), clock, dayOffset, *exercises)

    @Test
    fun onlyDaysWithWorkouts_openTheSummary_whichClosesWhenTheirWorkoutIsDeleted() = runTest {
        log(0, BENCH to listOf(LoggedSet(100.0, 5)))
        val record = log(2, BENCH to listOf(LoggedSet(105.0, 5)))
        val viewModel = CalendarViewModel(ActivityCalendarRepository(db.calendarDao(), clock))
        backgroundScope.launch(Dispatchers.Main) { viewModel.state.collect {} }
        viewModel.state.first { it.calendar != null }

        viewModel.selectDay(LocalDate.of(2026, 11, 3))
        assertNull("Un giorno di riposo non ha nulla da riepilogare", viewModel.state.value.selectedDay)

        viewModel.selectDay(RECORD_DAY)
        val open = viewModel.state.first { it.selectedDay != null }.selectedDay!!
        assertEquals(DayActivity.RECORD, open.activity)
        assertEquals(listOf(record), open.sessions.map { it.id })

        // Eliminato dal dettaglio l'unico allenamento del giorno: il riepilogo si chiude da solo…
        progress.deleteSession(record)
        viewModel.state.first { it.calendar?.days?.containsKey(RECORD_DAY) == false }
        assertNull(viewModel.state.value.selectedDay)

        // …e non si riapre se in quel giorno se ne registra un altro.
        log(2, BENCH to listOf(LoggedSet(80.0, 5)))
        val after = viewModel.state.first { it.calendar?.activityOn(RECORD_DAY) == DayActivity.WORKOUT }
        assertNull(after.selectedDay)
    }

    @Test
    fun dismissingTheSummary_closesIt() = runTest {
        log(0, BENCH to listOf(LoggedSet(100.0, 5)))
        val viewModel = CalendarViewModel(ActivityCalendarRepository(db.calendarDao(), clock))
        backgroundScope.launch(Dispatchers.Main) { viewModel.state.collect {} }
        viewModel.state.first { it.calendar != null }

        viewModel.selectDay(LocalDate.of(2026, 11, 2))
        assertEquals(DayActivity.WORKOUT, viewModel.state.first { it.selectedDay != null }.selectedDay!!.activity)
        viewModel.dismissDay()
        assertNull(viewModel.state.first { it.selectedDay == null }.selectedDay)
    }

    private companion object {
        const val BENCH = "barbell_bench_press"

        /** Mercoledì 4 novembre 2026 (T0 + 2 giorni). */
        val RECORD_DAY: LocalDate = LocalDate.of(2026, 11, 4)
    }
}
