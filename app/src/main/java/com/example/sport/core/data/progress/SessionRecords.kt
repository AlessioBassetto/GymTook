package com.example.sport.core.data.progress

import com.example.sport.core.database.relation.CompletedSetRow
import com.example.sport.core.model.SessionRecord
import com.example.sport.core.model.SessionRecordKind
import java.time.Instant
import kotlin.math.abs

/*
 * Record personali battuti allenamento per allenamento (giorni gialli del calendario): funzioni
 * pure, senza database, così le regole sono verificabili con semplici test JVM.
 */

/** Calorie bruciate dal tapis roulant in un allenamento: la base dei record di calorie. */
data class TreadmillSessionCalories(
    val exerciseId: String,
    val exerciseName: String,
    val sessionId: Long,
    val performedAt: Instant,
    val kcal: Int,
)

/** Tolleranza per i confronti tra pesi in virgola mobile (102,5 kg contro 102,5 kg). */
private const val WEIGHT_EPSILON = 1e-9

/**
 * Record battuti in ogni allenamento, confrontandolo con tutti gli allenamenti precedenti dello
 * stesso esercizio (in ordine di inizio):
 * - esercizi con pesi ([weightedSets], solo serie allenanti "peso × ripetizioni"): carico massimo
 *   superato, oppure stesso carico massimo con più ripetizioni (più volume a parità di carico), e
 *   massimale stimato (Epley) superato;
 * - tapis roulant ([treadmillSessions]): più calorie del miglior allenamento precedente.
 *
 * La prima volta che si fa un esercizio non è un record (non c'è nulla da superare) e un valore
 * soltanto eguagliato non lo è. Ricalcolare dopo un'eliminazione o una correzione restituisce
 * i record come se il dato tolto non fosse mai esistito.
 *
 * @return id dell'allenamento → record battuti, solo per gli allenamenti con almeno un record.
 */
fun detectSessionRecords(
    weightedSets: List<CompletedSetRow>,
    treadmillSessions: List<TreadmillSessionCalories>,
): Map<Long, List<SessionRecord>> {
    val found = mutableMapOf<Long, MutableList<SessionRecord>>()
    fun add(sessionId: Long, record: SessionRecord) {
        found.getOrPut(sessionId) { mutableListOf() }.add(record)
    }

    weightedSets.groupBy { it.exerciseId }.forEach { (exerciseId, exerciseSets) ->
        val sessions = exerciseSets.groupBy { it.sessionId }.values
            .sortedWith(compareBy<List<CompletedSetRow>>({ it.first().performedAt }, { it.first().sessionId }))
        var bestSet: CompletedSetRow? = null
        var bestEstimate: Double? = null
        sessions.forEach { sessionSets ->
            val sessionId = sessionSets.first().sessionId
            val top = sessionSets.reduce { best, set -> if (set.beats(best)) set else best }
            val previousTop = bestSet
            if (previousTop == null) {
                bestSet = top
            } else if (top.beats(previousTop)) {
                add(
                    sessionId,
                    SessionRecord(
                        exerciseId = exerciseId,
                        exerciseName = top.exerciseName,
                        kind = SessionRecordKind.MAX_WEIGHT,
                        value = top.weightKg,
                        reps = top.reps,
                        previous = previousTop.weightKg,
                        previousReps = previousTop.reps,
                    ),
                )
                bestSet = top
            }

            val estimate = sessionSets.mapNotNull { estimateOneRepMax(it.weightKg, it.reps) }.maxOrNull() ?: return@forEach
            val previousEstimate = bestEstimate
            if (previousEstimate == null) {
                bestEstimate = estimate
            } else if (estimate > previousEstimate + WEIGHT_EPSILON) {
                add(
                    sessionId,
                    SessionRecord(
                        exerciseId = exerciseId,
                        exerciseName = top.exerciseName,
                        kind = SessionRecordKind.ESTIMATED_ONE_REP_MAX,
                        value = estimate,
                        previous = previousEstimate,
                    ),
                )
                bestEstimate = estimate
            }
        }
    }

    treadmillSessions.groupBy { it.exerciseId }.forEach { (exerciseId, sessions) ->
        var best: Int? = null
        sessions.sortedWith(compareBy({ it.performedAt }, { it.sessionId })).forEach { session ->
            val previous = best
            if (previous == null) {
                best = session.kcal
            } else if (session.kcal > previous) {
                add(
                    session.sessionId,
                    SessionRecord(
                        exerciseId = exerciseId,
                        exerciseName = session.exerciseName,
                        kind = SessionRecordKind.TREADMILL_CALORIES,
                        value = session.kcal.toDouble(),
                        previous = previous.toDouble(),
                    ),
                )
                best = session.kcal
            }
        }
    }

    // Ordine stabile nel riepilogo: per esercizio (alfabetico), poi carico, massimale, calorie.
    return found.mapValues { (_, records) ->
        records.sortedWith(compareBy({ it.exerciseName.lowercase() }, { it.exerciseId }, { it.kind.ordinal }))
    }
}

/** Serie migliore: più chili, o a parità di chili più ripetizioni. */
private fun CompletedSetRow.beats(other: CompletedSetRow): Boolean =
    weightKg > other.weightKg + WEIGHT_EPSILON || (abs(weightKg - other.weightKg) <= WEIGHT_EPSILON && reps > other.reps)
