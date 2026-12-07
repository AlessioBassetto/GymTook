package com.example.sport.feature.calendar

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sport.R
import com.example.sport.core.data.calendar.ActivityCalendar
import com.example.sport.core.data.calendar.CellState
import com.example.sport.core.data.calendar.ConsistencyStreak
import com.example.sport.core.data.calendar.DayActivity
import com.example.sport.core.data.calendar.YearGrid
import com.example.sport.core.data.calendar.yearGrid
import com.example.sport.core.designsystem.theme.SportDimens
import com.example.sport.core.ui.format.Formatters
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Colori del calendario: dark mode nativa ad alto contrasto, con i tre stati ben distinti anche a
 * colpo d'occhio sulla vista dell'anno intero.
 */
object ActivityCalendarColors {
    /** Giorno di riposo (nessun allenamento registrato). */
    val Rest = Color(0xFF2C2C2E)

    /** Giorno di allenamento. */
    val Workout = Color(0xFF0A84FF)

    /** Giorno con almeno un record personale. */
    val Record = Color(0xFFFFD60A)

    /** Giorno ancora da vivere: appena visibile sul fondo. */
    val Future = Color(0xFF1A1A1C)

    val RestText = Color(0xFF8E8E93)
    val WorkoutText = Color(0xFFFFFFFF)
    val RecordText = Color(0xFF1C1C1E)
    val FutureText = Color(0xFF48484A)
    val Label = Color(0xFF8E8E93)
    val TodayRing = Color(0xFFFFFFFF)
    val Streak = Color(0xFFFF9F0A)
}

/** Colore del pallino di uno stato del giorno. */
fun DayActivity.color(): Color = when (this) {
    DayActivity.REST -> ActivityCalendarColors.Rest
    DayActivity.WORKOUT -> ActivityCalendarColors.Workout
    DayActivity.RECORD -> ActivityCalendarColors.Record
}

/**
 * Zoom e scorrimento orizzontale del calendario, condivisi da tutti gli anni (le colonne delle
 * settimane restano allineate da un anno all'altro).
 *
 * [zoom] è il moltiplicatore della cella rispetto alla vista anno: 1 = le 54 settimane entrano
 * nella larghezza dello schermo. Sopravvive alla rotazione e alla ricreazione dell'activity.
 */
@Stable
class ActivityCalendarZoomState(initialZoom: Float = 1f, initialOffsetPx: Float = 0f) {
    var zoom by mutableFloatStateOf(initialZoom)
        private set

    /** Scorrimento orizzontale in pixel dalla prima settimana. */
    var offsetPx by mutableFloatStateOf(initialOffsetPx)
        private set

    private var animation: Job? = null

    internal fun pitch(metrics: CalendarMetrics): Float = metrics.fitPitchPx * zoom.coerceIn(1f, metrics.maxZoom)

    internal fun offset(metrics: CalendarMetrics): Float = offsetPx.coerceIn(0f, metrics.maxOffset(pitch(metrics)))

    /** Vista dettaglio: le celle sono abbastanza grandi da mostrare il numero del giorno. */
    internal fun isDetail(metrics: CalendarMetrics): Boolean = pitch(metrics) >= metrics.dayNumberMinPitchPx

    /** Pizzico con due dita: il punto sotto le dita ([focusX], dall'inizio della griglia) resta fermo. */
    internal fun zoomBy(factor: Float, focusX: Float, metrics: CalendarMetrics) {
        animation?.cancel()
        val oldPitch = pitch(metrics)
        val anchor = offset(metrics) + focusX
        zoom = (zoom * factor).coerceIn(1f, metrics.maxZoom)
        val newPitch = pitch(metrics)
        offsetPx = (anchor * newPitch / oldPitch - focusX).coerceIn(0f, metrics.maxOffset(newPitch))
    }

    /** Trascinamento orizzontale; restituisce quanto è stato consumato (stesso segno di [delta]). */
    internal fun panBy(delta: Float, metrics: CalendarMetrics): Float {
        val before = offset(metrics)
        offsetPx = (before - delta).coerceIn(0f, metrics.maxOffset(pitch(metrics)))
        return before - offsetPx
    }

    /** Passaggio animato a una vista (selettore Vista anno / Vista dettaglio). */
    internal fun animateTo(targetZoom: Float, targetWeekCenter: Int?, metrics: CalendarMetrics, launch: (suspend () -> Unit) -> Job) {
        animation?.cancel()
        val startZoom = zoom.coerceIn(1f, metrics.maxZoom)
        val endZoom = targetZoom.coerceIn(1f, metrics.maxZoom)
        val startOffset = offset(metrics)
        val endPitch = metrics.fitPitchPx * endZoom
        val endOffset = targetWeekCenter
            ?.let { ((it + 0.5f) * endPitch - metrics.gridViewportPx / 2f).coerceIn(0f, metrics.maxOffset(endPitch)) }
            ?: 0f
        animation = launch {
            animate(0f, 1f, animationSpec = tween(durationMillis = 380)) { fraction, _ ->
                zoom = startZoom + (endZoom - startZoom) * fraction
                offsetPx = startOffset + (endOffset - startOffset) * fraction
            }
        }
    }

    companion object {
        val Saver = listSaver<ActivityCalendarZoomState, Float>(
            save = { listOf(it.zoom, it.offsetPx) },
            restore = { ActivityCalendarZoomState(it[0], it[1]) },
        )
    }
}

@Composable
fun rememberActivityCalendarZoomState(): ActivityCalendarZoomState =
    rememberSaveable(saver = ActivityCalendarZoomState.Saver) { ActivityCalendarZoomState() }

/** Misure in pixel che dipendono solo dalla larghezza disponibile e dalla densità. */
@Stable
internal class CalendarMetrics(
    val widthPx: Float,
    val sidePaddingPx: Float,
    val labelColumnPx: Float,
    val fitPitchPx: Float,
    val maxZoom: Float,
    val detailZoom: Float,
    val dayNumberMinPitchPx: Float,
    val allWeekdaysMinPitchPx: Float,
) {
    /** Bordo sinistro della griglia: margine dello schermo + colonna delle iniziali dei giorni. */
    val gridStartPx: Float get() = sidePaddingPx + labelColumnPx

    /** Larghezza visibile della griglia (fino al bordo destro dello schermo). */
    val gridViewportPx: Float get() = widthPx - gridStartPx

    /** Scorrimento massimo: l'ultima settimana si ferma al margine destro. */
    fun maxOffset(pitch: Float): Float = max(0f, YearGrid.MAX_WEEKS * pitch + sidePaddingPx - gridViewportPx)
}

/** Misure della griglia per una larghezza di [widthPx]: nella vista anno le 54 settimane entrano tutte. */
internal fun Density.calendarMetrics(widthPx: Float): CalendarMetrics {
    val side = SportDimens.ScreenPadding.toPx()
    val labels = LABEL_COLUMN.toPx()
    val fit = (widthPx - side * 2 - labels) / YearGrid.MAX_WEEKS
    return CalendarMetrics(
        widthPx = widthPx,
        sidePaddingPx = side,
        labelColumnPx = labels,
        fitPitchPx = fit,
        maxZoom = max(1f, MAX_PITCH.toPx() / fit),
        detailZoom = max(1f, DETAIL_PITCH.toPx() / fit),
        dayNumberMinPitchPx = DAY_NUMBER_MIN_PITCH.toPx(),
        allWeekdaysMinPitchPx = ALL_WEEKDAYS_MIN_PITCH.toPx(),
    )
}

/**
 * Centro del pallino di una cella (colonna [week], riga [day]) dentro la griglia di un anno, con
 * lo zoom e lo scorrimento attuali (stessa geometria del disegno e del tocco: la usano i test).
 */
internal fun Density.cellCenter(week: Int, day: Int, zoomState: ActivityCalendarZoomState, metrics: CalendarMetrics): Offset {
    val pitch = zoomState.pitch(metrics)
    return Offset(
        x = metrics.gridStartPx + week * pitch - zoomState.offset(metrics) + pitch / 2f,
        y = monthRowHeightPx(pitch) + day * pitch + pitch / 2f,
    )
}

/** Tag della griglia di un anno (test). */
internal fun calendarYearTag(year: Int): String = "calendar_year_$year"

/**
 * Calendario della costanza stile heatmap annuale: anni dal più recente, una colonna di sette
 * pallini (lunedì → domenica) per ogni settimana, mesi in alto allineati alle colonne.
 *
 * - **Pizzico con due dita** (o selettore Vista anno / Vista dettaglio): dalla panoramica di più
 *   anni in una schermata alle celle grandi con il numero del giorno e il cerchio su oggi.
 * - **Un dito**: in verticale si scorrono gli anni, in orizzontale le settimane.
 * - **Tocco** su un giorno: [onDayClick] con la data (il chiamante apre il riepilogo dei giorni con
 *   allenamenti).
 *
 * La griglia è disegnata su Canvas (centinaia di pallini per anno): durante lo zoom cambiano solo
 * layout e disegno, senza ricomporre le celle.
 */
@Composable
fun ZoomableActivityCalendar(
    calendar: ActivityCalendar,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    zoomState: ActivityCalendarZoomState = rememberActivityCalendarZoomState(),
) {
    val grids = remember(calendar) { calendar.years.map { calendar.yearGrid(it) } }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val monthNames = stringArrayResource(R.array.calendar_months).toList()
    val weekdayInitials = remember { DayOfWeek.entries.map(Formatters::dayOfWeekInitial) }
    val texts = remember(textMeasurer, monthNames, weekdayInitials) { CalendarTextCache(textMeasurer, monthNames, weekdayInitials) }

    BoxWithConstraints(modifier) {
        val metrics = remember(constraints.maxWidth, density) { density.calendarMetrics(constraints.maxWidth.toFloat()) }
        val currentMetrics by rememberUpdatedState(metrics)
        val panState = rememberScrollableState { delta -> zoomState.panBy(delta, currentMetrics) }
        val listState = rememberLazyListState()
        val todayGrid = grids.firstOrNull { it.year == calendar.today.year }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .pinchToZoom(zoomState, metrics)
                .scrollable(panState, Orientation.Horizontal),
            contentPadding = PaddingValues(bottom = SportDimens.SpacingXl),
        ) {
            item(key = "header") {
                CalendarHeader(
                    streak = calendar.streak,
                    isDetail = zoomState.isDetail(metrics),
                    onSelectYearView = {
                        zoomState.animateTo(1f, targetWeekCenter = null, metrics) { block -> scope.launch { block() } }
                    },
                    onSelectDetailView = {
                        zoomState.animateTo(metrics.detailZoom, targetWeekCenter = todayGrid?.todayWeek, metrics) { block ->
                            scope.launch { block() }
                        }
                    },
                )
            }
            items(grids, key = { it.year }) { grid ->
                YearSection(
                    grid = grid,
                    workoutDays = calendar.summaryOf(grid.year).workoutDays,
                    recordDays = calendar.summaryOf(grid.year).recordDays,
                    zoomState = zoomState,
                    metrics = metrics,
                    texts = texts,
                    onDayClick = onDayClick,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------- Intestazione

@Composable
private fun CalendarHeader(
    streak: ConsistencyStreak,
    isDetail: Boolean,
    onSelectYearView: () -> Unit,
    onSelectDetailView: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = SportDimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(SportDimens.SpacingM),
    ) {
        StreakCard(streak)
        CalendarLegend()
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = !isDetail,
                onClick = onSelectYearView,
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.heightIn(min = SportDimens.TouchTargetMin),
            ) { Text(stringResource(R.string.calendar_view_year)) }
            SegmentedButton(
                selected = isDetail,
                onClick = onSelectDetailView,
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.heightIn(min = SportDimens.TouchTargetMin),
            ) { Text(stringResource(R.string.calendar_view_detail)) }
        }
        Text(
            stringResource(R.string.calendar_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Serie di costanza: fiamma con le settimane di fila e i giorni di allenamento che contiene. */
@Composable
private fun StreakCard(streak: ConsistencyStreak) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(SportDimens.SpacingL),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SportDimens.SpacingM),
        ) {
            Icon(
                Icons.Filled.LocalFireDepartment,
                contentDescription = null,
                tint = if (streak.weeks > 0) ActivityCalendarColors.Streak else ActivityCalendarColors.Rest,
                modifier = Modifier.size(40.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SportDimens.SpacingXs)) {
                if (streak.weeks > 0) {
                    Text(
                        pluralStringResource(R.plurals.calendar_streak_weeks, streak.weeks, streak.weeks),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        pluralStringResource(R.plurals.calendar_streak_days, streak.activeDays, streak.activeDays),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!streak.includesCurrentWeek) {
                        Text(
                            stringResource(R.string.calendar_streak_keep_going),
                            style = MaterialTheme.typography.bodySmall,
                            color = ActivityCalendarColors.Streak,
                        )
                    }
                } else {
                    Text(stringResource(R.string.calendar_streak_empty_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.calendar_streak_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Legenda dei tre stati. */
@Composable
private fun CalendarLegend() {
    Row(horizontalArrangement = Arrangement.spacedBy(SportDimens.SpacingL), verticalAlignment = Alignment.CenterVertically) {
        LegendItem(ActivityCalendarColors.Rest, stringResource(R.string.calendar_legend_rest))
        LegendItem(ActivityCalendarColors.Workout, stringResource(R.string.calendar_legend_workout))
        LegendItem(ActivityCalendarColors.Record, stringResource(R.string.calendar_legend_record))
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SportDimens.SpacingS)) {
        Box(Modifier.size(12.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

// ---------------------------------------------------------------------------------------- Anno

@Composable
private fun YearSection(
    grid: YearGrid,
    workoutDays: Int,
    recordDays: Int,
    zoomState: ActivityCalendarZoomState,
    metrics: CalendarMetrics,
    texts: CalendarTextCache,
    onDayClick: (LocalDate) -> Unit,
) {
    val workoutText = pluralStringResource(R.plurals.calendar_workout_days, workoutDays, workoutDays)
    val recordText = pluralStringResource(R.plurals.calendar_record_days, recordDays, recordDays)
    val description = stringResource(R.string.calendar_year_description, grid.year, workoutText, recordText)
    Column(Modifier.fillMaxWidth().padding(top = SportDimens.SpacingL)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SportDimens.ScreenPadding)
                .semantics(mergeDescendants = true) { contentDescription = description },
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                grid.year.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.calendar_year_summary, workoutText, recordText),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        YearHeatmap(grid, zoomState, metrics, texts, onDayClick)
    }
}

/** Griglia di un anno: altezza calcolata in layout e pallini disegnati, letti dallo zoom corrente. */
@Composable
private fun YearHeatmap(
    grid: YearGrid,
    zoomState: ActivityCalendarZoomState,
    metrics: CalendarMetrics,
    texts: CalendarTextCache,
    onDayClick: (LocalDate) -> Unit,
) {
    val currentOnDayClick by rememberUpdatedState(onDayClick)
    Spacer(
        Modifier
            .fillMaxWidth()
            .testTag(calendarYearTag(grid.year))
            .layout { measurable, constraints ->
                val height = yearHeightPx(zoomState.pitch(metrics)).roundToInt()
                val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                layout(placeable.width, height) { placeable.place(0, 0) }
            }
            .pointerInput(grid, metrics) {
                detectTapGestures { position ->
                    val pitch = zoomState.pitch(metrics)
                    val x = position.x - metrics.gridStartPx
                    val y = position.y - monthRowHeightPx(pitch)
                    if (x < 0f || y < 0f) return@detectTapGestures
                    val week = floor((x + zoomState.offset(metrics)) / pitch).toInt()
                    val day = floor(y / pitch).toInt()
                    grid.dateAt(week, day)?.let(currentOnDayClick)
                }
            }
            .drawBehind { drawYear(grid, zoomState, metrics, texts) },
    )
}

// ---------------------------------------------------------------------------------------- Disegno

/** Altezza della riga dei mesi: segue la dimensione del testo, che segue lo zoom. */
private fun Density.monthRowHeightPx(pitch: Float): Float = monthFontPx(pitch) * 1.8f

private fun Density.monthFontPx(pitch: Float): Float = (pitch * 0.9f).coerceIn(9.sp.toPx(), 13.sp.toPx())

private fun Density.weekdayFontPx(pitch: Float): Float = (pitch * 0.42f).coerceIn(7.sp.toPx(), 12.sp.toPx())

private fun Density.dayNumberFontPx(pitch: Float): Float = (pitch * 0.36f).coerceIn(9.sp.toPx(), 15.sp.toPx())

private fun Density.yearHeightPx(pitch: Float): Float = monthRowHeightPx(pitch) + pitch * YearGrid.DAYS_PER_WEEK + 4.dp.toPx()

private fun DrawScope.drawYear(
    grid: YearGrid,
    zoomState: ActivityCalendarZoomState,
    metrics: CalendarMetrics,
    texts: CalendarTextCache,
) {
    val pitch = zoomState.pitch(metrics)
    val offset = zoomState.offset(metrics)
    val gridStart = metrics.gridStartPx
    val gridTop = monthRowHeightPx(pitch)
    val radius = pitch * CELL_FILL / 2f
    val showNumbers = pitch >= metrics.dayNumberMinPitchPx

    // Iniziali dei giorni (colonna fissa): tutte se c'è spazio, altrimenti lunedì, mercoledì e venerdì.
    val weekdayFont = weekdayFontPx(pitch).roundToInt()
    val allWeekdays = pitch >= metrics.allWeekdaysMinPitchPx
    for (day in 0 until YearGrid.DAYS_PER_WEEK) {
        if (!allWeekdays && day % 2 != 0) continue
        if (day > 4 && !allWeekdays) continue
        val layout = texts.weekday(this, day, weekdayFont)
        drawText(
            layout,
            color = ActivityCalendarColors.Label,
            topLeft = Offset(metrics.sidePaddingPx, gridTop + day * pitch + (pitch - layout.size.height) / 2f),
        )
    }

    clipRect(left = gridStart, top = 0f, right = size.width, bottom = size.height) {
        // Mesi, allineati alla colonna che contiene il giorno 1. Ingrandendo, il mese la cui prima
        // colonna è già uscita a sinistra resta agganciato al bordo finché le sue settimane sono
        // visibili, e il mese successivo lo spinge fuori (le colonne non restano mai senza mese).
        val monthFont = monthFontPx(pitch).roundToInt()
        val inset = (pitch - radius * 2f) / 2f
        val labelGap = 6.dp.toPx()
        for (month in 0 until 12) {
            val columnX = gridStart + grid.monthStartWeeks[month] * pitch - offset + inset
            if (columnX > size.width) break
            val layout = texts.month(this, month, monthFont)
            val nextColumnX = if (month < 11) gridStart + grid.monthStartWeeks[month + 1] * pitch - offset + inset else Float.MAX_VALUE
            val x = min(max(columnX, gridStart + inset), nextColumnX - layout.size.width - labelGap)
            if (x + layout.size.width < gridStart) continue
            drawText(layout, color = ActivityCalendarColors.Label, topLeft = Offset(x, (gridTop - layout.size.height) / 2f))
        }

        // Solo le colonne visibili.
        val firstWeek = max(0, floor(offset / pitch).toInt())
        val lastWeek = min(grid.weekCount - 1, ceil((offset + metrics.gridViewportPx) / pitch).toInt())
        val numberFont = dayNumberFontPx(pitch).roundToInt()
        val ringWidth = if (showNumbers) 2.dp.toPx() else 1.dp.toPx()
        for (week in firstWeek..lastWeek) {
            val centerX = gridStart + week * pitch - offset + pitch / 2f
            for (day in 0 until YearGrid.DAYS_PER_WEEK) {
                val state = grid.stateAt(week, day)
                if (state == CellState.OUTSIDE) continue
                val center = Offset(centerX, gridTop + day * pitch + pitch / 2f)
                drawCircle(color = state.fillColor(), radius = radius, center = center)
                val isToday = week == grid.todayWeek && day == grid.todayDay
                if (isToday) {
                    drawCircle(
                        color = ActivityCalendarColors.TodayRing,
                        radius = radius + ringWidth * 1.5f,
                        center = center,
                        style = Stroke(width = ringWidth),
                    )
                }
                if (showNumbers) {
                    val layout = texts.dayNumber(this, grid.dayOfMonthAt(week, day), numberFont, bold = isToday)
                    drawText(
                        layout,
                        color = state.textColor(),
                        topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f),
                    )
                }
            }
        }
    }
}

private fun CellState.fillColor(): Color = when (this) {
    CellState.REST, CellState.OUTSIDE -> ActivityCalendarColors.Rest
    CellState.WORKOUT -> ActivityCalendarColors.Workout
    CellState.RECORD -> ActivityCalendarColors.Record
    CellState.FUTURE -> ActivityCalendarColors.Future
}

private fun CellState.textColor(): Color = when (this) {
    CellState.REST, CellState.OUTSIDE -> ActivityCalendarColors.RestText
    CellState.WORKOUT -> ActivityCalendarColors.WorkoutText
    CellState.RECORD -> ActivityCalendarColors.RecordText
    CellState.FUTURE -> ActivityCalendarColors.FutureText
}

/**
 * Testi misurati una volta per dimensione (in pixel interi): numeri dei giorni, mesi e iniziali.
 * Durante lo zoom le dimensioni cambiano a scatti di un pixel, quindi bastano poche misure.
 */
private class CalendarTextCache(
    private val measurer: TextMeasurer,
    private val monthNames: List<String>,
    private val weekdayInitials: List<String>,
) {
    private val numbers = HashMap<Int, Array<TextLayoutResult>>()
    private val boldNumbers = HashMap<Int, Array<TextLayoutResult>>()
    private val months = HashMap<Int, Array<TextLayoutResult>>()
    private val weekdays = HashMap<Int, Array<TextLayoutResult>>()

    fun dayNumber(density: Density, dayOfMonth: Int, fontPx: Int, bold: Boolean): TextLayoutResult {
        val cache = if (bold) boldNumbers else numbers
        val weight = if (bold) FontWeight.Bold else FontWeight.Medium
        return cache.measured(density, fontPx, weight, MAX_DAY_OF_MONTH) { (it + 1).toString() }[dayOfMonth - 1]
    }

    fun month(density: Density, month: Int, fontPx: Int): TextLayoutResult =
        months.measured(density, fontPx, FontWeight.Medium, monthNames.size) { monthNames[it] }[month]

    fun weekday(density: Density, day: Int, fontPx: Int): TextLayoutResult =
        weekdays.measured(density, fontPx, FontWeight.Medium, weekdayInitials.size) { weekdayInitials[it] }[day]

    private fun HashMap<Int, Array<TextLayoutResult>>.measured(
        density: Density,
        fontPx: Int,
        weight: FontWeight,
        count: Int,
        text: (Int) -> String,
    ): Array<TextLayoutResult> {
        get(fontPx)?.let { return it }
        if (size >= MAX_CACHED_SIZES) clear()
        val style = TextStyle(fontSize = with(density) { fontPx.toSp() }, fontWeight = weight)
        return Array(count) { index -> measurer.measure(text(index), style, density = density) }.also { put(fontPx, it) }
    }

    private companion object {
        const val MAX_DAY_OF_MONTH = 31
        const val MAX_CACHED_SIZES = 16
    }
}

// ---------------------------------------------------------------------------------------- Gesti

/**
 * Pizzico con due dita: zoom attorno al punto tra le dita. I tocchi con un dito passano intatti
 * (scorrimento verticale della lista e orizzontale delle settimane); con due dita gli spostamenti
 * vengono consumati prima che la lista li veda, così lo zoom non fa scorrere.
 */
private fun Modifier.pinchToZoom(state: ActivityCalendarZoomState, metrics: CalendarMetrics): Modifier =
    pointerInput(state, metrics) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    val zoomChange = event.calculateZoom()
                    if (zoomChange != 1f) {
                        val focusX = event.calculateCentroid(useCurrent = true).x - metrics.gridStartPx
                        state.zoomBy(zoomChange, focusX.coerceAtLeast(0f), metrics)
                    }
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }

/** Diametro del pallino rispetto al passo della griglia: il resto è lo spazio tra i pallini. */
private const val CELL_FILL = 0.8f

/** Colonna delle iniziali dei giorni a sinistra della griglia. */
private val LABEL_COLUMN = 18.dp

/** Passo della vista dettaglio (selettore) e massimo raggiungibile con il pizzico. */
private val DETAIL_PITCH = 40.dp
private val MAX_PITCH = 56.dp

/** Da qui in su le celle mostrano il numero del giorno. */
private val DAY_NUMBER_MIN_PITCH = 22.dp

/** Da qui in su si leggono le iniziali di tutti e sette i giorni. */
private val ALL_WEEKDAYS_MIN_PITCH = 14.dp
