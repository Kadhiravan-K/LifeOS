package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared configurable retention selector reused by Trash Bin Recovery and
 * Scheduled Productivity Reports. Supports optional Indefinite (null) retention.
 */
@Composable
fun RetentionDurationSelector(
    retentionDays: Int?,
    onRetentionDaysChange: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Auto-delete retention period",
    allowIndefinite: Boolean = false,
    maxDays: Int = 365,
    tagPrefix: String = "retention"
) {
    val activeDays = retentionDays?.coerceIn(1, maxDays)

    Column(modifier = modifier.fillMaxWidth()) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            if (allowIndefinite) {
                FilterChip(
                    selected = activeDays == null,
                    onClick = { onRetentionDaysChange(null) },
                    label = { Text("Forever") },
                    modifier = Modifier.testTag("${tagPrefix}_indefinite_chip")
                )
            }
            listOf(
                7 to "1 Week",
                14 to "2 Weeks",
                30 to "1 Month",
                60 to "2 Months",
                90 to "3 Months",
                365 to "1 Year"
            ).forEach { (days, label) ->
                FilterChip(
                    selected = activeDays == days,
                    onClick = { onRetentionDaysChange(days) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("${tagPrefix}_preset_$days")
                )
            }
        }

        if (activeDays != null) {
            Spacer(modifier = Modifier.height(10.dp))

            var retentionUnit by remember(activeDays) {
                mutableStateOf(
                    when {
                        activeDays >= 365 && activeDays % 365 == 0 -> "Years"
                        activeDays >= 30 && activeDays % 30 == 0 -> "Months"
                        activeDays >= 7 && activeDays % 7 == 0 -> "Weeks"
                        else -> "Days"
                    }
                )
            }
            val multiplier = when (retentionUnit) {
                "Years" -> 365
                "Months" -> 30
                "Weeks" -> 7
                else -> 1
            }
            val displayedAmount = (activeDays / multiplier).coerceAtLeast(1)
            var retentionAmountText by remember(activeDays, retentionUnit) {
                mutableStateOf(displayedAmount.toString())
            }
            var showUnitDropdown by remember { mutableStateOf(false) }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalIconButton(
                    onClick = {
                        val currentAmt = retentionAmountText.toIntOrNull() ?: displayedAmount
                        val newAmt = (currentAmt - 1).coerceAtLeast(1)
                        onRetentionDaysChange((newAmt * multiplier).coerceIn(1, maxDays))
                    }
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease Retention")
                }

                OutlinedTextField(
                    value = retentionAmountText,
                    onValueChange = { input ->
                        val digits = input.filter { it.isDigit() }.take(4)
                        retentionAmountText = digits
                        val amt = digits.toIntOrNull()
                        if (amt != null && amt > 0) {
                            onRetentionDaysChange((amt * multiplier).coerceIn(1, maxDays))
                        }
                    },
                    label = { Text("Period") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )

                Box {
                    OutlinedButton(onClick = { showUnitDropdown = true }) {
                        Text(retentionUnit)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = showUnitDropdown,
                        onDismissRequest = { showUnitDropdown = false }
                    ) {
                        listOf("Days", "Weeks", "Months", "Years").forEach { unit ->
                            DropdownMenuItem(
                                text = { Text(unit) },
                                onClick = {
                                    retentionUnit = unit
                                    showUnitDropdown = false
                                    val amt = retentionAmountText.toIntOrNull() ?: 1
                                    val newMult = when (unit) {
                                        "Years" -> 365
                                        "Months" -> 30
                                        "Weeks" -> 7
                                        else -> 1
                                    }
                                    onRetentionDaysChange((amt * newMult).coerceIn(1, maxDays))
                                }
                            )
                        }
                    }
                }

                FilledTonalIconButton(
                    onClick = {
                        val currentAmt = retentionAmountText.toIntOrNull() ?: displayedAmount
                        val newAmt = currentAmt + 1
                        onRetentionDaysChange((newAmt * multiplier).coerceIn(1, maxDays))
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Increase Retention")
                }
            }
        } else {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Reports are kept indefinitely until deleted manually.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun formatRetentionSummary(retentionDays: Int?): String {
    return when {
        retentionDays == null -> "Indefinite (Forever)"
        retentionDays >= 365 && retentionDays % 365 == 0 -> {
            val y = retentionDays / 365
            if (y == 1) "1 Year" else "$y Years"
        }
        retentionDays >= 30 && retentionDays % 30 == 0 -> {
            val m = retentionDays / 30
            if (m == 1) "1 Month" else "$m Months"
        }
        retentionDays >= 7 && retentionDays % 7 == 0 -> {
            val w = retentionDays / 7
            if (w == 1) "1 Week" else "$w Weeks"
        }
        retentionDays == 1 -> "1 Day"
        else -> "$retentionDays Days"
    }
}
