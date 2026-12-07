package com.example.sport.core.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.sport.core.data.calendar.DayActivity
import com.example.sport.core.database.DatabaseTest
import com.example.sport.core.database.T0
import com.example.sport.core.database.calorieRepository
import com.example.sport.core.database.entity.AppMetadataEntity
import com.example.sport.core.database.personalRecordRepository
import com.example.sport.core.model.SessionRecord
import com.example.sport.core.model.SessionRecordKind
import com.example.sport.core.workout.TestClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.LocalDate

/**
 * Record personali sul database reale: si salvano alla fine di ogni allenamento e si ricalcolano
 * da soli quando lo storico cambia (eliminazione, correzione, pesate per il tapis roulant).
 */
@RunWith(AndroidJUnit4::class)
class PersonalRecordRepositoryTest : DatabaseTest() {

    private val clock = TestClock(T0)
    private lateinit var workout: WorkoutRepository
    private lateinit var progress: ProgressRepository
    private lateinit var calendar: ActivityCalendarRepository

    @Before
    fun setUp() = runTest {
        seedBundledCatalog()
        workout = WorkoutRepository(db.workoutSessionDao(), db.machineSetupDao(), db.calorieRepository(clock), clock)
        progress = ProgressRepository(db.workoutSessionDao(), db.bodyWeightDao(), db.progressDao(), db.exerciseDao(), db.calorieRepository(clock), clock)
        calendar = ActivityCalendarRepository(db.calendarDao(), clock)
    }

    private suspend fun log(dayOffset: Long, vararg exercises: Pair<String, List<LoggedSet>>) =
        logSession(workout, db.workoutSessionDao(), clock, dayOffset, *exercises)

    private suspend fun records(): Map<Long, List<SessionRecord>> =
        db.personalRecordDao().getRecordStates().associate { state ->
            assertEquals("Flag e lista coincidono", state.personalRecords.isNotEmpty(), state.hasPersonalRecord)
            state.id to state.personalRecords
        }

    private suspend fun recordSessions(): Set<Long> = records().filterValues { it.isNotEmpty() }.keys

    @Test
    fun finishingAWorkout_savesTheRecordsItBeat() = runTest {
        val first = log(0, BENCH to listOf(LoggedSet(100.0, 5)), SQUAT to listOf(LoggedSet(120.0, 5)))
        assertTrue("Il primo allenamento è il punto di partenza", recordSessions().isEmpty())

        val second = log(2, BENCH to listOf(LoggedSet(102.5, 5)), SQUAT to listOf(LoggedSet(110.0, 5)))
        val third = log(4, BENCH to listOf(LoggedSet(90.0, 8)))

        assertEquals(setOf(second), recordSessions())
        val bench = records().getValue(second)
        assertEquals(listOf(SessionRecordKind.MAX_WEIGHT, SessionRecordKind.ESTIMATED_ONE_REP_MAX), bench.map { it.kind })
        assertTrue(bench.all { it.exerciseId == BENCH })
        assertEquals(100.0, bench.first().previous, 0.0)
        assertTrue("Lo squat più leggero non è un record", records().getValue(first).isEmpty() && records().getValue(third).isEmpty())
        assertEquals(
            AppMetadataEntity.KEY_PERSONAL_RECORDS_VERSION + " salvata",
            PersonalRecordRepository.RULES_VERSION.toString(),
            db.personalRecordDao().getMetadata(AppMetadataEntity.KEY_PERSONAL_RECORDS_VERSION),
        )
    }

    @Test
    fun warmUpsAndUnfinishedSets_doNotMakeRecords() = runTest {
        log(0, BENCH to listOf(LoggedSet(100.0, 5)))
        log(2, BENCH to listOf(LoggedSet(140.0, 1, com.example.sport.core.model.SetType.WARMUP), LoggedSet(110.0, 3, completed = false), LoggedSet(90.0, 5)))
        assertTrue(recordSessions().isEmpty())
    }

    @Test
    fun deletingTheRecordWorkout_makesTheNextBestOneTheRecord() = runTest {
        log(0, BENCH to listOf(LoggedSet(100.0, 5)))
        val wrong = log(2, BENCH to listOf(LoggedSet(110.0, 5)))
        val real = log(4, BENCH to listOf(LoggedSet(105.0, 5)))
        assertEquals(setOf(wrong), recordSessions())

        progress.deleteSession(wrong)

        assertEquals(setOf(real), recordSessions())
        val record = records().getValue(real).first { it.kind == SessionRecordKind.MAX_WEIGHT }
        assertEquals(105.0, record.value, 0.0)
        assertEquals(100.0, record.previous, 0.0)
    }

    @Test
    fun deletingTheBaseline_turnsTheNextWorkoutIntoTheNewBaseline() = runTest {
        val first = log(0, BENCH to listOf(LoggedSet(100.0, 5)))
        val second = log(2, BENCH to listOf(LoggedSet(102.5, 5)))
        assertEquals(setOf(second), recordSessions())

        progress.deleteSession(first)

        assertTrue("Senza storico precedente non c'è nulla da battere", recordSessions().isEmpty())
    }

    @Test
    fun correctingATypo_removesTheFakeRecord() = runTest {
        log(0, BENCH to listOf(LoggedSet(100.0, 5)))
        val typo = log(2, BENCH to listOf(LoggedSet(1000.0, 5)))
        val later = log(4, BENCH to listOf(LoggedSet(102.5, 5)))
        assertEquals("Il 1000 kg nasconde il record vero", setOf(typo), recordSessions())

        val setId = progress.session(typo)!!.exercises.single().sets.first { it.isCompleted }.id
        progress.updateSet(setId, SetValues(weightKg = 100.0, reps = 5))

        assertEquals(setOf(later), recordSessions())
    }

    @Test
    fun treadmillRecords_needAWeighIn_andFollowTheCalories() = runTest {
        val first = logTreadmill(0, incline = 10.0, speed = 5.0, minutes = 25)
        val longer = logTreadmill(3, incline = 12.0, speed = 5.5, minutes = 30)
        logTreadmill(6, incline = 2.0, speed = 4.0, minutes = 10)
        assertTrue("Senza pesate non ci sono calorie da confrontare", recordSessions().isEmpty())

        // La prima pesata rende stimabili le calorie: i record del tapis compaiono subito.
        progress.saveBodyWeight(LocalDate.of(2026, 11, 2), 80.0)

        assertEquals(setOf(longer), recordSessions())
        val record = records().getValue(longer).single()
        assertEquals(SessionRecordKind.TREADMILL_CALORIES, record.kind)
        assertEquals(TREADMILL, record.exerciseId)
        assertTrue("Più pendenza, velocità e tempo: più calorie", record.value > record.previous)
        assertTrue(record.previous > 0)
        assertTrue(records().getValue(first).isEmpty())
    }

    @Test
    fun recalculation_isIdempotent_andOutdatedRulesTriggerIt() = runTest {
        log(0, BENCH to listOf(LoggedSet(100.0, 5)))
        val second = log(2, BENCH to listOf(LoggedSet(102.5, 5)))
        val repository = db.personalRecordRepository(clock)
        assertEquals("Niente da riscrivere", 0, repository.recalculateAll())

        // Simula i dati lasciati dalla migrazione: record vuoti e regole mai applicate.
        db.openHelper.writableDatabase.execSQL("UPDATE workout_sessions SET has_personal_record = 0, personal_records = '[]'")
        db.openHelper.writableDatabase.execSQL("DELETE FROM app_metadata WHERE `key` = '${AppMetadataEntity.KEY_PERSONAL_RECORDS_VERSION}'")
        assertTrue(recordSessions().isEmpty())

        repository.recalculateIfOutdated()
        assertEquals(setOf(second), recordSessions())
    }

    @Test
    fun calendar_coloursTheDays_andFollowsDeletions() = runTest {
        log(0, BENCH to listOf(LoggedSet(100.0, 5)))
        val record = log(2, BENCH to listOf(LoggedSet(105.0, 5)))
        log(4, BENCH to listOf(LoggedSet(90.0, 10)))

        val before = calendar.observeCalendar().first()
        assertEquals(DayActivity.WORKOUT, before.activityOn(LocalDate.of(2026, 11, 2)))
        assertEquals(DayActivity.RECORD, before.activityOn(LocalDate.of(2026, 11, 4)))
        assertEquals(DayActivity.WORKOUT, before.activityOn(LocalDate.of(2026, 11, 6)))
        assertEquals(DayActivity.REST, before.activityOn(LocalDate.of(2026, 11, 3)))
        assertEquals(LocalDate.of(2026, 11, 6), before.today)
        assertEquals(listOf(2026), before.years)
        assertEquals(1, before.streak.weeks)
        assertEquals(3, before.streak.activeDays)
        val recordDay = before.days.getValue(LocalDate.of(2026, 11, 4))
        assertEquals(Duration.ofMinutes(60), recordDay.sessions.single().duration)
        assertEquals("Allenamento", recordDay.sessions.single().title)
        assertEquals(2, recordDay.records.size)

        progress.deleteSession(record)

        val after = calendar.observeCalendar().first { it.activityOn(LocalDate.of(2026, 11, 4)) == DayActivity.REST }
        assertEquals("Il 90 × 10 (1RM 120) ora batte il 100 × 5", DayActivity.RECORD, after.activityOn(LocalDate.of(2026, 11, 6)))
        assertEquals(2, after.summaryOf(2026).workoutDays)
        assertEquals(1, after.summaryOf(2026).recordDays)
        assertFalse(LocalDate.of(2026, 11, 4) in after.days)
    }

    /** Allenamento con il tapis roulant (una serie), poi "Termina" dopo 40 minuti. */
    private suspend fun logTreadmill(dayOffset: Long, incline: Double, speed: Double, minutes: Int): Long {
        clock.current = T0.plus(Duration.ofDays(dayOffset))
        val dao = db.workoutSessionDao()
        val sessionId = workout.startFree("Tapis")
        val sessionExerciseId = workout.addExercise(sessionId, TREADMILL)
        val set = dao.getSets(sessionExerciseId).minBy { it.setIndex }
        workout.updateMetric(set.id, SetMetric.INCLINE_PERCENT, incline)
        workout.updateMetric(set.id, SetMetric.SPEED_KMH, speed)
        workout.updateMetric(set.id, SetMetric.DURATION_CLOCK, minutes * 60.0)
        workout.setCompleted(set.id, true)
        clock.current = clock.current.plus(Duration.ofMinutes(40))
        workout.finish(sessionId)
        return sessionId
    }

    private companion object {
        const val BENCH = "barbell_bench_press"
        const val SQUAT = "barbell_back_squat"
        const val TREADMILL = "walking_treadmill"
    }
}
