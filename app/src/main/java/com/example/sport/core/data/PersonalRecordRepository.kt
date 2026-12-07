package com.example.sport.core.data

import android.util.Log
import com.example.sport.core.data.calories.WorkoutCalorieCalculator
import com.example.sport.core.data.progress.TreadmillSessionCalories
import com.example.sport.core.data.progress.detectSessionRecords
import com.example.sport.core.database.dao.BodyProfileDao
import com.example.sport.core.database.dao.BodyWeightDao
import com.example.sport.core.database.dao.PersonalRecordDao
import com.example.sport.core.database.entity.AppMetadataEntity
import com.example.sport.core.database.relation.SessionRecordState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Record personali di ogni allenamento (`workout_sessions.has_personal_record` e
 * `personal_records`): i giorni gialli del calendario.
 *
 * Sono un dato derivato come le calorie: un allenamento salvato, corretto o eliminato cambia i
 * record di quelli successivi (togliere la sessione del massimale fa tornare record quella dopo),
 * e le calorie del tapis roulant cambiano con pesate e profilo. Per questo il ricalcolo riguarda
 * sempre tutto lo storico: lo avvia [CalorieRepository] a ogni suo ricalcolo, il primo avvio dopo
 * l'aggiornamento ([recalculateIfOutdated]) e ogni cambio delle regole ([RULES_VERSION]).
 * Anche dopo anni di allenamenti sono poche migliaia di serie: un passaggio costa millisecondi.
 */
@Singleton
class PersonalRecordRepository @Inject constructor(
    private val recordDao: PersonalRecordDao,
    private val bodyWeightDao: BodyWeightDao,
    private val bodyProfileDao: BodyProfileDao,
    private val clock: Clock,
) {
    private val calculator = WorkoutCalorieCalculator()

    /** Un ricalcolo alla volta: l'ultimo avviato legge i dati più recenti e scrive per ultimo. */
    private val mutex = Mutex()

    /**
     * Ricalcola i record di tutti gli allenamenti conclusi e riscrive solo quelli cambiati, in
     * un'unica transazione (il calendario non vede mai uno stato a metà).
     * @return numero di allenamenti riscritti.
     */
    suspend fun recalculateAll(): Int = mutex.withLock {
        val detected = detectSessionRecords(recordDao.getCompletedWeightedSets(), treadmillSessionCalories())
        val changed = recordDao.getRecordStates().mapNotNull { stored ->
            val records = detected[stored.id].orEmpty()
            SessionRecordState(id = stored.id, hasPersonalRecord = records.isNotEmpty(), personalRecords = records)
                .takeIf { it != stored }
        }
        if (changed.isNotEmpty()) recordDao.updateRecordStates(changed)
        recordDao.upsertMetadata(AppMetadataEntity(AppMetadataEntity.KEY_PERSONAL_RECORDS_VERSION, RULES_VERSION.toString()))
        changed.size
    }

    /**
     * Calcola i record se non sono mai stati calcolati con le regole attuali: dopo l'aggiornamento
     * dallo schema v6 (la migrazione lascia tutti gli allenamenti senza record) o dopo un cambio
     * di [RULES_VERSION].
     */
    suspend fun recalculateIfOutdated() {
        val stored = recordDao.getMetadata(AppMetadataEntity.KEY_PERSONAL_RECORDS_VERSION)?.toIntOrNull() ?: 0
        if (stored < RULES_VERSION) recalculateAll()
    }

    /** All'avvio dell'app, in background: completa i record senza rallentare l'apertura. */
    fun recalculateIfOutdatedInBackground(scope: CoroutineScope): Job = scope.launch {
        try {
            recalculateIfOutdated()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.e(TAG, "Calcolo dei record personali non riuscito", error)
        }
    }

    /**
     * Calorie del tapis roulant per esercizio e allenamento, stimate come nelle sue statistiche.
     * Senza pesate non c'è stima, quindi nemmeno record di calorie.
     */
    private suspend fun treadmillSessionCalories(): List<TreadmillSessionCalories> {
        val rows = recordDao.getTreadmillCalorieSetRows()
        if (rows.isEmpty()) return emptyList()
        val weights = bodyWeightDao.getAll()
        if (weights.isEmpty()) return emptyList()
        val profile = bodyProfileDao.get()
        return rows.groupBy { it.set.exerciseId }.flatMap { (exerciseId, exerciseRows) ->
            val name = exerciseRows.last().set.name
            estimateExerciseSessions(exerciseRows, weights, profile, clock.zone, calculator).mapNotNull { session ->
                session.kcal?.let { kcal -> TreadmillSessionCalories(exerciseId, name, session.sessionId, session.performedAt, kcal) }
            }
        }
    }

    companion object {
        private const val TAG = "PersonalRecordRepository"

        /** Da incrementare quando cambiano le regole dei record: al prossimo avvio si ricalcolano. */
        const val RULES_VERSION = 1
    }
}
