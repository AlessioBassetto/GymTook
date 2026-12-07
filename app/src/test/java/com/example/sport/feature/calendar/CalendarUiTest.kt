package com.example.sport.feature.calendar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.sport.core.data.calendar.ActivityCalendar
import com.example.sport.core.data.calendar.CalendarDay
import com.example.sport.core.data.calendar.CalendarSession
import com.example.sport.core.data.calendar.buildActivityCalendar
import com.example.sport.core.data.calendar.yearGrid
import com.example.sport.core.designsystem.component.LocalInlineDialogs
import com.example.sport.core.designsystem.theme.SportTheme
import com.example.sport.core.model.SessionRecord
import com.example.sport.core.model.SessionRecordKind
import com.example.sport.core.model.WeightUnit
import com.example.sport.core.ui.format.LocalWeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Calendario della costanza: intestazione, selettore delle viste, zoom, tocco sui giorni e riepilogo (Robolectric). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CalendarUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** Lunedì 7 dicembre 2026: in questa settimana non ci si è ancora allenati. */
    private val today = LocalDate.of(2026, 12, 7)

    private val records = listOf(
        SessionRecord("barbell_bench_press", "Panca piana", SessionRecordKind.MAX_WEIGHT, 102.5, 5, 100.0, 5),
        SessionRecord("barbell_bench_press", "Panca piana", SessionRecordKind.ESTIMATED_ONE_REP_MAX, 102.5 * (1 + 5 / 30.0), null, 100.0 * (1 + 5 / 30.0)),
        SessionRecord("walking_treadmill", "Camminata in salita sul tapis roulant", SessionRecordKind.TREADMILL_CALORIES, 320.0, null, 300.0),
    )

    private fun session(id: Long, start: String, minutes: Long? = 65, calories: Int? = 300, records: List<SessionRecord> = emptyList()): CalendarSession {
        val startedAt = Instant.parse(start)
        return CalendarSession(id, "Push $id", startedAt, minutes?.let { startedAt.plus(Duration.ofMinutes(it)) }, calories, records)
    }

    private val calendar: ActivityCalendar = buildActivityCalendar(
        listOf(
            session(1, "2025-06-10T07:00:00Z"),
            session(2, "2026-12-01T07:00:00Z"),
            session(3, "2026-12-03T07:00:00Z", records = records),
        ),
        ZoneOffset.UTC,
        today,
    )

    private fun setContent(unit: WeightUnit = WeightUnit.KG, content: @Composable () -> Unit) = composeRule.setContent {
        CompositionLocalProvider(LocalInlineDialogs provides true, LocalWeightUnit provides unit) { SportTheme { content() } }
    }

    /** Tocca il pallino di [date] nella griglia del suo anno, con la stessa geometria del disegno. */
    private fun tapDay(date: LocalDate, zoomState: ActivityCalendarZoomState) {
        val grid = calendar.yearGrid(date.year)
        val node = composeRule.onNodeWithTag(calendarYearTag(date.year))
        val width = node.fetchSemanticsNode().size.width.toFloat()
        node.performTouchInput {
            val metrics = calendarMetrics(width)
            click(cellCenter(grid.weekOf(date), date.dayOfWeek.value - 1, zoomState, metrics))
        }
    }

    // ------------------------------------------------------------------ Intestazione

    @Test
    fun header_showsTheStreak_theLegend_andTheYearsFromTheMostRecent() {
        setContent { ZoomableActivityCalendar(calendar = calendar, onDayClick = {}) }

        composeRule.onNodeWithText("1 settimana di fila").assertIsDisplayed()
        composeRule.onNodeWithText("2 giorni di allenamento nella serie").assertIsDisplayed()
        composeRule.onNodeWithText("Allenati entro domenica per non interromperla.").assertIsDisplayed()
        listOf("Riposo", "Allenamento", "Record").forEach { composeRule.onNodeWithText(it).assertIsDisplayed() }
        composeRule.onNodeWithText("2 giorni di allenamento · 1 da record").assertIsDisplayed()
        composeRule.onNodeWithText("1 giorno di allenamento · 0 da record").assertIsDisplayed()

        val top2026 = composeRule.onNodeWithTag(calendarYearTag(2026)).fetchSemanticsNode().boundsInRoot.top
        val top2025 = composeRule.onNodeWithTag(calendarYearTag(2025)).fetchSemanticsNode().boundsInRoot.top
        assertTrue("Prima l'anno più recente", top2026 < top2025)
    }

    @Test
    fun withoutWorkouts_invitesToStartAStreak() {
        val empty = buildActivityCalendar(emptyList(), ZoneOffset.UTC, today)
        setContent { ZoomableActivityCalendar(calendar = empty, onDayClick = {}) }

        composeRule.onNodeWithText("Nessuna serie in corso").assertIsDisplayed()
        composeRule.onNodeWithText("0 giorni di allenamento · 0 da record").assertIsDisplayed()
    }

    // ------------------------------------------------------------------ Viste e zoom

    @Test
    fun viewSelector_switchesBetweenTheWholeYearAndTheDetail_centredOnToday() {
        val zoomState = ActivityCalendarZoomState()
        setContent { ZoomableActivityCalendar(calendar = calendar, onDayClick = {}, zoomState = zoomState) }
        composeRule.onNodeWithText("Vista anno").assertIsSelected()

        composeRule.onNodeWithText("Vista dettaglio").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Vista dettaglio").assertIsSelected()
        composeRule.onNodeWithText("Vista anno").assertIsNotSelected()
        val width = composeRule.onNodeWithTag(calendarYearTag(2026)).fetchSemanticsNode().size.width.toFloat()
        val metrics = with(composeRule.density) { calendarMetrics(width) }
        assertEquals(metrics.detailZoom, zoomState.zoom, 0.01f)
        // La colonna di oggi è al centro della parte visibile della griglia.
        val todayWeek = calendar.yearGrid(2026).todayWeek
        val todayCenter = (todayWeek + 0.5f) * zoomState.pitch(metrics) - zoomState.offset(metrics)
        assertEquals(metrics.gridViewportPx / 2f, todayCenter, 1f)

        composeRule.onNodeWithText("Vista anno").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Vista anno").assertIsSelected()
        assertEquals(1f, zoomState.zoom, 0.01f)
        assertEquals(0f, zoomState.offset(metrics), 0.5f)
    }

    @Test
    fun pinchingWithTwoFingers_zoomsIn_upToTheMaximum() {
        val zoomState = ActivityCalendarZoomState()
        setContent { ZoomableActivityCalendar(calendar = calendar, onDayClick = {}, zoomState = zoomState) }

        composeRule.onNodeWithTag(calendarYearTag(2026)).performTouchInput {
            pinch(
                start0 = Offset(centerX - 20f, centerY), end0 = Offset(centerX - 300f, centerY),
                start1 = Offset(centerX + 20f, centerY), end1 = Offset(centerX + 300f, centerY),
            )
        }
        composeRule.waitForIdle()

        assertTrue("Le dita che si allontanano ingrandiscono: ${zoomState.zoom}", zoomState.zoom > 2f)
        composeRule.onNodeWithText("Vista dettaglio").assertIsSelected()

        repeat(3) {
            composeRule.onNodeWithTag(calendarYearTag(2026)).performTouchInput {
                pinch(
                    start0 = Offset(centerX - 10f, centerY), end0 = Offset(centerX - 400f, centerY),
                    start1 = Offset(centerX + 10f, centerY), end1 = Offset(centerX + 400f, centerY),
                )
            }
        }
        composeRule.waitForIdle()
        val width = composeRule.onNodeWithTag(calendarYearTag(2026)).fetchSemanticsNode().size.width.toFloat()
        val metrics = with(composeRule.density) { calendarMetrics(width) }
        assertEquals("Lo zoom si ferma alle celle più grandi", metrics.maxZoom, zoomState.zoom, 0.001f)
    }

    @Test
    fun zoomState_keepsThePointUnderTheFingers_andClampsTheScroll() {
        val metrics = CalendarMetrics(
            // Come calendarMetrics: nella vista anno le 54 settimane riempiono la larghezza.
            widthPx = 1000f, sidePaddingPx = 40f, labelColumnPx = 50f, fitPitchPx = 870f / 54f,
            maxZoom = 6f, detailZoom = 4f, dayNumberMinPitchPx = 60f, allWeekdaysMinPitchPx = 40f,
        )
        val state = ActivityCalendarZoomState()
        state.zoomBy(2f, focusX = 300f, metrics)
        assertEquals(2f, state.zoom, 0f)
        // Prima del pizzico sotto le dita c'era la settimana 300 / passo; dopo è ancora lì.
        assertEquals(300f / metrics.fitPitchPx, (state.offset(metrics) + 300f) / state.pitch(metrics), 0.001f)
        assertTrue(!state.isDetail(metrics))

        assertEquals("Trascinare a destra torna verso gennaio", 100f, state.panBy(100f, metrics), 0.001f)
        assertEquals(200f, state.offset(metrics), 0.001f)
        assertEquals("Oltre l'inizio non si va", 200f, state.panBy(1000f, metrics), 0.001f)
        assertEquals(0f, state.offset(metrics), 0f)
        state.panBy(-1_000_000f, metrics)
        assertEquals("Né oltre l'ultima settimana", metrics.maxOffset(state.pitch(metrics)), state.offset(metrics), 0.001f)

        state.zoomBy(100f, focusX = 0f, metrics)
        assertEquals(metrics.maxZoom, state.zoom, 0f)
        assertTrue(state.isDetail(metrics))
        state.zoomBy(0.001f, focusX = 0f, metrics)
        assertEquals("Mai più piccolo della vista anno", 1f, state.zoom, 0f)
        assertEquals(0f, state.offset(metrics), 0f)
    }

    // ------------------------------------------------------------------ Tocco sui giorni

    @Test
    fun tappingADot_reportsItsDate_inTheYearView_andInTheDetail() {
        val zoomState = ActivityCalendarZoomState()
        val taps = mutableListOf<LocalDate>()
        setContent { ZoomableActivityCalendar(calendar = calendar, onDayClick = { taps += it }, zoomState = zoomState) }

        tapDay(LocalDate.of(2026, 12, 3), zoomState)
        tapDay(LocalDate.of(2025, 6, 10), zoomState)
        composeRule.onNodeWithText("Vista dettaglio").performClick()
        composeRule.waitForIdle()
        tapDay(LocalDate.of(2026, 12, 1), zoomState)

        assertEquals(listOf(LocalDate.of(2026, 12, 3), LocalDate.of(2025, 6, 10), LocalDate.of(2026, 12, 1)), taps)
    }

    @Test
    fun calendarScreen_opensTheSheetOfTheSelectedDay() {
        val opened = mutableListOf<Long>()
        val selected = calendar.days.getValue(LocalDate.of(2026, 12, 3))
        setContent {
            CalendarContent(
                state = CalendarUiState(calendar = calendar, selectedDay = selected),
                onDayClick = {},
                onDismissDay = {},
                onOpenSession = { opened += it },
            )
        }

        composeRule.onNodeWithText("Calendario").assertIsDisplayed()
        composeRule.onNodeWithText("Giorno da record").assertIsDisplayed()
        composeRule.onNodeWithText("Apri allenamento").performClick()
        assertEquals(listOf(3L), opened)
    }

    @Test
    fun calendarScreen_whileLoading_showsOnlyTheHeader() {
        setContent { CalendarContent(state = CalendarUiState(), onDayClick = {}, onDismissDay = {}, onOpenSession = {}) }
        composeRule.onNodeWithText("Calendario").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Vista anno").fetchSemanticsNodes().size)
    }

    // ------------------------------------------------------------------ Riepilogo del giorno

    @Test
    fun recordDay_listsEveryRecord_withThePreviousBest() {
        val opened = mutableListOf<Long>()
        val day = calendar.days.getValue(LocalDate.of(2026, 12, 3))
        setContent { CalendarDayContent(day, ZoneOffset.UTC, onOpenSession = { opened += it }) }

        composeRule.onNodeWithText("Giovedì 3 dicembre 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Giorno da record").assertIsDisplayed()
        composeRule.onNodeWithText("Push 3").assertIsDisplayed()
        composeRule.onNodeWithText("07:00 – 08:05").assertIsDisplayed()
        composeRule.onNodeWithText("1 h 5 min").assertIsDisplayed()
        composeRule.onNodeWithText("300 kcal").assertIsDisplayed()
        composeRule.onNodeWithText("3 record personali battuti").assertIsDisplayed()
        assertEquals(2, composeRule.onAllNodesWithText("Panca piana").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Carico massimo 102,5 kg × 5 (prima 100 kg × 5)").assertIsDisplayed()
        composeRule.onNodeWithText("1RM stimato 119,6 kg (prima 116,7 kg)").assertIsDisplayed()
        composeRule.onNodeWithText("Camminata in salita sul tapis roulant").assertIsDisplayed()
        composeRule.onNodeWithText("Calorie bruciate 320 kcal (prima 300 kcal)").assertIsDisplayed()

        composeRule.onNodeWithText("Apri allenamento").performClick()
        assertEquals(listOf(3L), opened)
    }

    @Test
    fun recordDay_inPounds() {
        val day = calendar.days.getValue(LocalDate.of(2026, 12, 3))
        setContent(unit = WeightUnit.LB) { CalendarDayContent(day, ZoneOffset.UTC, onOpenSession = {}) }
        composeRule.onNodeWithText("Carico massimo 226 lb × 5 (prima 220,5 lb × 5)").assertIsDisplayed()
    }

    @Test
    fun workoutDay_withoutRecordsOrCalories() {
        val day = CalendarDay(
            LocalDate.of(2026, 12, 1),
            listOf(session(7, "2026-12-01T18:30:00Z", minutes = null, calories = null)),
        )
        setContent { CalendarDayContent(day, ZoneOffset.UTC, onOpenSession = {}) }

        composeRule.onNodeWithText("Martedì 1 dicembre 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Giorno di allenamento").assertIsDisplayed()
        composeRule.onNodeWithText("18:30").assertIsDisplayed()
        composeRule.onNodeWithText("—").assertIsDisplayed()
        composeRule.onNodeWithText("Non stimate").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("record", substring = true).fetchSemanticsNodes().size)
    }
}
