package com.example.sport.core.model

import kotlinx.serialization.Serializable

/** Tipo di record personale battuto in un allenamento (giorno giallo del calendario). */
@Serializable
enum class SessionRecordKind {
    /**
     * Carico massimo sollevato in una serie: più chili di sempre, oppure lo stesso carico massimo
     * con più ripetizioni (più volume a parità di carico).
     */
    MAX_WEIGHT,

    /** Massimale stimato (Epley, serie fino a 12 ripetizioni) più alto di sempre. */
    ESTIMATED_ONE_REP_MAX,

    /** Tapis roulant: più calorie bruciate di sempre in un singolo allenamento. */
    TREADMILL_CALORIES,
}

/**
 * Record personale battuto in un allenamento, confrontato con tutto lo storico precedente.
 * Una lista di record è salvata come JSON nella riga dell'allenamento: si legge e si riscrive
 * sempre intera, quando lo storico cambia.
 *
 * @property value chilogrammi per [SessionRecordKind.MAX_WEIGHT] e
 *   [SessionRecordKind.ESTIMATED_ONE_REP_MAX], kcal per [SessionRecordKind.TREADMILL_CALORIES].
 * @property reps ripetizioni della serie da record (solo [SessionRecordKind.MAX_WEIGHT]).
 * @property previous miglior valore prima di questo allenamento, nella stessa unità di [value].
 * @property previousReps ripetizioni della serie migliore precedente (solo [SessionRecordKind.MAX_WEIGHT]).
 */
@Serializable
data class SessionRecord(
    val exerciseId: String,
    val exerciseName: String,
    val kind: SessionRecordKind,
    val value: Double,
    val reps: Int? = null,
    val previous: Double,
    val previousReps: Int? = null,
)
