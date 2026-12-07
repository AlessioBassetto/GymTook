package com.example.sport.core.data.progress

import com.example.sport.core.database.relation.CompletedSetRow
import com.example.sport.core.model.SessionRecord
import com.example.sport.core.model.SessionRecordKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class SessionRecordsTest {

    private val t0 = Instant.parse("2026-10-01T07:00:00Z")

    private fun set(exercise: String, session: Long, dayOffset: Long, weight: Double, reps: Int) = CompletedSetRow(
        exerciseId = exercise,
        exerciseName = exercise.replaceFirstChar { it.uppercase() },
        sessionId = session,
        performedAt = t0.plus(Duration.ofDays(dayOffset)),
        weightKg = weight,
        reps = reps,
    )

    private fun treadmill(session: Long, dayOffset: Long, kcal: Int) =
        TreadmillSessionCalories("tapis", "Tapis roulant", session, t0.plus(Duration.ofDays(dayOffset)), kcal)

    private fun Map<Long, List<SessionRecord>>.kinds(session: Long) = get(session).orEmpty().map { it.kind }

    @Test
    fun firstTimeOnAnExercise_isNotARecord() {
        val records = detectSessionRecords(listOf(set("panca", 1, 0, 100.0, 5), set("panca", 1, 0, 102.5, 3)), emptyList())
        assertTrue("Non c'è nulla da superare", records.isEmpty())
    }

    @Test
    fun heavierLoad_isAMaxWeightRecord_withThePreviousBest() {
        val records = detectSessionRecords(
            listOf(
                set("panca", 1, 0, 100.0, 5),
                set("panca", 2, 2, 95.0, 8),
                set("panca", 2, 2, 102.5, 2),
            ),
            emptyList(),
        )
        val maxWeight = records.getValue(2).single { it.kind == SessionRecordKind.MAX_WEIGHT }
        assertEquals(102.5, maxWeight.value, 0.0)
        assertEquals(2, maxWeight.reps)
        assertEquals(100.0, maxWeight.previous, 0.0)
        assertEquals(5, maxWeight.previousReps)
        assertEquals("Panca", maxWeight.exerciseName)
    }

    @Test
    fun sameTopLoad_withMoreReps_isARecord_butAnEqualSetIsNot() {
        val records = detectSessionRecords(
            listOf(
                set("panca", 1, 0, 100.0, 5),
                set("panca", 2, 2, 100.0, 5),
                set("panca", 3, 4, 100.0, 6),
            ),
            emptyList(),
        )
        assertNull("Eguagliare non è battere", records[2])
        val record = records.getValue(3).first { it.kind == SessionRecordKind.MAX_WEIGHT }
        assertEquals(6, record.reps)
        assertEquals(5, record.previousReps)
    }

    @Test
    fun betterEstimatedOneRepMax_withALighterLoad_isARecordToo() {
        // 100 × 3 → 1RM 110; 90 × 10 → 1RM 120: carico più basso ma massimale stimato più alto.
        val records = detectSessionRecords(
            listOf(set("squat", 1, 0, 100.0, 3), set("squat", 2, 3, 90.0, 10)),
            emptyList(),
        )
        val record = records.getValue(2).single()
        assertEquals(SessionRecordKind.ESTIMATED_ONE_REP_MAX, record.kind)
        assertEquals(120.0, record.value, 1e-9)
        assertEquals(110.0, record.previous, 1e-9)
    }

    @Test
    fun recordsCompareWithTheBestEver_notWithTheLastSession() {
        val records = detectSessionRecords(
            listOf(
                set("stacco", 1, 0, 150.0, 3),
                set("stacco", 2, 2, 120.0, 5),
                set("stacco", 3, 4, 140.0, 5),
                set("stacco", 4, 6, 152.5, 3),
            ),
            emptyList(),
        )
        // 140 × 5 batte l'allenamento precedente (120 × 5) ma non il migliore (150 × 3, 1RM 165).
        assertEquals(setOf(4L), records.keys)
        assertEquals(listOf(SessionRecordKind.MAX_WEIGHT, SessionRecordKind.ESTIMATED_ONE_REP_MAX), records.kinds(4))
    }

    @Test
    fun onlyHighRepSets_haveNoEstimate_butStillCountForTheLoad() {
        val records = detectSessionRecords(
            listOf(set("curl", 1, 0, 20.0, 15), set("curl", 2, 2, 22.0, 15)),
            emptyList(),
        )
        assertEquals(listOf(SessionRecordKind.MAX_WEIGHT), records.kinds(2))
    }

    @Test
    fun treadmill_isARecord_whenItBurnsMoreCaloriesThanEverBefore() {
        val records = detectSessionRecords(
            emptyList(),
            listOf(treadmill(1, 0, 300), treadmill(2, 2, 280), treadmill(3, 4, 300), treadmill(4, 6, 320)),
        )
        assertEquals(setOf(4L), records.keys)
        val record = records.getValue(4).single()
        assertEquals(SessionRecordKind.TREADMILL_CALORIES, record.kind)
        assertEquals(320.0, record.value, 0.0)
        assertEquals(300.0, record.previous, 0.0)
    }

    @Test
    fun removingTheRecordSession_makesTheNextBestOneTheRecord() {
        val history = listOf(
            set("panca", 1, 0, 100.0, 5),
            set("panca", 2, 2, 110.0, 5),
            set("panca", 3, 4, 105.0, 5),
        )
        assertEquals(setOf(2L), detectSessionRecords(history, emptyList()).keys)
        // L'allenamento 2 era un errore (110 al posto di 100): senza di lui il record è il 3.
        val corrected = detectSessionRecords(history.filter { it.sessionId != 2L }, emptyList())
        assertEquals(setOf(3L), corrected.keys)
        assertEquals(100.0, corrected.getValue(3).first().previous, 0.0)
    }

    @Test
    fun recordsOfOneSession_areOrderedByExercise() {
        val records = detectSessionRecords(
            listOf(
                set("squat", 1, 0, 100.0, 5), set("panca", 1, 0, 80.0, 5),
                set("squat", 2, 2, 105.0, 5), set("panca", 2, 2, 82.5, 5),
            ),
            listOf(treadmill(1, 0, 200), treadmill(2, 2, 250)),
        )
        assertEquals(listOf("Panca", "Panca", "Squat", "Squat", "Tapis roulant"), records.getValue(2).map { it.exerciseName })
    }
}
