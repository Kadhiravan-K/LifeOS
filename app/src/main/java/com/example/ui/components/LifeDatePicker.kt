package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.RecurrenceType
import com.example.domain.recurrence.DateTriggerRecurrenceConfig
import com.example.domain.recurrence.RecurrenceEngine
import com.example.utils.DateUtils
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

val RangeIndicatorRoleKey = SemanticsPropertyKey<String>("RangeIndicatorRole")
var SemanticsPropertyReceiver.rangeIndicatorRole by RangeIndicatorRoleKey

internal fun resolveYearBounds(
    minDateIso: String? = null,
    maxDateIso: String? = null,
    vararg referencedDatesIso: String?
): Pair<Int, Int> {
    val currentYear = LocalDate.now().year
    val referencedYears = referencedDatesIso
        .mapNotNull { iso -> iso?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it).year }.getOrNull() } }
    val explicitMinYear = minDateIso?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it).year }.getOrNull() }
    val explicitMaxYear = maxDateIso?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it).year }.getOrNull() }

    val defaultMin = minOf(currentYear - 10, referencedYears.minOrNull() ?: currentYear)
    val defaultMax = maxOf(currentYear + 25, referencedYears.maxOrNull() ?: currentYear)

    val finalMin = explicitMinYear?.let { minOf(it, referencedYears.minOrNull() ?: it) } ?: defaultMin
    val finalMax = explicitMaxYear?.let { maxOf(it, referencedYears.maxOrNull() ?: it) } ?: defaultMax
    return finalMin to maxOf(finalMin, finalMax)
}

internal fun shiftIsoDateToYearClamped(
    dateIso: String,
    targetYear: Int,
    minDateIso: String? = null,
    maxDateIso: String? = null
): String {
    val parsed = runCatching { LocalDate.parse(dateIso) }.getOrElse { LocalDate.now() }
    val targetYm = YearMonth.of(targetYear, parsed.monthValue)
    val clampedDay = minOf(parsed.dayOfMonth, targetYm.lengthOfMonth())
    var shifted = LocalDate.of(targetYear, parsed.monthValue, clampedDay)

    val parsedMin = minDateIso?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val parsedMax = maxDateIso?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    if (parsedMin != null && shifted.isBefore(parsedMin)) shifted = parsedMin
    if (parsedMax != null && shifted.isAfter(parsedMax)) shifted = parsedMax
    return shifted.format(DateTimeFormatter.ISO_LOCAL_DATE)
}

/**
 * Vertical Month Scrolling Calendar Composable with top-level Year Selector (supporting leap years and
 * configurable year bounds), dotted-circle intermediate range indicators, and distinct start/end boundaries.
 */
@Composable
fun VerticalMonthCalendar(
    selectedDateIso: String? = null,
    rangeStartIso: String? = null,
    rangeEndIso: String? = null,
    minDateIso: String? = null,
    maxDateIso: String? = null,
    onYearChanged: ((Int) -> Unit)? = null,
    onDateClicked: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val normalizedRange = remember(rangeStartIso, rangeEndIso) {
        if (!rangeStartIso.isNullOrBlank() && !rangeEndIso.isNullOrBlank()) {
            RecurrenceEngine.normalizeDateRange(rangeStartIso, rangeEndIso)
        } else null
    }
    val effectiveRangeStart = normalizedRange?.first ?: rangeStartIso
    val effectiveRangeEnd = normalizedRange?.second ?: rangeEndIso

    val baseDate = remember(selectedDateIso, effectiveRangeStart) {
        val iso = selectedDateIso ?: effectiveRangeStart
        if (!iso.isNullOrBlank()) {
            runCatching { LocalDate.parse(iso) }.getOrDefault(today)
        } else today
    }

    val (minYear, maxYear) = remember(minDateIso, maxDateIso, selectedDateIso, effectiveRangeStart, effectiveRangeEnd) {
        resolveYearBounds(minDateIso, maxDateIso, selectedDateIso, effectiveRangeStart, effectiveRangeEnd)
    }
    val startYearMonth = remember(minYear) { YearMonth.of(minYear, 1) }
    val endYearMonth = remember(maxYear) { YearMonth.of(maxYear, 12) }
    val totalMonths = remember(startYearMonth, endYearMonth) {
        ChronoUnit.MONTHS.between(startYearMonth, endYearMonth).toInt() + 1
    }
    val monthsList = remember(startYearMonth, totalMonths) {
        (0 until totalMonths).map { startYearMonth.plusMonths(it.toLong()) }
    }

    val initialIndex = remember(baseDate, startYearMonth, totalMonths) {
        val targetYm = YearMonth.from(baseDate)
        ChronoUnit.MONTHS.between(startYearMonth, targetYm).toInt().coerceIn(0, totalMonths - 1)
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    var displayedYear by remember(baseDate) { mutableIntStateOf(baseDate.year.coerceIn(minYear, maxYear)) }
    var showYearMenu by remember { mutableStateOf(false) }

    // Keep displayedYear in sync when user scrolls naturally across December -> January
    LaunchedEffect(listState, monthsList) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .map { idx -> monthsList.getOrNull(idx)?.year }
            .distinctUntilChanged()
            .collect { visibleYear ->
                if (visibleYear != null && visibleYear != displayedYear) {
                    displayedYear = visibleYear
                }
            }
    }

    // Scroll to externally updated selectedDate or rangeStart
    LaunchedEffect(selectedDateIso, effectiveRangeStart, totalMonths) {
        val targetIso = selectedDateIso ?: effectiveRangeStart
        if (!targetIso.isNullOrBlank()) {
            val date = runCatching { LocalDate.parse(targetIso) }.getOrNull()
            if (date != null) {
                val ym = YearMonth.from(date)
                val diff = ChronoUnit.MONTHS.between(startYearMonth, ym).toInt()
                if (diff in 0 until totalMonths) {
                    displayedYear = date.year.coerceIn(minYear, maxYear)
                    listState.scrollToItem(diff)
                }
            }
        }
    }

    var pendingScrollYear by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(pendingScrollYear) {
        val targetYear = pendingScrollYear ?: return@LaunchedEffect
        val currentMonth = monthsList.getOrNull(listState.firstVisibleItemIndex)?.monthValue ?: baseDate.monthValue
        val targetYm = YearMonth.of(targetYear.coerceIn(minYear, maxYear), currentMonth)
        val idx = ChronoUnit.MONTHS.between(startYearMonth, targetYm).toInt().coerceIn(0, totalMonths - 1)
        listState.scrollToItem(idx)
        pendingScrollYear = null
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Year Selector Bar at top of Calendar
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("date_picker_year_selector")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        val nextY = (displayedYear - 1).coerceAtLeast(minYear)
                        if (nextY != displayedYear) {
                            displayedYear = nextY
                            pendingScrollYear = nextY
                            onYearChanged?.invoke(nextY)
                        }
                    },
                    enabled = displayedYear > minYear,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("date_picker_prev_year_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Previous year"
                    )
                }

                Box {
                    Surface(
                        onClick = { showYearMenu = true },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.testTag("date_picker_year_dropdown_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = displayedYear.toString(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select year",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showYearMenu,
                        onDismissRequest = { showYearMenu = false },
                        modifier = Modifier.heightIn(max = 280.dp)
                    ) {
                        (minYear..maxYear).forEach { yearOption ->
                            val isCurr = yearOption == displayedYear
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (java.time.Year.isLeap(yearOption.toLong())) {
                                            "$yearOption (Leap Year)"
                                        } else {
                                            yearOption.toString()
                                        },
                                        fontWeight = if (isCurr) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isCurr) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    showYearMenu = false
                                    displayedYear = yearOption
                                    pendingScrollYear = yearOption
                                    onYearChanged?.invoke(yearOption)
                                },
                                modifier = Modifier.testTag("date_picker_year_option_$yearOption")
                            )
                        }
                    }
                }

                IconButton(
                    onClick = {
                        val nextY = (displayedYear + 1).coerceAtMost(maxYear)
                        if (nextY != displayedYear) {
                            displayedYear = nextY
                            pendingScrollYear = nextY
                            onYearChanged?.invoke(nextY)
                        }
                    },
                    enabled = displayedYear < maxYear,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("date_picker_next_year_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Next year"
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .testTag("vertical_month_calendar_list")
        ) {
            itemsIndexed(monthsList, key = { _, ym -> "${ym.year}-${ym.monthValue}" }) { _, yearMonth ->
                MonthViewBlock(
                    yearMonth = yearMonth,
                    today = today,
                    selectedDateIso = selectedDateIso,
                    rangeStartIso = effectiveRangeStart,
                    rangeEndIso = effectiveRangeEnd,
                    minDateIso = minDateIso,
                    maxDateIso = maxDateIso,
                    onDateClicked = onDateClicked
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun MonthViewBlock(
    yearMonth: YearMonth,
    today: LocalDate,
    selectedDateIso: String?,
    rangeStartIso: String?,
    rangeEndIso: String?,
    minDateIso: String?,
    maxDateIso: String?,
    onDateClicked: (String) -> Unit
) {
    val monthTitle = remember(yearMonth) {
        val monthName = yearMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
        "$monthName ${yearMonth.year}"
    }

    val isSameDayRange = remember(rangeStartIso, rangeEndIso) {
        !rangeStartIso.isNullOrBlank() && !rangeEndIso.isNullOrBlank() && rangeStartIso == rangeEndIso
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Month Header
        Text(
            text = monthTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )

        // Day of Week Names Row (S, M, T, W, T, F, S)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            val daysOfWeek = listOf("S", "M", "T", "W", "T", "F", "S")
            daysOfWeek.forEach { dayName ->
                Text(
                    text = dayName,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Days Grid
        val firstDayOfMonth = yearMonth.atDay(1)
        val firstDayOfWeekVal = (firstDayOfMonth.dayOfWeek.value % 7) // Sunday = 0, Monday = 1...
        val daysInMonth = yearMonth.lengthOfMonth()
        val totalCells = firstDayOfWeekVal + daysInMonth
        val rows = (totalCells + 6) / 7

        val primaryColor = MaterialTheme.colorScheme.primary
        val secondaryColor = MaterialTheme.colorScheme.secondary
        val rangeTrackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)

        for (rowIndex in 0 until rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (colIndex in 0 until 7) {
                    val dayNum = rowIndex * 7 + colIndex - firstDayOfWeekVal + 1
                    if (dayNum in 1..daysInMonth) {
                        val currentDate = yearMonth.atDay(dayNum)
                        val dateIso = currentDate.format(DateTimeFormatter.ISO_LOCAL_DATE)

                        val isSelected = dateIso == selectedDateIso
                        val isRangeStart = dateIso == rangeStartIso
                        val isRangeEnd = dateIso == rangeEndIso && !isSameDayRange
                        val isToday = currentDate == today

                        val isInRange = remember(dateIso, rangeStartIso, rangeEndIso) {
                            if (!rangeStartIso.isNullOrBlank() && !rangeEndIso.isNullOrBlank()) {
                                dateIso > rangeStartIso && dateIso < rangeEndIso
                            } else false
                        }

                        val isEnabled = remember(dateIso, minDateIso, maxDateIso) {
                            val minOk = minDateIso?.takeIf { it.isNotBlank() }?.let { dateIso >= it } ?: true
                            val maxOk = maxDateIso?.takeIf { it.isNotBlank() }?.let { dateIso <= it } ?: true
                            minOk && maxOk
                        }

                        val indicatorRole = when {
                            isSameDayRange && isRangeStart -> "RANGE_SAME_DAY"
                            isRangeStart -> "RANGE_START"
                            isRangeEnd -> "RANGE_END"
                            isInRange -> "IN_RANGE_DOTTED"
                            isSelected -> "SELECTED"
                            else -> "UNSELECTED"
                        }

                        val accessibilityLabel = buildString {
                            append(dateIso)
                            when (indicatorRole) {
                                "RANGE_START" -> append(", range start")
                                "RANGE_END" -> append(", range end")
                                "RANGE_SAME_DAY" -> append(", selected single-day range")
                                "IN_RANGE_DOTTED" -> append(", in selected date range")
                                "SELECTED" -> append(", selected date")
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val cellShape = when {
                                isRangeEnd -> RoundedCornerShape(10.dp)
                                isSelected || isRangeStart || isInRange -> CircleShape
                                else -> RoundedCornerShape(8.dp)
                            }

                            val cellBackground = when {
                                isSelected || isRangeStart -> primaryColor
                                isRangeEnd -> secondaryColor
                                isInRange -> rangeTrackColor
                                else -> Color.Transparent
                            }

                            val cellTextColor = when {
                                isSelected || isRangeStart -> MaterialTheme.colorScheme.onPrimary
                                isRangeEnd -> MaterialTheme.colorScheme.onSecondary
                                !isEnabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                                isInRange -> MaterialTheme.colorScheme.onSurface
                                isToday -> primaryColor
                                else -> MaterialTheme.colorScheme.onSurface
                            }

                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(cellShape)
                                    .background(cellBackground)
                                    .then(
                                        when {
                                            isRangeEnd -> Modifier.border(2.dp, primaryColor, RoundedCornerShape(10.dp))
                                            isToday && !isSelected && !isRangeStart && !isInRange ->
                                                Modifier.border(1.dp, primaryColor, CircleShape)
                                            else -> Modifier
                                        }
                                    )
                                    .clickable(enabled = isEnabled) { onDateClicked(dateIso) }
                                    .semantics {
                                        rangeIndicatorRole = indicatorRole
                                        contentDescription = accessibilityLabel
                                    }
                                    .testTag("cal_day_$dateIso"),
                                contentAlignment = Alignment.Center
                            ) {
                                // Dotted circle indicator strictly between Start and End
                                if (isInRange) {
                                    Canvas(modifier = Modifier.matchParentSize()) {
                                        val strokeWidthPx = 1.8.dp.toPx()
                                        drawCircle(
                                            color = primaryColor,
                                            radius = (size.minDimension - strokeWidthPx) / 2f,
                                            style = Stroke(
                                                width = strokeWidthPx,
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.5f, 6.5f), 0f),
                                                cap = StrokeCap.Round
                                            )
                                        )
                                    }
                                }

                                Text(
                                    text = dayNum.toString(),
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected || isRangeStart || isRangeEnd || isInRange || isToday) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Normal
                                    },
                                    color = cellTextColor,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        // Empty padding cell
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * Reusable inline Recurrence Rule selector embedded directly inside standardized date trigger cards & dialogs.
 * Reuses [CustomRecurrenceDialog] for full custom interval / weekday / end-condition editing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InlineRecurrenceSelectorPanel(
    startDateIso: String,
    recurrenceConfig: DateTriggerRecurrenceConfig,
    onRecurrenceChanged: (DateTriggerRecurrenceConfig) -> Unit,
    minDateIso: String? = null,
    maxDateIso: String? = null,
    modifier: Modifier = Modifier
) {
    var showCustomDialog by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

    val draftTask = remember(startDateIso, recurrenceConfig) {
        RecurrenceEngine.toDraftTask(startDateIso, recurrenceConfig)
    }
    val previewSummary = remember(draftTask) {
        RecurrenceEngine.formatRecurrencePreview(draftTask)
    }
    val validation = remember(startDateIso, recurrenceConfig, minDateIso, maxDateIso) {
        RecurrenceEngine.validateConfig(startDateIso, recurrenceConfig, minDateIso, maxDateIso)
    }

    val weekdayPairs = listOf(
        DayOfWeek.MONDAY.name to "M",
        DayOfWeek.TUESDAY.name to "T",
        DayOfWeek.WEDNESDAY.name to "W",
        DayOfWeek.THURSDAY.name to "T",
        DayOfWeek.FRIDAY.name to "F",
        DayOfWeek.SATURDAY.name to "S",
        DayOfWeek.SUNDAY.name to "S"
    )

    val quickRules = listOf(
        RecurrenceType.NONE to "Does not repeat",
        RecurrenceType.DAILY to "Daily",
        RecurrenceType.WEEKLY to "Weekly",
        RecurrenceType.MONTHLY to "Monthly",
        RecurrenceType.YEARLY to "Yearly",
        RecurrenceType.CUSTOM to "Custom"
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(
            1.dp,
            if (validation.isValid) MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            else MaterialTheme.colorScheme.error
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("date_picker_recurrence_section")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Repeat,
                        contentDescription = "Recurrence Rule",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Repeat Rule",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                TextButton(
                    onClick = { showCustomDialog = true },
                    modifier = Modifier.testTag("recurrence_open_custom_dialog_btn")
                ) {
                    Text("Configure...", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                quickRules.forEach { (type, label) ->
                    val isSelected = when (type) {
                        RecurrenceType.CUSTOM -> recurrenceConfig.recurrenceType !in listOf(
                            RecurrenceType.NONE,
                            RecurrenceType.DAILY,
                            RecurrenceType.WEEKLY,
                            RecurrenceType.MONTHLY,
                            RecurrenceType.YEARLY
                        )
                        else -> recurrenceConfig.recurrenceType == type
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (type == RecurrenceType.CUSTOM) {
                                val nextConfig = if (recurrenceConfig.recurrenceType == RecurrenceType.NONE) {
                                    recurrenceConfig.copy(
                                        recurrenceType = RecurrenceType.CUSTOM,
                                        interval = recurrenceConfig.interval.coerceAtLeast(1),
                                        unit = "DAYS"
                                    )
                                } else {
                                    recurrenceConfig.copy(recurrenceType = RecurrenceType.CUSTOM)
                                }
                                onRecurrenceChanged(nextConfig)
                                showCustomDialog = true
                            } else {
                                val defaultDays = if (type == RecurrenceType.WEEKLY && recurrenceConfig.daysOfWeek.isEmpty()) {
                                    listOf(DateUtils.getDayOfWeek(startDateIso))
                                } else recurrenceConfig.daysOfWeek
                                onRecurrenceChanged(
                                    recurrenceConfig.copy(
                                        recurrenceType = type,
                                        interval = 1,
                                        daysOfWeek = defaultDays,
                                        unit = when (type) {
                                            RecurrenceType.DAILY -> "DAYS"
                                            RecurrenceType.WEEKLY -> "WEEKS"
                                            RecurrenceType.MONTHLY -> "MONTHS"
                                            RecurrenceType.YEARLY -> "YEARS"
                                            else -> recurrenceConfig.unit
                                        }
                                    )
                                )
                            }
                        },
                        label = { Text(label, fontSize = 11.sp) },
                        modifier = Modifier.testTag("recurrence_rule_chip_${type.name}")
                    )
                }
            }

            if (recurrenceConfig.recurrenceType != RecurrenceType.NONE) {
                Spacer(modifier = Modifier.height(6.dp))

                // Interval stepper row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Interval:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            if (recurrenceConfig.interval > 1) {
                                onRecurrenceChanged(recurrenceConfig.copy(interval = recurrenceConfig.interval - 1))
                            }
                        },
                        enabled = recurrenceConfig.interval > 1,
                        label = { Text("-", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("recurrence_interval_dec_btn")
                    )
                    Text(
                        text = recurrenceConfig.interval.toString(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("recurrence_interval_value")
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            if (recurrenceConfig.interval < 999) {
                                val promotedType = when (recurrenceConfig.recurrenceType) {
                                    RecurrenceType.DAILY -> RecurrenceType.EVERY_N_DAYS
                                    RecurrenceType.WEEKLY -> RecurrenceType.EVERY_N_WEEKS
                                    RecurrenceType.MONTHLY -> RecurrenceType.EVERY_N_MONTHS
                                    RecurrenceType.YEARLY -> RecurrenceType.EVERY_N_YEARS
                                    else -> recurrenceConfig.recurrenceType
                                }
                                onRecurrenceChanged(
                                    recurrenceConfig.copy(
                                        recurrenceType = promotedType,
                                        interval = recurrenceConfig.interval + 1
                                    )
                                )
                            }
                        },
                        label = { Text("+", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("recurrence_interval_inc_btn")
                    )
                }

                // Weekday selection when weekly/selected_weekdays/custom-weeks
                val showsWeekdays = recurrenceConfig.recurrenceType in setOf(
                    RecurrenceType.WEEKLY,
                    RecurrenceType.SELECTED_WEEKDAYS,
                    RecurrenceType.EVERY_N_WEEKS
                ) || (recurrenceConfig.recurrenceType == RecurrenceType.CUSTOM &&
                    recurrenceConfig.unit.equals("WEEKS", ignoreCase = true))

                if (showsWeekdays) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        weekdayPairs.forEach { (dayKey, initial) ->
                            val isSelected = recurrenceConfig.daysOfWeek.any { it.equals(dayKey, ignoreCase = true) }
                            Surface(
                                onClick = {
                                    val updated = if (isSelected) {
                                        if (recurrenceConfig.daysOfWeek.size > 1) {
                                            recurrenceConfig.daysOfWeek.filterNot { it.equals(dayKey, ignoreCase = true) }
                                        } else recurrenceConfig.daysOfWeek
                                    } else {
                                        recurrenceConfig.daysOfWeek + dayKey
                                    }
                                    val updatedType = if (recurrenceConfig.recurrenceType == RecurrenceType.WEEKLY && updated.size > 1) {
                                        RecurrenceType.SELECTED_WEEKDAYS
                                    } else {
                                        recurrenceConfig.recurrenceType
                                    }
                                    onRecurrenceChanged(
                                        recurrenceConfig.copy(
                                            recurrenceType = updatedType,
                                            daysOfWeek = updated
                                        )
                                    )
                                },
                                shape = CircleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .size(30.dp)
                                    .testTag("recurrence_weekday_$dayKey")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = initial,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // End Condition Chips (Never / On date / After N)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = recurrenceConfig.endCondition == "NEVER",
                        onClick = {
                            onRecurrenceChanged(recurrenceConfig.copy(endCondition = "NEVER", endDateIso = null))
                        },
                        label = { Text("Ends: Never", fontSize = 10.sp) },
                        modifier = Modifier.testTag("recurrence_end_never_chip")
                    )
                    FilterChip(
                        selected = recurrenceConfig.endCondition == "ON_DATE",
                        onClick = {
                            val defaultEnd = recurrenceConfig.endDateIso
                                ?: DateUtils.addDays(startDateIso, 30)
                            onRecurrenceChanged(recurrenceConfig.copy(endCondition = "ON_DATE", endDateIso = defaultEnd))
                            showEndDatePicker = true
                        },
                        label = {
                            val endText = recurrenceConfig.endDateIso?.let { DateUtils.formatDisplayDate(it) } ?: "Pick Date"
                            Text("Ends: $endText", fontSize = 10.sp)
                        },
                        modifier = Modifier.testTag("recurrence_end_date_chip")
                    )
                    FilterChip(
                        selected = recurrenceConfig.endCondition == "AFTER_COUNT",
                        onClick = {
                            onRecurrenceChanged(
                                recurrenceConfig.copy(
                                    endCondition = "AFTER_COUNT",
                                    count = if (recurrenceConfig.count > 1) recurrenceConfig.count else 5
                                )
                            )
                        },
                        label = { Text("After ${recurrenceConfig.count}x", fontSize = 10.sp) },
                        modifier = Modifier.testTag("recurrence_end_count_chip")
                    )
                }

                if (recurrenceConfig.endCondition == "AFTER_COUNT") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text("Occurrences:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = recurrenceConfig.count.toString(),
                            onValueChange = { str ->
                                val parsed = str.filter { it.isDigit() }.toIntOrNull()
                                if (parsed != null && parsed in 1..999) {
                                    onRecurrenceChanged(recurrenceConfig.copy(count = parsed))
                                } else if (str.isEmpty()) {
                                    onRecurrenceChanged(recurrenceConfig.copy(count = 1))
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .width(72.dp)
                                .testTag("recurrence_count_input")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = previewSummary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("recurrence_preview_summary")
            )

            if (!validation.isValid && validation.errorMessage != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = validation.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("recurrence_validation_error")
                )
            }
        }
    }

    if (showCustomDialog) {
        CustomRecurrenceDialog(
            startDateIso = startDateIso,
            initialInterval = recurrenceConfig.interval.coerceAtLeast(1),
            initialUnit = recurrenceConfig.unit,
            initialDaysOfWeek = recurrenceConfig.daysOfWeek,
            initialEndCondition = recurrenceConfig.endCondition,
            initialEndDateIso = recurrenceConfig.endDateIso,
            initialCount = recurrenceConfig.count.coerceAtLeast(1),
            onApply = { interval, unit, days, endCond, endDate, count ->
                onRecurrenceChanged(
                    recurrenceConfig.copy(
                        recurrenceType = RecurrenceType.CUSTOM,
                        interval = interval,
                        unit = unit,
                        daysOfWeek = days,
                        endCondition = endCond,
                        endDateIso = endDate,
                        count = count
                    )
                )
                showCustomDialog = false
            },
            onDismiss = { showCustomDialog = false }
        )
    }

    if (showEndDatePicker) {
        LifeDatePickerDialog(
            initialDateIso = recurrenceConfig.endDateIso ?: startDateIso,
            minDateIso = startDateIso,
            maxDateIso = maxDateIso,
            title = "Recurrence End Date",
            onConfirm = { pickedEnd ->
                onRecurrenceChanged(recurrenceConfig.copy(endCondition = "ON_DATE", endDateIso = pickedEnd))
                showEndDatePicker = false
            },
            onDismiss = { showEndDatePicker = false }
        )
    }
}

/**
 * Standard Material 3 Date Picker Dialog with top Year Selector, vertical month scrolling,
 * quick presets (Today, Tomorrow, +3 Days, Next Week), optional inline Recurrence Rule selector,
 * date constraints, and deterministic ISO-8601 formatting.
 */
@Composable
fun LifeDatePickerDialog(
    initialDateIso: String? = null,
    minDateIso: String? = null,
    maxDateIso: String? = null,
    title: String = "Select Date",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    recurrenceConfig: DateTriggerRecurrenceConfig? = null,
    onRecurrenceChanged: ((DateTriggerRecurrenceConfig) -> Unit)? = null
) {
    val today = remember { DateUtils.todayString() }
    val baseIso = initialDateIso?.ifBlank { today } ?: today
    var selectedDate by remember(baseIso) { mutableStateOf(baseIso) }
    var draftRecurrence by remember(recurrenceConfig) {
        mutableStateOf(recurrenceConfig ?: DateTriggerRecurrenceConfig())
    }

    val validation = remember(selectedDate, draftRecurrence, recurrenceConfig, minDateIso, maxDateIso) {
        if (recurrenceConfig != null && onRecurrenceChanged != null) {
            RecurrenceEngine.validateConfig(selectedDate, draftRecurrence, minDateIso, maxDateIso)
        } else {
            RecurrenceEngine.validateConfig(selectedDate, DateTriggerRecurrenceConfig(), minDateIso, maxDateIso)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = DateUtils.formatDisplayDate(selectedDate),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("date_picker_selected_display")
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Preset Chips Row (Today, Tomorrow, +3 Days, Next Week)
                val presets = listOf(
                    "Today" to today,
                    "Tomorrow" to DateUtils.addDays(today, 1),
                    "+3 Days" to DateUtils.addDays(today, 3),
                    "Next Week" to DateUtils.addDays(today, 7)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (label, dateIso) ->
                        val isWithinConstraints = remember(dateIso, minDateIso, maxDateIso) {
                            val epoch = DateUtils.isoStringToEpochDay(dateIso)
                            val minOk = minDateIso?.takeIf { it.isNotBlank() }?.let { epoch >= DateUtils.isoStringToEpochDay(it) } ?: true
                            val maxOk = maxDateIso?.takeIf { it.isNotBlank() }?.let { epoch <= DateUtils.isoStringToEpochDay(it) } ?: true
                            minOk && maxOk
                        }

                        FilterChip(
                            selected = selectedDate == dateIso,
                            onClick = {
                                if (isWithinConstraints) {
                                    selectedDate = dateIso
                                }
                            },
                            enabled = isWithinConstraints,
                            label = { Text(label, fontSize = 11.sp) },
                            modifier = Modifier.testTag("date_preset_$label")
                        )
                    }
                }

                // Vertical month scrolling calendar container with year selector at top
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (recurrenceConfig != null && onRecurrenceChanged != null) 220.dp else 255.dp)
                ) {
                    VerticalMonthCalendar(
                        selectedDateIso = selectedDate,
                        minDateIso = minDateIso,
                        maxDateIso = maxDateIso,
                        onYearChanged = { newYear ->
                            selectedDate = shiftIsoDateToYearClamped(selectedDate, newYear, minDateIso, maxDateIso)
                        },
                        onDateClicked = { selectedDate = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (recurrenceConfig != null && onRecurrenceChanged != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    InlineRecurrenceSelectorPanel(
                        startDateIso = selectedDate,
                        recurrenceConfig = draftRecurrence,
                        onRecurrenceChanged = { draftRecurrence = it },
                        minDateIso = minDateIso,
                        maxDateIso = maxDateIso
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (recurrenceConfig != null && onRecurrenceChanged != null) {
                        onRecurrenceChanged(draftRecurrence)
                    }
                    onConfirm(selectedDate)
                },
                enabled = validation.isValid,
                modifier = Modifier.testTag("date_picker_confirm_btn")
            ) {
                Text("Confirm", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("date_picker_dismiss_btn")
            ) {
                Text("Cancel")
            }
        },
        modifier = Modifier.testTag("life_date_picker_dialog")
    )
}

data class DateRangeSelection(
    val startDateIso: String,
    val endDateIso: String
)

/**
 * Standard Date Range Picker Dialog with top Year Selector, dotted-circle intermediate dates,
 * same-day and reversed-selection normalization, quick presets, and optional inline Recurrence Rule.
 */
@Composable
fun LifeDateRangePickerDialog(
    initialStartDateIso: String? = null,
    initialEndDateIso: String? = null,
    minDateIso: String? = null,
    maxDateIso: String? = null,
    title: String = "Select Date Range",
    onConfirm: (DateRangeSelection) -> Unit,
    onDismiss: () -> Unit,
    recurrenceConfig: DateTriggerRecurrenceConfig? = null,
    onRecurrenceChanged: ((DateTriggerRecurrenceConfig) -> Unit)? = null
) {
    val today = remember { DateUtils.todayString() }
    val normalizedInitial = remember(initialStartDateIso, initialEndDateIso) {
        val rawStart = initialStartDateIso?.ifBlank { today } ?: today
        val rawEnd = initialEndDateIso?.ifBlank { rawStart } ?: rawStart
        RecurrenceEngine.normalizeDateRange(rawStart, rawEnd)
    }

    var startDate by remember(normalizedInitial) { mutableStateOf(normalizedInitial.first) }
    var endDate by remember(normalizedInitial) { mutableStateOf(normalizedInitial.second) }
    // Allows users to pick either boundary explicitly or rely on natural two-tap range picking
    var editingBoundary by remember { mutableStateOf("AUTO") } // "AUTO", "START", "END"
    var awaitingEndSelection by remember { mutableStateOf(false) }

    var draftRecurrence by remember(recurrenceConfig) {
        mutableStateOf(recurrenceConfig ?: DateTriggerRecurrenceConfig())
    }

    val validation = remember(startDate, draftRecurrence, recurrenceConfig, minDateIso, maxDateIso) {
        if (recurrenceConfig != null && onRecurrenceChanged != null) {
            RecurrenceEngine.validateConfig(startDate, draftRecurrence, minDateIso, maxDateIso)
        } else {
            RecurrenceEngine.validateConfig(startDate, DateTriggerRecurrenceConfig(), minDateIso, maxDateIso)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    FilterChip(
                        selected = editingBoundary == "START",
                        onClick = { editingBoundary = if (editingBoundary == "START") "AUTO" else "START" },
                        label = {
                            Text(
                                text = DateUtils.formatDisplayDate(startDate),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        },
                        modifier = Modifier.testTag("date_range_start_boundary_chip")
                    )
                    Text("→", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilterChip(
                        selected = editingBoundary == "END",
                        onClick = { editingBoundary = if (editingBoundary == "END") "AUTO" else "END" },
                        label = {
                            Text(
                                text = DateUtils.formatDisplayDate(endDate),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        },
                        modifier = Modifier.testTag("date_range_end_boundary_chip")
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Quick presets
                val presets = listOf(
                    "Same Day" to (today to today),
                    "Next 7 Days" to (today to DateUtils.addDays(today, 7)),
                    "This Month" to (today to DateUtils.addDays(today, 30)),
                    "Next 30 Days" to (today to DateUtils.addDays(today, 30)),
                    "Quarterly" to (today to DateUtils.addDays(today, 90))
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (presetLabel, range) ->
                        FilterChip(
                            selected = startDate == range.first && endDate == range.second,
                            onClick = {
                                val normalized = RecurrenceEngine.normalizeDateRange(range.first, range.second)
                                startDate = normalized.first
                                endDate = normalized.second
                                awaitingEndSelection = false
                                editingBoundary = "AUTO"
                            },
                            label = { Text(presetLabel, fontSize = 11.sp) },
                            modifier = Modifier.testTag("date_range_preset_$presetLabel")
                        )
                    }
                }

                // Vertical month scrolling calendar with top Year Selector & dotted intermediate range indicators
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (recurrenceConfig != null && onRecurrenceChanged != null) 220.dp else 255.dp)
                ) {
                    VerticalMonthCalendar(
                        rangeStartIso = startDate,
                        rangeEndIso = endDate,
                        minDateIso = minDateIso,
                        maxDateIso = maxDateIso,
                        onDateClicked = { clickedIso ->
                            when (editingBoundary) {
                                "START" -> {
                                    val normalized = RecurrenceEngine.normalizeDateRange(clickedIso, endDate)
                                    startDate = normalized.first
                                    endDate = normalized.second
                                }
                                "END" -> {
                                    val normalized = RecurrenceEngine.normalizeDateRange(startDate, clickedIso)
                                    startDate = normalized.first
                                    endDate = normalized.second
                                }
                                else -> {
                                    if (!awaitingEndSelection) {
                                        startDate = clickedIso
                                        endDate = clickedIso
                                        awaitingEndSelection = true
                                    } else {
                                        val normalized = RecurrenceEngine.normalizeDateRange(startDate, clickedIso)
                                        startDate = normalized.first
                                        endDate = normalized.second
                                        awaitingEndSelection = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (recurrenceConfig != null && onRecurrenceChanged != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    InlineRecurrenceSelectorPanel(
                        startDateIso = startDate,
                        recurrenceConfig = draftRecurrence,
                        onRecurrenceChanged = { draftRecurrence = it },
                        minDateIso = minDateIso,
                        maxDateIso = maxDateIso
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val normalized = RecurrenceEngine.normalizeDateRange(startDate, endDate)
                    if (recurrenceConfig != null && onRecurrenceChanged != null) {
                        onRecurrenceChanged(draftRecurrence)
                    }
                    onConfirm(DateRangeSelection(normalized.first, normalized.second))
                },
                enabled = validation.isValid,
                modifier = Modifier.testTag("date_range_picker_confirm_btn")
            ) {
                Text("Confirm", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("date_range_picker_dismiss_btn")
            ) {
                Text("Cancel")
            }
        },
        modifier = Modifier.testTag("life_date_range_dialog")
    )
}

/**
 * Standardized clickable trigger field for date selection with localized display formatting,
 * optional clear action, optional inline recurrence rule support, and seamless Material 3 surface styling.
 */
@Composable
fun LifeDatePickerField(
    selectedDateIso: String,
    onDateSelected: (String) -> Unit,
    label: String = "Due Date",
    minDateIso: String? = null,
    maxDateIso: String? = null,
    isNullable: Boolean = false,
    onClear: (() -> Unit)? = null,
    placeholder: String = "No Date Set",
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    recurrenceConfig: DateTriggerRecurrenceConfig? = null,
    onRecurrenceChanged: ((DateTriggerRecurrenceConfig) -> Unit)? = null
) {
    var showDialog by remember { mutableStateOf(false) }

    val today = remember { DateUtils.todayString() }
    val displayDate = remember(selectedDateIso, placeholder) {
        if (selectedDateIso.isBlank()) {
            placeholder
        } else {
            val formatted = DateUtils.formatDisplayDate(selectedDateIso)
            when (selectedDateIso) {
                today -> "Today ($formatted)"
                DateUtils.addDays(today, 1) -> "Tomorrow ($formatted)"
                DateUtils.addDays(today, -1) -> "Yesterday ($formatted)"
                else -> formatted
            }
        }
    }

    val recurrenceSummary = remember(selectedDateIso, recurrenceConfig) {
        if (recurrenceConfig != null && selectedDateIso.isNotBlank()) {
            RecurrenceEngine.formatRecurrencePreview(
                RecurrenceEngine.toDraftTask(selectedDateIso, recurrenceConfig)
            )
        } else null
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.5f else 0.25f),
        border = BorderStroke(
            1.dp,
            if (selectedDateIso.isNotBlank()) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { showDialog = true }
            .testTag("date_picker_field")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = label,
                    tint = if (selectedDateIso.isNotBlank()) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = displayDate,
                        fontSize = 14.sp,
                        color = if (selectedDateIso.isNotBlank()) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        fontWeight = FontWeight.SemiBold
                    )
                    if (recurrenceSummary != null) {
                        Text(
                            text = "🔁 $recurrenceSummary",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("date_picker_recurrence_badge")
                        )
                    }
                }
            }

            if (isNullable && selectedDateIso.isNotBlank() && onClear != null) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("date_picker_clear_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Clear Date",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }

    if (showDialog) {
        LifeDatePickerDialog(
            initialDateIso = selectedDateIso,
            minDateIso = minDateIso,
            maxDateIso = maxDateIso,
            onConfirm = {
                showDialog = false
                onDateSelected(it)
            },
            onDismiss = { showDialog = false },
            recurrenceConfig = recurrenceConfig,
            onRecurrenceChanged = onRecurrenceChanged
        )
    }
}

@Composable
fun LifeDateField(
    selectedDateIso: String,
    onDateSelected: (String) -> Unit,
    label: String = "Date",
    minDateIso: String? = null,
    maxDateIso: String? = null,
    isNullable: Boolean = false,
    onClear: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    recurrenceConfig: DateTriggerRecurrenceConfig? = null,
    onRecurrenceChanged: ((DateTriggerRecurrenceConfig) -> Unit)? = null
) = LifeDatePickerField(
    selectedDateIso = selectedDateIso,
    onDateSelected = onDateSelected,
    label = label,
    minDateIso = minDateIso,
    maxDateIso = maxDateIso,
    isNullable = isNullable,
    onClear = onClear,
    modifier = modifier,
    recurrenceConfig = recurrenceConfig,
    onRecurrenceChanged = onRecurrenceChanged
)

/**
 * Standard Date Range Selector Field supporting interactive date range picker with top Year Selector,
 * dotted intermediate indicators, start/end date constraints, quick presets, and optional Recurrence Rule.
 */
@Composable
fun LifeDateRangeField(
    startDateIso: String,
    endDateIso: String,
    onRangeSelected: (DateRangeSelection) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Date Range",
    minDateIso: String? = null,
    maxDateIso: String? = null,
    recurrenceConfig: DateTriggerRecurrenceConfig? = null,
    onRecurrenceChanged: ((DateTriggerRecurrenceConfig) -> Unit)? = null
) {
    var showDialog by remember { mutableStateOf(false) }

    val displayRange = remember(startDateIso, endDateIso) {
        val s = if (startDateIso.isNotBlank()) DateUtils.formatDisplayDate(startDateIso) else "Start"
        val e = if (endDateIso.isNotBlank()) DateUtils.formatDisplayDate(endDateIso) else "End"
        "$s → $e"
    }

    val recurrenceSummary = remember(startDateIso, recurrenceConfig) {
        if (recurrenceConfig != null && startDateIso.isNotBlank()) {
            RecurrenceEngine.formatRecurrencePreview(
                RecurrenceEngine.toDraftTask(startDateIso, recurrenceConfig)
            )
        } else null
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { showDialog = true }
            .testTag("life_date_range_field")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(text = label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(text = displayRange, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (recurrenceSummary != null) {
                        Text(
                            text = "🔁 $recurrenceSummary",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("date_range_recurrence_badge")
                        )
                    }
                }
            }
            Text("Edit", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }

    if (showDialog) {
        LifeDateRangePickerDialog(
            initialStartDateIso = startDateIso,
            initialEndDateIso = endDateIso,
            minDateIso = minDateIso,
            maxDateIso = maxDateIso,
            onConfirm = {
                showDialog = false
                onRangeSelected(it)
            },
            onDismiss = { showDialog = false },
            recurrenceConfig = recurrenceConfig,
            onRecurrenceChanged = onRecurrenceChanged
        )
    }
}
