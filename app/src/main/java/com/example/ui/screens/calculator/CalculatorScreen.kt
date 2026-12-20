package com.example.ui.screens.calculator

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.V402Repository
import com.example.domain.calculator.CalculatorEngine
import com.example.domain.calculator.DateTimeCalculatorEngine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

private enum class CalcTab(val label: String) {
    STANDARD("Calc / Sci"),
    AGE("Age"),
    DATES("Dates"),
    DURATION("Duration")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    profileId: Long,
    repository: V402Repository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val history by repository.getCalculatorHistoryFlow(profileId).collectAsStateWithLifecycle(initialValue = emptyList())
    var selectedTab by remember { mutableStateOf(CalcTab.STANDARD) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Multi-Mode Calculator") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize().testTag("calculator_screen")
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            TabRow(selectedTabIndex = selectedTab.ordinal) {
                CalcTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = { Text(tab.label) }
                    )
                }
            }

            when (selectedTab) {
                CalcTab.STANDARD -> StandardScientificTab(
                    history = history.filter { it.mode == "STANDARD" || it.mode == "SCIENTIFIC" },
                    onSaveHistory = { expr, res ->
                        scope.launch { repository.saveCalculatorHistory(profileId, "SCIENTIFIC", expr, res) }
                    },
                    onDeleteHistory = { id -> scope.launch { repository.deleteCalculatorHistory(id) } }
                )
                CalcTab.AGE -> AgeCalculatorTab()
                CalcTab.DATES -> DateToolsTab()
                CalcTab.DURATION -> DurationToolsTab()
            }
        }
    }
}

@Composable
private fun StandardScientificTab(
    history: List<com.example.data.local.entities.CalculatorHistoryEntity>,
    onSaveHistory: (String, String) -> Unit,
    onDeleteHistory: (Long) -> Unit
) {
    var expression by remember { mutableStateOf("") }
    var useDegrees by remember { mutableStateOf(true) }
    val preview = remember(expression, useDegrees) {
        if (expression.isBlank()) null else CalculatorEngine.evaluate(expression, useDegrees)
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                OutlinedTextField(
                    value = expression,
                    onValueChange = { expression = it },
                    label = { Text("Expression") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = useDegrees,
                        onClick = { useDegrees = !useDegrees },
                        label = { Text(if (useDegrees) "DEG" else "RAD") }
                    )
                    Text(
                        text = when (preview) {
                            is CalculatorEngine.CalcResult.Success -> "= ${preview.formatted}"
                            is CalculatorEngine.CalcResult.Error -> preview.message
                            null -> ""
                        },
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (preview is CalculatorEngine.CalcResult.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("sin(", "cos(", "tan(", "sqrt(", "log(", "ln(", "pi", "e", "(", ")", "^", "%").forEach { token ->
                FilledTonalButton(onClick = { expression += token }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(token)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        val rows = listOf(
            listOf("7", "8", "9", "/"),
            listOf("4", "5", "6", "*"),
            listOf("1", "2", "3", "-"),
            listOf("0", ".", "C", "+")
        )
        rows.forEach { r ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                r.forEach { key ->
                    OutlinedButton(
                        onClick = { if (key == "C") expression = "" else expression += key },
                        modifier = Modifier.weight(1f)
                    ) { Text(key, fontSize = 18.sp) }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Button(
            enabled = preview is CalculatorEngine.CalcResult.Success,
            onClick = {
                val ok = preview as? CalculatorEngine.CalcResult.Success ?: return@Button
                onSaveHistory(expression, ok.formatted)
                expression = ok.formatted
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("= Calculate & Save History") }

        Spacer(Modifier.height(10.dp))
        Text("History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(history, key = { it.id }) { h ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(h.expression, style = MaterialTheme.typography.bodySmall)
                            Text("= ${h.result}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        TextButton(onClick = { expression = h.result }) { Text("Use") }
                        IconButton(onClick = { onDeleteHistory(h.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete history")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgeCalculatorTab() {
    var birthText by remember { mutableStateOf("2000-01-01") }
    var asOfText by remember { mutableStateOf(LocalDate.now().toString()) }
    val result = remember(birthText, asOfText) {
        runCatching {
            DateTimeCalculatorEngine.calculateAge(LocalDate.parse(birthText.trim()), LocalDate.parse(asOfText.trim()))
        }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = birthText, onValueChange = { birthText = it }, label = { Text("Birth Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = asOfText, onValueChange = { asOfText = it }, label = { Text("As Of Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        result.onSuccess { age ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${age.years} yrs, ${age.months} mos, ${age.days} days", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Total Days: ${age.totalDays}")
                    Text("Total Weeks: ${age.totalWeeks}")
                    Text("Next Birthday: ${age.nextBirthdayDate} (${age.daysUntilNextBirthday} days)")
                }
            }
        }.onFailure {
            Text(it.message ?: "Invalid date", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun DateToolsTab() {
    var startText by remember { mutableStateOf(LocalDate.now().toString()) }
    var endText by remember { mutableStateOf(LocalDate.now().plusDays(14).toString()) }
    var inclusive by remember { mutableStateOf(false) }
    var addDays by remember { mutableStateOf("0") }
    var addWeeks by remember { mutableStateOf("0") }
    var addMonths by remember { mutableStateOf("1") }

    val diffRes = remember(startText, endText, inclusive) {
        runCatching { DateTimeCalculatorEngine.calculateDateDifference(LocalDate.parse(startText.trim()), LocalDate.parse(endText.trim()), inclusive) }
    }
    val addRes = remember(startText, addDays, addWeeks, addMonths) {
        runCatching {
            DateTimeCalculatorEngine.addToDate(
                LocalDate.parse(startText.trim()),
                days = addDays.toLongOrNull() ?: 0L,
                weeks = addWeeks.toLongOrNull() ?: 0L,
                months = addMonths.toLongOrNull() ?: 0L
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = startText, onValueChange = { startText = it }, label = { Text("Start Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = endText, onValueChange = { endText = it }, label = { Text("End Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        FilterChip(selected = inclusive, onClick = { inclusive = !inclusive }, label = { Text("Include End Date") })
        diffRes.onSuccess { d ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Total Days: ${d.totalDays} (${d.weeks}w ${d.remainderDays}d)", fontWeight = FontWeight.Bold)
                    Text("Business Days (Mon–Fri): ${d.businessDays}")
                }
            }
        }
        HorizontalDivider()
        Text("Date Addition / Subtraction", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = addDays, onValueChange = { addDays = it }, label = { Text("Days") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = addWeeks, onValueChange = { addWeeks = it }, label = { Text("Weeks") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = addMonths, onValueChange = { addMonths = it }, label = { Text("Months") }, modifier = Modifier.weight(1f))
        }
        addRes.onSuccess { target ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Text("Result Date: $target", modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DurationToolsTab() {
    var startTimeText by remember { mutableStateOf("22:00") }
    var endTimeText by remember { mutableStateOf("06:30") }
    var chainInput by remember { mutableStateOf("+90, -15, +45") }

    val shiftMinutes = remember(startTimeText, endTimeText) {
        runCatching { DateTimeCalculatorEngine.calculateTimeDurationMinutes(LocalTime.parse(startTimeText.trim()), LocalTime.parse(endTimeText.trim()), true) }
    }
    val chainedMinutes = remember(chainInput) {
        val parts = chainInput.split(",").mapNotNull { it.trim().toLongOrNull() }
        DateTimeCalculatorEngine.chainDurationsMinutes(parts)
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Time Duration (Overnight Shifts Supported)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = startTimeText, onValueChange = { startTimeText = it }, label = { Text("Start (HH:mm)") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = endTimeText, onValueChange = { endTimeText = it }, label = { Text("End (HH:mm)") }, modifier = Modifier.weight(1f))
        }
        shiftMinutes.onSuccess { mins ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Text("Duration: ${DateTimeCalculatorEngine.formatDurationMinutes(mins)} ($mins min)", modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
            }
        }
        HorizontalDivider()
        Text("Chained Duration Add / Subtract (minutes)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = chainInput, onValueChange = { chainInput = it }, label = { Text("e.g. +90, -15, +45") }, modifier = Modifier.fillMaxWidth())
        Card(modifier = Modifier.fillMaxWidth()) {
            Text("Total: ${DateTimeCalculatorEngine.formatDurationMinutes(chainedMinutes)} ($chainedMinutes min)", modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
        }
    }
}
