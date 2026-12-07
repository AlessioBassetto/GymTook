package com.example.sport.feature.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sport.R
import com.example.sport.core.designsystem.component.ScreenHeader
import java.time.LocalDate

/**
 * Sezione Calendario: serie di costanza, legenda e heatmap annuale zoomabile; il tocco su un giorno
 * con allenamenti apre il riepilogo, da cui si arriva al dettaglio dell'allenamento (anche per
 * eliminarlo: il calendario si aggiorna da solo).
 */
@Composable
fun CalendarScreen(
    onOpenSession: (Long) -> Unit,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CalendarContent(
        state = state,
        onDayClick = viewModel::selectDay,
        onDismissDay = viewModel::dismissDay,
        onOpenSession = onOpenSession,
    )
}

@Composable
internal fun CalendarContent(
    state: CalendarUiState,
    onDayClick: (LocalDate) -> Unit,
    onDismissDay: () -> Unit,
    onOpenSession: (Long) -> Unit,
    zoomState: ActivityCalendarZoomState = rememberActivityCalendarZoomState(),
) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.calendar_title),
            subtitle = stringResource(R.string.calendar_subtitle),
        )
        val calendar = state.calendar
        Box(Modifier.fillMaxSize()) {
            if (calendar == null) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.Center))
            } else {
                ZoomableActivityCalendar(
                    calendar = calendar,
                    onDayClick = onDayClick,
                    modifier = Modifier.fillMaxSize(),
                    zoomState = zoomState,
                )
                state.selectedDay?.let { day ->
                    CalendarDaySheet(day = day, zone = calendar.zone, onDismiss = onDismissDay, onOpenSession = onOpenSession)
                }
            }
        }
    }
}
