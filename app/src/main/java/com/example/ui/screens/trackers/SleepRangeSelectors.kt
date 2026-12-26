package com.example.ui.screens.trackers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SleepSelectorMode(val label: String) {
    BLOCK_VIEW("Block View"),
    TIMELINE_VIEW("Timeline Chart")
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
    targetMinutes: Int = 480
): SleepTrendsSummary? {
    if (logs.isEmpty()) return null
    val cutoff = LocalDate.now().minusDays(windowDays.toLong() - 1L).toString()
    val filtered = logs
        .filter { it.dateIso >= cutoff }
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
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(SleepSelectorMode.BLOCK_VIEW) }
    var inspectedBlock by remember(activeBlocks) { mutableStateOf<ActiveScreenBlock?>(null) }
    val bedIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(bedOffsetMinutes)
    val wakeIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(wakeOffsetMinutes)
    val inBedMin = (wakeOffsetMinutes - bedOffsetMinutes).coerceAtLeast(0)
    val overlap = remember(activeBlocks, bedOffsetMinutes, wakeOffsetMinutes) {
        computeAwakeOverlap(activeBlocks, bedOffsetMinutes, wakeOffsetMinutes)
    }
    val netSleepMin = (inBedMin - overlap.awakeMinutes).coerceAtLeast(0)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Mode switcher + Time in Bed vs Net Sleep summary
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SleepSelectorMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m.label, fontSize = 11.sp) }
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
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
        }

        if (mode == SleepSelectorMode.BLOCK_VIEW) {
            CalendarBlockSleepSelector(
                activeBlocks = activeBlocks,
                bedOffsetMinutes = bedOffsetMinutes,
                wakeOffsetMinutes = wakeOffsetMinutes,
                inspectedBlock = inspectedBlock,
                onInspectBlock = { inspectedBlock = it },
                onRangeChange = onRangeChange
            )
        } else {
            HorizontalTimelineSleepSelector(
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

        // Quick -5m / +5m nudge controls for precision
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Bed: $bedIso", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = { onRangeChange((bedOffsetMinutes - 5).coerceAtLeast(0), wakeOffsetMinutes) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(26.dp)
                    ) { Text("-5m", fontSize = 10.sp) }
                    OutlinedButton(
                        onClick = { onRangeChange((bedOffsetMinutes + 5).coerceAtMost(wakeOffsetMinutes - 15), wakeOffsetMinutes) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(26.dp)
                    ) { Text("+5m", fontSize = 10.sp) }
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Wake: $wakeIso", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = { onRangeChange(bedOffsetMinutes, (wakeOffsetMinutes - 5).coerceAtLeast(bedOffsetMinutes + 15)) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(26.dp)
                    ) { Text("-5m", fontSize = 10.sp) }
                    OutlinedButton(
                        onClick = { onRangeChange(bedOffsetMinutes, (wakeOffsetMinutes + 5).coerceAtMost(UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES)) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(26.dp)
                    ) { Text("+5m", fontSize = 10.sp) }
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
                            if (draggingBed) {
                                onRangeChange(snapped.coerceAtMost(wakeOffsetMinutes - 15), wakeOffsetMinutes)
                            } else {
                                onRangeChange(bedOffsetMinutes, snapped.coerceAtLeast(bedOffsetMinutes + 15))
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
                        "vs 8h",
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
                    text = "${summary.nightsCount} logged night${if (summary.nightsCount == 1) "" else "s"} • Dashed line = 8h target",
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
