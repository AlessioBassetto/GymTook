package com.example.sport.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sport.core.data.ActivityCalendarRepository
import com.example.sport.core.data.calendar.ActivityCalendar
import com.example.sport.core.data.calendar.CalendarDay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

data class CalendarUiState(
    /** Null finché il primo calcolo non è pronto. */
    val calendar: ActivityCalendar? = null,
    /** Giorno aperto nel riepilogo (bottom sheet), null se chiuso. */
    val selectedDay: CalendarDay? = null,
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    repository: ActivityCalendarRepository,
) : ViewModel() {

    private val selectedDate = MutableStateFlow<LocalDate?>(null)

    val state: StateFlow<CalendarUiState> = combine(repository.observeCalendar(), selectedDate) { calendar, date ->
        CalendarUiState(calendar = calendar, selectedDay = date?.let { calendar.days[it] })
    }
        .onEach { state ->
            // Il giorno aperto non ha più allenamenti (eliminati dal dettaglio): il riepilogo si chiude
            // e non si riapre da solo se in quel giorno ne viene registrato un altro.
            if (state.selectedDay == null && selectedDate.value != null) selectedDate.value = null
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())

    /** Tocco su un giorno: solo i giorni blu o gialli (con allenamenti) aprono il riepilogo. */
    fun selectDay(date: LocalDate) {
        if (state.value.calendar?.days?.containsKey(date) == true) selectedDate.value = date
    }

    fun dismissDay() {
        selectedDate.value = null
    }
}
