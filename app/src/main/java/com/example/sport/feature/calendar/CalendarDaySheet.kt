package com.example.sport.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sport.R
import com.example.sport.core.data.calendar.CalendarDay
import com.example.sport.core.data.calendar.CalendarSession
import com.example.sport.core.data.calendar.DayActivity
import com.example.sport.core.designsystem.component.LocalInlineDialogs
import com.example.sport.core.designsystem.component.SecondaryActionButton
import com.example.sport.core.designsystem.theme.SportDimens
import com.example.sport.core.model.SessionRecord
import com.example.sport.core.model.SessionRecordKind
import com.example.sport.core.model.WeightUnit
import com.example.sport.core.ui.format.Formatters
import com.example.sport.core.ui.format.LocalWeightUnit
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Riepilogo di un giorno blu o giallo: per ogni allenamento nome della scheda, orari, durata e
 * calorie; nei giorni da record anche l'elenco esatto dei record battuti, con il valore precedente.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarDaySheet(
    day: CalendarDay,
    zone: ZoneId,
    onDismiss: () -> Unit,
    onOpenSession: (Long) -> Unit,
) {
    if (LocalInlineDialogs.current) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.extraLarge) {
                CalendarDayContent(day, zone, onOpenSession)
            }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            CalendarDayContent(day, zone, onOpenSession)
        }
    }
}

@Composable
internal fun CalendarDayContent(day: CalendarDay, zone: ZoneId, onOpenSession: (Long) -> Unit) {
    val unit = LocalWeightUnit.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = SportDimens.ScreenPadding, end = SportDimens.ScreenPadding, bottom = SportDimens.SpacingXl),
        verticalArrangement = Arrangement.spacedBy(SportDimens.SpacingL),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SportDimens.SpacingM)) {
            Box(Modifier.size(16.dp).background(day.activity.color(), CircleShape))
            Column {
                Text(
                    stringResource(R.string.calendar_day_title, Formatters.longDate(day.date), day.date.year),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(
                        if (day.activity == DayActivity.RECORD) R.string.calendar_day_record else R.string.calendar_day_workout,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (day.activity == DayActivity.RECORD) ActivityCalendarColors.Record else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        day.sessions.forEach { session -> SessionSummaryCard(session, zone, unit, onOpenSession) }
    }
}

@Composable
private fun SessionSummaryCard(session: CalendarSession, zone: ZoneId, unit: WeightUnit, onOpenSession: (Long) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(SportDimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(SportDimens.SpacingM),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(SportDimens.SpacingXs)) {
                Text(session.title, style = MaterialTheme.typography.titleMedium)
                val start = Formatters.time(session.startedAt.atZone(zone).toLocalTime())
                val end = session.endedAt?.let { Formatters.time(it.atZone(zone).toLocalTime()) }
                Text(
                    if (end != null) stringResource(R.string.calendar_session_time, start, end) else start,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(SportDimens.SpacingXl)) {
                SessionStat(
                    label = stringResource(R.string.calendar_session_duration),
                    value = session.duration?.let(Formatters::durationHuman) ?: "—",
                )
                SessionStat(
                    label = stringResource(R.string.calendar_session_calories),
                    value = session.caloriesBurned?.let(Formatters::kcal) ?: stringResource(R.string.calendar_session_calories_unknown),
                )
            }
            if (session.records.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SportDimens.SpacingS)) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ActivityCalendarColors.Record)
                    Text(
                        pluralStringResource(R.plurals.calendar_records_title, session.records.size, session.records.size),
                        style = MaterialTheme.typography.titleSmall,
                        color = ActivityCalendarColors.Record,
                    )
                }
                session.records.forEach { record -> RecordRow(record, unit) }
            }
            SecondaryActionButton(
                text = stringResource(R.string.calendar_open_session),
                onClick = { onOpenSession(session.id) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SessionStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun RecordRow(record: SessionRecord, unit: WeightUnit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(record.exerciseName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Text(
            recordDescription(record, unit),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "Carico massimo 100 kg × 5 (prima 97,5 kg × 5)", "1RM stimato 116,7 kg (prima 113,8 kg)"… */
@Composable
internal fun recordDescription(record: SessionRecord, unit: WeightUnit): String = when (record.kind) {
    SessionRecordKind.MAX_WEIGHT -> stringResource(
        R.string.calendar_record_max_weight,
        record.reps?.let { Formatters.setLabel(record.value, it, unit) } ?: Formatters.weightKg(record.value, unit),
        record.previousReps?.let { Formatters.setLabel(record.previous, it, unit) } ?: Formatters.weightKg(record.previous, unit),
    )
    SessionRecordKind.ESTIMATED_ONE_REP_MAX -> stringResource(
        R.string.calendar_record_one_rep_max,
        Formatters.estimateKg(record.value, unit),
        Formatters.estimateKg(record.previous, unit),
    )
    SessionRecordKind.TREADMILL_CALORIES -> stringResource(
        R.string.calendar_record_treadmill,
        Formatters.kcal(record.value.roundToInt()),
        Formatters.kcal(record.previous.roundToInt()),
    )
}
