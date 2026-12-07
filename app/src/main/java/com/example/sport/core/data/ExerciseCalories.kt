package com.example.sport.core.data

import com.example.sport.core.data.calories.BodyMetrics
import com.example.sport.core.data.calories.CalorieExercise
import com.example.sport.core.data.calories.CalorieSession
import com.example.sport.core.data.calories.CalorieSet
import com.example.sport.core.data.calories.WorkoutCalorieCalculator
import com.example.sport.core.database.entity.BodyProfileEntity
import com.example.sport.core.database.entity.BodyWeightEntryEntity
import com.example.sport.core.database.relation.CalorieSetRow
import com.example.sport.core.database.relation.ExerciseCalorieSetRow
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * Pezzi del calcolo calorico condivisi da CalorieRepository (stime degli allenamenti, statistiche
 * del tapis roulant) e PersonalRecordRepository (record di calorie del tapis): stesse regole,
 * quindi gli stessi numeri in ogni schermata.
 */

/** Calorie di un esercizio in un allenamento (statistiche e record del tapis roulant). */
data class ExerciseSessionCalories(
    val sessionId: Long,
    val performedAt: Instant,
    /** Stima in kcal; null se non c'è ancora nessuna pesata. */
    val kcal: Int?,
    /** Tempo effettivo dell'esercizio, in secondi. */
    val activeSeconds: Int,
)

/** Peso, altezza, età nel giorno dell'allenamento e sesso: gli ingredienti del metabolismo. */
internal fun bodyMetrics(weightKg: Double, profile: BodyProfileEntity?, date: LocalDate) = BodyMetrics(
    weightKg = weightKg,
    heightCm = profile?.heightCm?.toDouble(),
    ageYears = profile?.birthYear?.let { (date.year - it).coerceIn(CalorieRepository.MIN_AGE_YEARS, CalorieRepository.MAX_AGE_YEARS) },
    sex = profile?.sex,
)

internal fun CalorieSetRow.toCalorieSet() = CalorieSet(
    exercise = CalorieExercise(
        id = exerciseId,
        name = name,
        nameEn = nameEn,
        equipment = equipment,
        primaryMuscle = primaryMuscle,
        trackingType = trackingType,
        category = category,
        mechanic = mechanic,
        force = force,
        isUnilateral = isUnilateral,
    ),
    setType = setType,
    weightKg = weightKg,
    reps = reps,
    durationSeconds = durationSeconds,
    distanceMeters = distanceMeters,
    rpe = rpe,
    rir = rir,
    plannedRestSeconds = restSeconds,
    inclinePercent = inclinePercent,
    speedKmh = speedKmh,
)

/**
 * Calorie bruciate in un solo esercizio, allenamento per allenamento, dal più vecchio. Contano solo
 * le sue serie e il loro tempo effettivo (niente recupero né altri esercizi della stessa sessione),
 * con il peso corporeo del giorno e il profilo. Senza nessuna pesata le calorie sono null.
 *
 * @param rows serie di un solo esercizio, di uno o più allenamenti.
 * @param weights pesate in ordine cronologico.
 */
internal fun estimateExerciseSessions(
    rows: List<ExerciseCalorieSetRow>,
    weights: List<BodyWeightEntryEntity>,
    profile: BodyProfileEntity?,
    zone: ZoneId,
    calculator: WorkoutCalorieCalculator,
): List<ExerciseSessionCalories> =
    rows.groupBy { it.set.sessionId }.map { (sessionId, sessionRows) ->
        val startedAt = sessionRows.first().startedAt
        val date = startedAt.atZone(zone).toLocalDate()
        val sets = sessionRows.map { it.set.toCalorieSet() }
        val body = CalorieRepository.bodyWeightFor(date, weights)?.let { weight -> bodyMetrics(weight, profile, date) }
        // Solo il tempo dell'esercizio: la stima non aggiunge recuperi né transizioni.
        val activeSeconds = sets.sumOf { it.durationSeconds ?: 0 }
        val estimate = body?.let {
            calculator.estimate(it, CalorieSession(elapsed = Duration.ofSeconds(activeSeconds.toLong()), sets = sets))
        }
        ExerciseSessionCalories(
            sessionId = sessionId,
            performedAt = startedAt,
            kcal = estimate?.totalKcal,
            activeSeconds = estimate?.activeSeconds?.toInt() ?: activeSeconds,
        )
    }.sortedBy { it.performedAt }
