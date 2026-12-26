package com.example.ui.screens.trackers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.tracker.ActiveScreenBlock
import com.example.domain.tracker.SleepCalculator
import com.example.domain.tracker.UsageStatsSleepEstimator
import kotlin.math.roundToInt

enum class SleepSelectorMode(val label: String) {
    BLOCK_VIEW("Block View"),
    TIMELINE_VIEW("Timeline Chart")
}

/**
 * Dual-mode visual sleep range selector showing overnight phone screen-on blocks
 * (20:00 → 12:00) so brief midnight phone checks don't ruin your sleep log.
 * Users can pick either:
 * 1. Block View — Google Calendar-style vertical schedule with draggable Bed/Wake handles
 * 2. Timeline Chart — horizontal bar chart with a RangeSlider to adjust Bed/Wake times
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
    val bedIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(bedOffsetMinutes)
    val wakeIso = UsageStatsSleepEstimator.offsetMinutesToTimeIso(wakeOffsetMinutes)
    val durationMin = (wakeOffsetMinutes - bedOffsetMinutes).coerceAtLeast(0)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Text(
                text = SleepCalculator.formatDuration(durationMin),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (mode == SleepSelectorMode.BLOCK_VIEW) {
            CalendarBlockSleepSelector(
                activeBlocks = activeBlocks,
                bedOffsetMinutes = bedOffsetMinutes,
                wakeOffsetMinutes = wakeOffsetMinutes,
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Bed: $bedIso", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text("Screen-on: orange • Sleep: blue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Wake: $wakeIso", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CalendarBlockSleepSelector(
    activeBlocks: List<ActiveScreenBlock>,
    bedOffsetMinutes: Int,
    wakeOffsetMinutes: Int,
    onRangeChange: (Int, Int) -> Unit
) {
    val totalMin = UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES.toFloat()
    val heightDp = 240.dp
    val density = LocalDensity.current
    val heightPx = with(density) { heightDp.toPx() }
    val sleepColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    val handleColor = MaterialTheme.colorScheme.primary
    val screenColor = MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    Row(modifier = Modifier.fillMaxWidth().height(heightDp)) {
        // Hour labels column (20:00 -> 12:00)
        Column(
            modifier = Modifier.width(44.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("20:00", "00:00", "04:00", "08:00", "12:00").forEach { lbl ->
                Text(lbl, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                .pointerInput(bedOffsetMinutes, wakeOffsetMinutes, heightPx) {
                    var draggingBed = true
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            val bedY = (bedOffsetMinutes / totalMin) * heightPx
                            val wakeY = (wakeOffsetMinutes / totalMin) * heightPx
                            draggingBed = kotlin.math.abs(startOffset.y - bedY) <= kotlin.math.abs(startOffset.y - wakeY)
                        },
                        onVerticalDrag = { change, _ ->
                            val tappedMin = ((change.position.y / heightPx) * totalMin)
                                .roundToInt()
                                .coerceIn(0, UsageStatsSleepEstimator.WINDOW_TOTAL_MINUTES)
                            // Snap to 5-minute increments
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
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Hour guide lines (every 4 hours)
                for (i in 0..4) {
                    val y = size.height * (i / 4f)
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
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
                    drawRect(
                        color = screenColor,
                        topLeft = Offset(size.width * 0.65f, sY),
                        size = Size(size.width * 0.30f, (eY - sY).coerceAtLeast(4f))
                    )
                }
                // Draggable handle bars
                drawLine(handleColor, Offset(0f, bedY), Offset(size.width, bedY), strokeWidth = 6f)
                drawCircle(handleColor, radius = 10f, center = Offset(size.width * 0.15f, bedY))
                drawLine(handleColor, Offset(0f, wakeY), Offset(size.width, wakeY), strokeWidth = 6f)
                drawCircle(handleColor, radius = 10f, center = Offset(size.width * 0.85f, wakeY))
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
            listOf("20:00", "00:00", "04:00", "08:00", "12:00").forEach {
                Text(it, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
