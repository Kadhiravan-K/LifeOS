package com.example.ui.screens.trackers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entities.SleepLogEntity
import com.example.domain.tracker.ActiveScreenBlock
import com.example.domain.tracker.SleepCalculator
import com.example.domain.tracker.UsageStatsSleepEstimator
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class SleepSelectorMode(val label: String) {
    BLOCK_VIEW("Block View"),
    TIMELINE_VIEW("Timeline Chart"),
    CLOCK_DIAL("Clock Dial"),
    GAP_PICKER("Detected Gaps"),
    SPLIT_ZOOM("Fine-Tune"),
    NIGHT_STACK("7-Night Stack")
}

internal data class InactiveSleepGap(
    val startOffsetMinutes: Int,
    val endOffsetMinutes: Int,
    val durationMinutes: Int,
    val bridgedChecks: Int
)

/**
 * Turns overnight screen-on blocks inside [0, WINDOW_TOTAL_MINUTES] into selectable
 * inactive sleep gaps sorted longest-first. When [mergeUnderMinutes] > 0, brief
 * phone checks shorter than that threshold are bridged into a single gap.
 */
internal fun computeInactiveGaps(
    activeBlocks: List<ActiveScreenBlock>,
    mergeUnderMinutes: Int = 0
): List<InactiveSleepGap> {
    val total = UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES
    val sorted = activeBlocks
        .map { it.startOffsetMinutes.coerceIn(0, total) to it.endOffsetMinutes.coerceIn(0, total) }
        .filter { it.second > it.first }
        .sortedBy { it.first }

    if (sorted.isEmpty()) {
        return listOf(InactiveSleepGap(0, total, total, 0))
    }

    // Build merged active blocks if overlapping or bridged across short inactivity?
    // Here we bridge across brief active screen-on blocks (< mergeUnderMinutes).
    val gaps = mutableListOf<InactiveSleepGap>()
    var cursor = 0
    for ((s, e) in sorted) {
        if (s > cursor) {
            gaps.add(InactiveSleepGap(cursor, s, s - cursor, 0))
        }
        cursor = maxOf(cursor, e)
    }
    if (cursor < total) {
        gaps.add(InactiveSleepGap(cursor, total, total - cursor, 0))
    }

    if (mergeUnderMinutes <= 0 || gaps.size <= 1) {
        return gaps.filter { it.durationMinutes >= 15 }.sortedByDescending { it.durationMinutes }
    }

    val merged = mutableListOf<InactiveSleepGap>()
    var current = gaps.first()
    for (i in 1 until gaps.size) {
        val next = gaps[i]
        val activeGapBetween = next.startOffsetMinutes - current.endOffsetMinutes
        if (activeGapBetween in 1..mergeUnderMinutes) {
            current = InactiveSleepGap(
                startOffsetMinutes = current.startOffsetMinutes,
                endOffsetMinutes = next.endOffsetMinutes,
                durationMinutes = next.endOffsetMinutes - current.startOffsetMinutes,
                bridgedChecks = current.bridgedChecks + 1
            )
        } else {
            merged.add(current)
            current = next
        }
    }
    merged.add(current)
    return merged.filter { it.durationMinutes >= 15 }.sortedByDescending { it.durationMinutes }
}

internal data class AwakeOverlapSummary(
    val awakeMinutes: Int,
    val checkCount: Int
)

internal fun computeAwakeOverlap(
    activeBlocks: List<ActiveScreenBlock>,
    bedOffsetMinutes: Int,
    wakeOffsetMinutes: Int
): AwakeOverlapSummary {
    var awake = 0
    var count = 0
    activeBlocks.forEach { b ->
        val s = maxOf(b.startOffsetMinutes, bedOffsetMinutes)
        val e = minOf(b.endOffsetMinutes, wakeOffsetMinutes)
        if (e > s) {
            awake += (e - s)
            count++
        }
    }
    return AwakeOverlapSummary(awakeMinutes = awake, checkCount = count)
}

internal data class SleepTrendsSummary(
    val nightsCount: Int,
    val avgDurationMin: Int,
    val avgBedIso: String,
    val avgWakeIso: String,
    val deltaVsTargetMin: Int,
    val bars: List<SleepLogEntity>
)

internal fun computeSleepTrends(
    logs: List<SleepLogEntity>,
    windowDays: Int,
    targetMinutes: Int = 480,
    todayIso: String = LocalDate.now().toString()
): SleepTrendsSummary? {
    if (logs.isEmpty()) return null
    val today = runCatching { LocalDate.parse(todayIso) }.getOrElse { LocalDate.now() }
    val cutoff = today.minusDays(windowDays.toLong() - 1L).toString()
    val maxDate = today.toString()
    val filtered = logs
        .filter { it.dateIso >= cutoff && it.dateIso <= maxDate }
        .sortedBy { it.dateIso }
    if (filtered.isEmpty()) return null

    val avgDur = filtered.map { it.durationMinutes }.average().roundToInt()
    val avgBedOff = filtered.map { UsageStatsSleepEstimator.timeIsoToOffsetMinutes(it.bedTimeIso) }.average().roundToInt()
    val avgWakeOff = filtered.map { UsageStatsSleepEstimator.timeIsoToOffsetMinutes(it.wakeTimeIso) }.average().roundToInt()
    return SleepTrendsSummary(
        nightsCount = filtered.size,
        avgDurationMin = avgDur,
        avgBedIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(avgBedOff),
        avgWakeIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(avgWakeOff),
        deltaVsTargetMin = avgDur - targetMinutes,
        bars = filtered
    )
}

/**
 * Dual-mode visual sleep range selector showing overnight phone screen-on blocks
 * (20:00 → 12:00) so brief midnight phone checks don't ruin your sleep log.
 * Keeps both Block View and Timeline Chart while adding:
 * - Every-2-hour grid lines & labels
 * - Net Sleep vs Time in Bed breakdown
 * - Floating Bed/Wake time pills on drag handles
 * - Tap-to-inspect screen-on blocks
 * - Theme-accurate legend dots
 * - Quick -5m / +5m nudge buttons
 */
@Composable
fun SleepRangeSelectorCard(
    activeBlocks: List<ActiveScreenBlock>,
    bedOffsetMinutes: Int,
    wakeOffsetMinutes: Int,
    onRangeChange: (newBedOffset: Int, newWakeOffset: Int) -> Unit,
    recentSleepLogs: List<SleepLogEntity> = emptyList(),
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(SleepSelectorMode.BLOCK_VIEW) }
    var inspectedBlock by remember(activeBlocks) { mutableStateOf<ActiveScreenBlock?>(null) }
    LaunchedEffect(mode) {
        if (mode != SleepSelectorMode.BLOCK_VIEW) inspectedBlock = null
    }
    val bedIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(bedOffsetMinutes)
    val wakeIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(wakeOffsetMinutes)
    val inBedMin = (wakeOffsetMinutes - bedOffsetMinutes).coerceAtLeast(0)
    val overlap = remember(activeBlocks, bedOffsetMinutes, wakeOffsetMinutes) {
        computeAwakeOverlap(activeBlocks, bedOffsetMinutes, wakeOffsetMinutes)
    }
    val netSleepMin = (inBedMin - overlap.awakeMinutes).coerceAtLeast(0)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Scrollable 6-mode selector strip (all existing + 4 preview alternatives)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SleepSelectorMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    label = { Text(m.label, fontSize = 11.sp) }
                )
            }
        }

        // Time in Bed vs Net Sleep summary row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "In bed: ${SleepCalculator.formatDuration(inBedMin)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            if (overlap.checkCount > 0) {
                Text(
                    text = "Net est.: ${SleepCalculator.formatDuration(netSleepMin)} (${overlap.checkCount} check${if (overlap.checkCount == 1) "" else "s"}, ${overlap.awakeMinutes}m)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (mode) {
            SleepSelectorMode.BLOCK_VIEW -> CalendarBlockSleepSelector(
                activeBlocks = activeBlocks,
                bedOffsetMinutes = bedOffsetMinutes,
                wakeOffsetMinutes = wakeOffsetMinutes,
                inspectedBlock = inspectedBlock,
                onInspectBlock = { inspectedBlock = it },
                onRangeChange = onRangeChange
            )
            SleepSelectorMode.TIMELINE_VIEW -> HorizontalTimelineSleepSelector(
                activeBlocks = activeBlocks,
                bedOffsetMinutes = bedOffsetMinutes,
                wakeOffsetMinutes = wakeOffsetMinutes,
                onRangeChange = onRangeChange
            )
            SleepSelectorMode.CLOCK_DIAL -> CircularClockDialSleepSelector(
                activeBlocks = activeBlocks,
                bedOffsetMinutes = bedOffsetMinutes,
                wakeOffsetMinutes = wakeOffsetMinutes,
                onRangeChange = onRangeChange
            )
            SleepSelectorMode.GAP_PICKER -> GapPickerSleepSelector(
                activeBlocks = activeBlocks,
                bedOffsetMinutes = bedOffsetMinutes,
                wakeOffsetMinutes = wakeOffsetMinutes,
                onRangeChange = onRangeChange
            )
            SleepSelectorMode.SPLIT_ZOOM -> SplitZoomSleepSelector(
                activeBlocks = activeBlocks,
                bedOffsetMinutes = bedOffsetMinutes,
                wakeOffsetMinutes = wakeOffsetMinutes,
                onRangeChange = onRangeChange
            )
            SleepSelectorMode.NIGHT_STACK -> NightStackSleepSelector(
                recentSleepLogs = recentSleepLogs,
                activeBlocks = activeBlocks,
                bedOffsetMinutes = bedOffsetMinutes,
                wakeOffsetMinutes = wakeOffsetMinutes,
                onRangeChange = onRangeChange
            )
        }

        // Inspected awake block tooltip pill
        inspectedBlock?.let { b ->
            val dur = (b.endOffsetMinutes - b.startOffsetMinutes).coerceAtLeast(1)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Screen-on: ${UsageStatsSleepEstimator.offsetMinutesToTimeIso(b.startOffsetMinutes)} – ${UsageStatsSleepEstimator.offsetMinutesToTimeIso(b.endOffsetMinutes)} ($dur min)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    TextButton(
                        onClick = { inspectedBlock = null },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(22.dp)
                    ) {
                        Text("Close", fontSize = 10.sp)
                    }
                }
            }
        }

        // Theme-accurate legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(4.dp))
            Text("Sleep window", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error.copy(alpha = 0.8f))
            )
            Spacer(Modifier.width(4.dp))
            Text(
                if (mode == SleepSelectorMode.BLOCK_VIEW) "Screen-on (tap block)" else "Screen-on",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Shared Exact-Time Picker + Quick Nudge Controls (visible in ALL 6 views)
        val context = LocalContext.current
        val totalMax = UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES

        fun openTimePicker(initialIso: String, isBed: Boolean) {
            val parts = initialIso.split(":")
            val initH = parts.getOrNull(0)?.toIntOrNull() ?: if (isBed) 23 else 7
            val initM = parts.getOrNull(1)?.toIntOrNull() ?: 0
            android.app.TimePickerDialog(
                context,
                { _, h, m ->
                    val pickedIso = String.format(java.util.Locale.US, "%02d:%02d", h, m)
                    val pickedOff = UsageStatsSleepEstimator.timeIsoToOffsetMinutes(pickedIso)
                    if (isBed) {
                        val maxBed = (wakeOffsetMinutes - 15).coerceAtLeast(0)
                        onRangeChange(pickedOff.coerceIn(0, maxBed), wakeOffsetMinutes)
                    } else {
                        val minWake = (bedOffsetMinutes + 15).coerceAtMost(totalMax)
                        onRangeChange(bedOffsetMinutes, pickedOff.coerceIn(minWake, totalMax))
                    }
                },
                initH,
                initM,
                true
            ).show()
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Bed row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = { openTimePicker(bedIso, isBed = true) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("🌙 $bedIso ✎", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        val maxBed = (wakeOffsetMinutes - 15).coerceAtLeast(0)
                        listOf(-15 to "-15", -5 to "-5", 5 to "+5", 15 to "+15").forEach { (delta, lbl) ->
                            OutlinedButton(
                                onClick = {
                                    onRangeChange((bedOffsetMinutes + delta).coerceIn(0, maxBed), wakeOffsetMinutes)
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) { Text(lbl, fontSize = 10.sp) }
                        }
                    }
                }
                // Wake row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = { openTimePicker(wakeIso, isBed = false) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text("☀️ $wakeIso ✎", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        val minWake = (bedOffsetMinutes + 15).coerceAtMost(totalMax)
                        listOf(-15 to "-15", -5 to "-5", 5 to "+5", 15 to "+15").forEach { (delta, lbl) ->
                            OutlinedButton(
                                onClick = {
                                    onRangeChange(bedOffsetMinutes, (wakeOffsetMinutes + delta).coerceIn(minWake, totalMax))
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) { Text(lbl, fontSize = 10.sp) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarBlockSleepSelector(
    activeBlocks: List<ActiveScreenBlock>,
    bedOffsetMinutes: Int,
    wakeOffsetMinutes: Int,
    inspectedBlock: ActiveScreenBlock?,
    onInspectBlock: (ActiveScreenBlock?) -> Unit,
    onRangeChange: (Int, Int) -> Unit
) {
    val totalMin = UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES.toFloat()
    val heightDp = 256.dp
    val density = LocalDensity.current
    val heightPx = with(density) { heightDp.toPx() }
    val sleepColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
    val handleColor = MaterialTheme.colorScheme.primary
    val screenColor = MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
    val selectedScreenColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    val bedIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(bedOffsetMinutes)
    val wakeIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(wakeOffsetMinutes)

    Row(modifier = Modifier.fillMaxWidth().height(heightDp)) {
        // Every-2-hour labels column (20:00 -> 12:00)
        Column(
            modifier = Modifier.width(42.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("20:00", "22:00", "00:00", "02:00", "04:00", "06:00", "08:00", "10:00", "12:00").forEach { lbl ->
                Text(lbl, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                .pointerInput(activeBlocks, heightPx) {
                    detectTapGestures { tapOffset ->
                        val tappedMin = (tapOffset.y / heightPx) * totalMin
                        val hit = activeBlocks.minByOrNull { b ->
                            val mid = (b.startOffsetMinutes + b.endOffsetMinutes) / 2f
                            abs(mid - tappedMin)
                        }?.takeIf { b ->
                            tappedMin >= b.startOffsetMinutes - 20f && tappedMin <= b.endOffsetMinutes + 20f
                        }
                        onInspectBlock(hit)
                    }
                }
                .pointerInput(bedOffsetMinutes, wakeOffsetMinutes, heightPx) {
                    var draggingBed = true
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            val bedY = (bedOffsetMinutes / totalMin) * heightPx
                            val wakeY = (wakeOffsetMinutes / totalMin) * heightPx
                            draggingBed = abs(startOffset.y - bedY) <= abs(startOffset.y - wakeY)
                        },
                        onVerticalDrag = { change, _ ->
                            val tappedMin = ((change.position.y / heightPx) * totalMin)
                                .roundToInt()
                                .coerceIn(0, UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES)
                            val snapped = (tappedMin / 5) * 5
                            val totalMax = UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES
                            if (draggingBed) {
                                val maxBed = (wakeOffsetMinutes - 15).coerceAtLeast(0)
                                onRangeChange(snapped.coerceIn(0, maxBed), wakeOffsetMinutes)
                            } else {
                                val minWake = (bedOffsetMinutes + 15).coerceAtMost(totalMax)
                                onRangeChange(bedOffsetMinutes, snapped.coerceIn(minWake, totalMax))
                            }
                        }
                    )
                }
        ) {
            val containerHeightDp = maxHeight
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Every-2-hour guide lines (8 intervals = 16h)
                for (i in 0..8) {
                    val y = size.height * (i / 8f)
                    val stroke = if (i % 2 == 0) 1.5f else 0.75f
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
                }
                // Selected sleep window
                val bedY = (bedOffsetMinutes / totalMin) * size.height
                val wakeY = (wakeOffsetMinutes / totalMin) * size.height
                drawRect(
                    color = sleepColor,
                    topLeft = Offset(0f, bedY),
                    size = Size(size.width, (wakeY - bedY).coerceAtLeast(4f))
                )
                // Active screen-on blocks inside night
                activeBlocks.forEach { b ->
                    val sY = (b.startOffsetMinutes / totalMin) * size.height
                    val eY = (b.endOffsetMinutes / totalMin) * size.height
                    val isSelected = b == inspectedBlock
                    drawRoundRect(
                        color = if (isSelected) selectedScreenColor else screenColor,
                        topLeft = Offset(size.width * 0.65f, sY),
                        size = Size(size.width * 0.30f, (eY - sY).coerceAtLeast(6f)),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
                // Draggable handle bars
                drawLine(handleColor, Offset(0f, bedY), Offset(size.width, bedY), strokeWidth = 5f)
                drawCircle(handleColor, radius = 9f, center = Offset(size.width * 0.12f, bedY))
                drawLine(handleColor, Offset(0f, wakeY), Offset(size.width, wakeY), strokeWidth = 5f)
                drawCircle(handleColor, radius = 9f, center = Offset(size.width * 0.88f, wakeY))
            }

            // Floating Bed time pill
            val bedTopDp = (containerHeightDp * (bedOffsetMinutes / totalMin) - 18.dp).coerceAtLeast(2.dp)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 6.dp, top = bedTopDp)
            ) {
                Text(
                    text = "Bed $bedIso",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }

            // Floating Wake time pill
            val wakeTopDp = (containerHeightDp * (wakeOffsetMinutes / totalMin) + 3.dp).coerceAtMost(containerHeightDp - 20.dp)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 6.dp, top = wakeTopDp)
            ) {
                Text(
                    text = "Wake $wakeIso",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HorizontalTimelineSleepSelector(
    activeBlocks: List<ActiveScreenBlock>,
    bedOffsetMinutes: Int,
    wakeOffsetMinutes: Int,
    onRangeChange: (Int, Int) -> Unit
) {
    val totalMin = UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES.toFloat()
    val sleepColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
    val screenColor = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bedX = (bedOffsetMinutes / totalMin) * size.width
                val wakeX = (wakeOffsetMinutes / totalMin) * size.width
                drawRect(
                    color = sleepColor,
                    topLeft = Offset(bedX, 0f),
                    size = Size((wakeX - bedX).coerceAtLeast(4f), size.height)
                )
                activeBlocks.forEach { b ->
                    val sX = (b.startOffsetMinutes / totalMin) * size.width
                    val eX = (b.endOffsetMinutes / totalMin) * size.width
                    drawRect(
                        color = screenColor,
                        topLeft = Offset(sX, size.height * 0.15f),
                        size = Size((eX - sX).coerceAtLeast(4f), size.height * 0.7f)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("20:00", "22:00", "00:00", "02:00", "04:00", "06:00", "08:00", "10:00", "12:00").forEach {
                Text(it.take(2), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        RangeSlider(
            value = bedOffsetMinutes.toFloat()..wakeOffsetMinutes.toFloat(),
            onValueChange = { range ->
                val b = ((range.start.roundToInt() / 5) * 5).coerceIn(0, UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES - 15)
                val w = ((range.endInclusive.roundToInt() / 5) * 5).coerceIn(b + 15, UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES)
                onRangeChange(b, w)
            },
            valueRange = 0f..totalMin
        )
    }
}

@Composable
private fun CircularClockDialSleepSelector(
    activeBlocks: List<ActiveScreenBlock>,
    bedOffsetMinutes: Int,
    wakeOffsetMinutes: Int,
    onRangeChange: (Int, Int) -> Unit
) {
    val totalMin = UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES.toFloat()
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val sleepColor = MaterialTheme.colorScheme.primary
    val screenColor = MaterialTheme.colorScheme.error
    val knobBorder = MaterialTheme.colorScheme.surface
    val inBedMin = (wakeOffsetMinutes - bedOffsetMinutes).coerceAtLeast(0)
    val overlap = remember(activeBlocks, bedOffsetMinutes, wakeOffsetMinutes) {
        computeAwakeOverlap(activeBlocks, bedOffsetMinutes, wakeOffsetMinutes)
    }

    fun offsetToAngleDeg(offset: Int): Float = -90f + (offset / totalMin) * 360f
    fun pointToOffset(pos: Offset, sizePx: Float): Int {
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val rad = atan2(pos.y - cy, pos.x - cx)
        var deg = Math.toDegrees(rad.toDouble()).toFloat() + 90f
        if (deg < 0f) deg += 360f
        val raw = ((deg / 360f) * totalMin).roundToInt()
        return ((raw / 5) * 5).coerceIn(0, UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier.size(220.dp),
            contentAlignment = Alignment.Center
        ) {
            val sizePx = with(LocalDensity.current) { maxWidth.toPx() }
            var draggingBed by remember { mutableStateOf(true) }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(bedOffsetMinutes, wakeOffsetMinutes, sizePx) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val tapped = pointToOffset(start, sizePx)
                                draggingBed = abs(tapped - bedOffsetMinutes) <= abs(tapped - wakeOffsetMinutes)
                            },
                            onDrag = { change, _ ->
                                val next = pointToOffset(change.position, sizePx)
                                val totalMax = UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES
                                if (draggingBed) {
                                    val maxBed = (wakeOffsetMinutes - 15).coerceAtLeast(0)
                                    onRangeChange(next.coerceIn(0, maxBed), wakeOffsetMinutes)
                                } else {
                                    val minWake = (bedOffsetMinutes + 15).coerceAtMost(totalMax)
                                    onRangeChange(bedOffsetMinutes, next.coerceIn(minWake, totalMax))
                                }
                            }
                        )
                    }
            ) {
                val strokeW = 28f
                val inset = strokeW / 2f + 16f
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val arcTopLeft = Offset(inset, inset)
                val radius = arcSize.width / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Outer 16h track (20:00 at top clockwise to 12:00)
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Selected sleep window arc
                val startDeg = offsetToAngleDeg(bedOffsetMinutes)
                val sweepDeg = ((wakeOffsetMinutes - bedOffsetMinutes) / totalMin * 360f).coerceAtLeast(2f)
                drawArc(
                    color = sleepColor,
                    startAngle = startDeg,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Screen-on check ticks on the ring
                activeBlocks.forEach { b ->
                    val sDeg = offsetToAngleDeg(b.startOffsetMinutes)
                    val sSweep = ((b.endOffsetMinutes - b.startOffsetMinutes) / totalMin * 360f).coerceAtLeast(3f)
                    drawArc(
                        color = screenColor,
                        startAngle = sDeg,
                        sweepAngle = sSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW * 0.55f, cap = StrokeCap.Butt)
                    )
                }

                // Bed & Wake draggable knobs
                listOf(bedOffsetMinutes, wakeOffsetMinutes).forEach { off ->
                    val rad = offsetToAngleDeg(off) * (PI / 180.0)
                    val kx = center.x + (radius * cos(rad)).toFloat()
                    val ky = center.y + (radius * sin(rad)).toFloat()
                    drawCircle(knobBorder, radius = 16f, center = Offset(kx, ky))
                    drawCircle(sleepColor, radius = 11f, center = Offset(kx, ky))
                }
            }

            // Center duration summary
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("20:00 → 12:00", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    SleepCalculator.formatDuration(inBedMin),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (overlap.checkCount > 0) {
                    Text(
                        "Net ${SleepCalculator.formatDuration((inBedMin - overlap.awakeMinutes).coerceAtLeast(0))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "🌙 ${UsageStatsSleepEstimator.offsetMinutesToTimeIso(bedOffsetMinutes)}  ☀️ ${UsageStatsSleepEstimator.offsetMinutesToTimeIso(wakeOffsetMinutes)}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            "Drag either knob around the dial (top = 20:00, bottom = 04:00).",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GapPickerSleepSelector(
    activeBlocks: List<ActiveScreenBlock>,
    bedOffsetMinutes: Int,
    wakeOffsetMinutes: Int,
    onRangeChange: (Int, Int) -> Unit
) {
    var mergeBriefChecks by remember { mutableStateOf(true) }
    val gaps = remember(activeBlocks, mergeBriefChecks) {
        computeInactiveGaps(activeBlocks, mergeUnderMinutes = if (mergeBriefChecks) 10 else 0)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Tap an inactive gap to select",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            FilterChip(
                selected = mergeBriefChecks,
                onClick = { mergeBriefChecks = !mergeBriefChecks },
                label = { Text("Ignore brief checks (<10m)", fontSize = 10.sp) }
            )
        }

        if (gaps.isEmpty()) {
            Text(
                "No inactive gaps >= 15 min found in this night window.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            gaps.take(5).forEachIndexed { idx, gap ->
                val isSelected = bedOffsetMinutes == gap.startOffsetMinutes && wakeOffsetMinutes == gap.endOffsetMinutes
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRangeChange(gap.startOffsetMinutes, gap.endOffsetMinutes) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "${UsageStatsSleepEstimator.offsetMinutesToTimeIso(gap.startOffsetMinutes)} → ${UsageStatsSleepEstimator.offsetMinutesToTimeIso(gap.endOffsetMinutes)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            val meta = buildString {
                                if (idx == 0) append("Longest gap")
                                if (gap.bridgedChecks > 0) {
                                    if (isNotEmpty()) append(" • ")
                                    append("Bridged ${gap.bridgedChecks} check${if (gap.bridgedChecks == 1) "" else "s"}")
                                }
                                if (isEmpty()) append("Tap to use this window")
                            }
                            Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            SleepCalculator.formatDuration(gap.durationMinutes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitZoomSleepSelector(
    activeBlocks: List<ActiveScreenBlock>,
    bedOffsetMinutes: Int,
    wakeOffsetMinutes: Int,
    onRangeChange: (Int, Int) -> Unit
) {
    val total = UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES
    val totalF = total.toFloat()
    val sleepColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val screenColor = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)

    val bedWinStart = (bedOffsetMinutes - 90).coerceAtLeast(0)
    val bedWinEnd = (bedOffsetMinutes + 90)
        .coerceAtMost((wakeOffsetMinutes - 15).coerceAtLeast(0))
        .coerceAtLeast(bedWinStart)
    val wakeWinEnd = (wakeOffsetMinutes + 90).coerceAtMost(total)
    val wakeWinStart = (wakeOffsetMinutes - 90)
        .coerceAtLeast((bedOffsetMinutes + 15).coerceAtMost(total))
        .coerceAtMost(wakeWinEnd)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Overview bar
        Text("Full Night Overview (20:00 → 12:00)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bX = (bedOffsetMinutes / totalF) * size.width
                val wX = (wakeOffsetMinutes / totalF) * size.width
                drawRect(sleepColor, Offset(bX, 0f), Size((wX - bX).coerceAtLeast(3f), size.height))
                activeBlocks.forEach { b ->
                    val sX = (b.startOffsetMinutes / totalF) * size.width
                    val eX = (b.endOffsetMinutes / totalF) * size.width
                    drawRect(screenColor, Offset(sX, 2f), Size((eX - sX).coerceAtLeast(3f), size.height - 4f))
                }
            }
        }

        // Bed edge zoomed slider
        Text(
            "Bed Edge Zoom (${UsageStatsSleepEstimator.offsetMinutesToTimeIso(bedWinStart)} – ${UsageStatsSleepEstimator.offsetMinutesToTimeIso(bedWinEnd)})",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
        Slider(
            value = bedOffsetMinutes.toFloat().coerceIn(bedWinStart.toFloat(), bedWinEnd.toFloat()),
            onValueChange = { v ->
                val maxBed = (wakeOffsetMinutes - 15).coerceAtLeast(0)
                val snapped = ((v.roundToInt() / 5) * 5).coerceIn(0, maxBed)
                onRangeChange(snapped, wakeOffsetMinutes)
            },
            valueRange = bedWinStart.toFloat()..bedWinEnd.toFloat()
        )

        // Wake edge zoomed slider
        Text(
            "Wake Edge Zoom (${UsageStatsSleepEstimator.offsetMinutesToTimeIso(wakeWinStart)} – ${UsageStatsSleepEstimator.offsetMinutesToTimeIso(wakeWinEnd)})",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
        Slider(
            value = wakeOffsetMinutes.toFloat().coerceIn(wakeWinStart.toFloat(), wakeWinEnd.toFloat()),
            onValueChange = { v ->
                val minWake = (bedOffsetMinutes + 15).coerceAtMost(total)
                val snapped = ((v.roundToInt() / 5) * 5).coerceIn(minWake, total)
                onRangeChange(bedOffsetMinutes, snapped)
            },
            valueRange = wakeWinStart.toFloat()..wakeWinEnd.toFloat()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NightStackSleepSelector(
    recentSleepLogs: List<SleepLogEntity>,
    activeBlocks: List<ActiveScreenBlock>,
    bedOffsetMinutes: Int,
    wakeOffsetMinutes: Int,
    onRangeChange: (Int, Int) -> Unit
) {
    val totalMin = UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES.toFloat()
    val pastColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
    val tonightColor = MaterialTheme.colorScheme.primary
    val screenColor = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
    val pastSeven = remember(recentSleepLogs) {
        recentSleepLogs.sortedByDescending { it.dateIso }.take(6).reversed()
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        pastSeven.forEach { log ->
            val bOff = UsageStatsSleepEstimator.timeIsoToOffsetMinutes(log.bedTimeIso)
            val wOff = UsageStatsSleepEstimator.timeIsoToOffsetMinutes(log.wakeTimeIso).coerceAtLeast(bOff + 15)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(log.dateIso.takeLast(5), fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(34.dp))
                Canvas(
                    modifier = Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                ) {
                    val x = (bOff / totalMin) * size.width
                    val w = ((wOff - bOff) / totalMin) * size.width
                    drawRoundRect(pastColor, Offset(x, 0f), Size(w.coerceAtLeast(3f), size.height), CornerRadius(4f, 4f))
                }
            }
        }
        // Tonight row with active screen-on blocks
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Tonight", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = tonightColor, modifier = Modifier.width(38.dp))
            Canvas(
                modifier = Modifier.weight(1f).height(18.dp).clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            ) {
                val x = (bedOffsetMinutes / totalMin) * size.width
                val w = ((wakeOffsetMinutes - bedOffsetMinutes) / totalMin) * size.width
                drawRoundRect(tonightColor.copy(alpha = 0.45f), Offset(x, 0f), Size(w.coerceAtLeast(4f), size.height), CornerRadius(5f, 5f))
                activeBlocks.forEach { b ->
                    val sX = (b.startOffsetMinutes / totalMin) * size.width
                    val eX = (b.endOffsetMinutes / totalMin) * size.width
                    drawRect(screenColor, Offset(sX, 2f), Size((eX - sX).coerceAtLeast(3f), size.height - 4f))
                }
            }
        }
        RangeSlider(
            value = bedOffsetMinutes.toFloat()..wakeOffsetMinutes.toFloat(),
            onValueChange = { range ->
                val b = ((range.start.roundToInt() / 5) * 5).coerceIn(0, UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES - 15)
                val w = ((range.endInclusive.roundToInt() / 5) * 5).coerceIn(b + 15, UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES)
                onRangeChange(b, w)
            },
            valueRange = 0f..totalMin
        )
    }
}

/**
 * 7-Day / 30-Day Sleep Trends & KPI Strip built strictly from persisted [SleepLogEntity] rows.
 */
@Composable
fun SleepTrendsCard(
    sleepLogs: List<SleepLogEntity>,
    targetMinutes: Int = 480,
    modifier: Modifier = Modifier
) {
    var windowDays by remember { mutableIntStateOf(7) }
    val summary = remember(sleepLogs, windowDays, targetMinutes) {
        computeSleepTrends(sleepLogs, windowDays, targetMinutes)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sleep Trends", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7 to "7d", 30 to "30d").forEach { (days, label) ->
                        FilterChip(
                            selected = windowDays == days,
                            onClick = { windowDays = days },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
            }

            if (summary == null) {
                Text(
                    "No sleep logs in the last $windowDays days yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val targetLabel = SleepCalculator.formatDuration(targetMinutes)
                // KPI Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SleepKpiPill("Avg Sleep", SleepCalculator.formatDuration(summary.avgDurationMin), Modifier.weight(1f))
                    SleepKpiPill("Avg Bed", summary.avgBedIso, Modifier.weight(1f))
                    SleepKpiPill("Avg Wake", summary.avgWakeIso, Modifier.weight(1f))
                    val sign = if (summary.deltaVsTargetMin >= 0) "+" else "−"
                    SleepKpiPill(
                        "vs $targetLabel",
                        "$sign${SleepCalculator.formatDuration(abs(summary.deltaVsTargetMin))}",
                        Modifier.weight(1f),
                        accent = if (summary.deltaVsTargetMin >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }

                // Duration bar chart vs target line
                val maxDur = maxOf(600, summary.bars.maxOf { it.durationMinutes }, targetMinutes).toFloat()
                val metColor = MaterialTheme.colorScheme.primary
                val shortColor = MaterialTheme.colorScheme.error.copy(alpha = 0.72f)
                val targetLineColor = MaterialTheme.colorScheme.outline

                Canvas(modifier = Modifier.fillMaxWidth().height(84.dp)) {
                    val targetY = size.height * (1f - (targetMinutes / maxDur))
                    drawLine(
                        color = targetLineColor,
                        start = Offset(0f, targetY),
                        end = Offset(size.width, targetY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                    val count = summary.bars.size.coerceAtLeast(1)
                    val slotW = size.width / count
                    val barW = (slotW * 0.65f).coerceIn(6f, 36f)
                    summary.bars.forEachIndexed { idx, log ->
                        val frac = (log.durationMinutes / maxDur).coerceIn(0.04f, 1f)
                        val barH = size.height * frac
                        val x = idx * slotW + (slotW - barW) / 2f
                        drawRoundRect(
                            color = if (log.durationMinutes >= targetMinutes) metColor else shortColor,
                            topLeft = Offset(x, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
                Text(
                    text = "${summary.nightsCount} logged night${if (summary.nightsCount == 1) "" else "s"} • Dashed line = ${SleepCalculator.formatDuration(targetMinutes)} target",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SleepKpiPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
    }
}
