package com.example.sport.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.sport.core.database.entity.AppMetadataEntity
import com.example.sport.core.database.entity.WorkoutSessionEntity
import com.example.sport.core.database.relation.CompletedSetRow
import com.example.sport.core.database.relation.ExerciseCalorieSetRow
import com.example.sport.core.database.relation.SessionRecordState

/**
 * Letture e scritture dei record personali di ogni allenamento (giorni gialli del calendario).
 * I record sono un dato derivato salvato nella riga dell'allenamento: queste query alimentano il
 * ricalcolo su tutto lo storico e la scrittura del risultato.
 */
@Dao
interface PersonalRecordDao {

    /** Le stesse serie dei record della schermata Progressi (carico × ripetizioni, niente riscaldamento). */
    @Query(COMPLETED_WEIGHTED_SETS_SQL)
    suspend fun getCompletedWeightedSets(): List<CompletedSetRow>

    /**
     * Serie completate del tapis roulant (esercizi INCLINE_TIME) negli allenamenti conclusi, con
     * l'inizio dell'allenamento: le calorie di ogni sessione si stimano come nelle sue statistiche.
     */
    @Query(
        """
        SELECT se.session_id AS session_id, se.position AS exercise_position, se.rest_seconds AS rest_seconds,
               e.id AS exercise_id, e.name AS name, e.name_en AS name_en, e.equipment AS equipment,
               e.primary_muscle AS primary_muscle, e.tracking_type AS tracking_type, e.category AS category,
               e.mechanic AS mechanic, e.force AS force, e.is_unilateral AS is_unilateral,
               es.set_index AS set_index, es.set_type AS set_type, es.weight_kg AS weight_kg, es.reps AS reps,
               es.rpe AS rpe, es.rir AS rir, es.duration_seconds AS duration_seconds,
               es.distance_meters AS distance_meters, es.incline_percent AS incline_percent,
               es.speed_kmh AS speed_kmh, ws.started_at AS started_at
        FROM exercise_sets es
        INNER JOIN session_exercises se ON se.id = es.session_exercise_id
        INNER JOIN workout_sessions ws ON ws.id = se.session_id
        INNER JOIN exercises e ON e.id = se.exercise_id
        WHERE ws.status = 'COMPLETED' AND e.tracking_type = 'INCLINE_TIME'
          AND es.is_completed = 1
          AND (COALESCE(es.reps, 0) > 0 OR COALESCE(es.duration_seconds, 0) > 0 OR COALESCE(es.distance_meters, 0) > 0)
        ORDER BY ws.started_at, se.session_id, se.position, es.set_index
        """,
    )
    suspend fun getTreadmillCalorieSetRows(): List<ExerciseCalorieSetRow>

    /** Record attualmente salvati di ogni allenamento concluso. */
    @Query("SELECT id, has_personal_record, personal_records FROM workout_sessions WHERE status = 'COMPLETED'")
    suspend fun getRecordStates(): List<SessionRecordState>

    /** Riscrive i record degli allenamenti indicati (solo le due colonne), in un'unica transazione. */
    @Update(entity = WorkoutSessionEntity::class)
    suspend fun updateRecordStates(states: List<SessionRecordState>)

    @Query("SELECT `value` FROM app_metadata WHERE `key` = :key")
    suspend fun getMetadata(key: String): String?

    @Upsert
    suspend fun upsertMetadata(entry: AppMetadataEntity)
}
