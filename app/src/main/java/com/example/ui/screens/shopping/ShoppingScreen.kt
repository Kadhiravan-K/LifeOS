package com.example.ui.screens.shopping

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entities.ShoppingItemEntity
import com.example.data.local.entities.ShoppingListEntity
import com.example.data.repository.V402Repository
import com.example.domain.shopping.ShoppingCalculator
import com.example.domain.shopping.ShoppingCategory
import com.example.domain.shopping.ShoppingPriority
import com.example.domain.shopping.ShoppingSortMode
import com.example.domain.shopping.ShoppingUnit
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingScreen(
    profileId: Long,
    repository: V402Repository,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val lists by repository.getShoppingListsFlow(profileId).collectAsStateWithLifecycle(initialValue = emptyList())
    var selectedListId by remember(profileId) { mutableStateOf<Long?>(null) }

    LaunchedEffect(lists) {
        if (lists.isNotEmpty() && lists.none { it.id == selectedListId }) {
            selectedListId = lists.first().id
        } else if (lists.isEmpty()) {
            selectedListId = null
        }
    }

    val activeList = lists.firstOrNull { it.id == selectedListId }
    val items by (if (activeList != null) {
        repository.getShoppingItemsForListFlow(profileId, activeList.id)
    } else {
        repository.getAllShoppingItemsFlow(profileId)
    }).collectAsStateWithLifecycle(initialValue = emptyList())

    var priorityFilter by remember { mutableStateOf<ShoppingPriority?>(null) }
    var categoryFilter by remember { mutableStateOf<ShoppingCategory?>(null) }
    var showOnlyPending by remember { mutableStateOf<Boolean?>(null) }
    var sortMode by remember { mutableStateOf(ShoppingSortMode.PRIORITY) }
    var searchQuery by remember { mutableStateOf("") }
    var quickAddText by remember { mutableStateOf("") }
    var showClearPurchasedDialog by remember { mutableStateOf(false) }

    var showListDialog by remember { mutableStateOf(false) }
    var editingList by remember { mutableStateOf<ShoppingListEntity?>(null) }
    var showItemDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }
    var partialPurchaseItem by remember { mutableStateOf<ShoppingItemEntity?>(null) }

    val displayedItems = remember(items, priorityFilter, categoryFilter, showOnlyPending, sortMode, searchQuery) {
        val base = ShoppingCalculator.filterAndSort(items, priorityFilter, categoryFilter, showOnlyPending, sortMode)
        val q = searchQuery.trim()
        if (q.isBlank()) base
        else base.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.store.contains(q, ignoreCase = true) ||
                it.notes.contains(q, ignoreCase = true) ||
                ShoppingCalculator.formatCategory(it).contains(q, ignoreCase = true)
        }
    }
    val categoryTotals = remember(items) {
        items.groupBy { ShoppingCategory.fromString(it.category) }
            .mapValues { (_, list) -> list.sumOf { ShoppingCalculator.estimatedLineTotal(it) } }
            .filterValues { it > 0.0 }
            .entries.sortedByDescending { it.value }
    }
    val hasActiveFilters = priorityFilter != null || categoryFilter != null || showOnlyPending != null || searchQuery.isNotBlank()
    val summary = remember(items, activeList) {
        ShoppingCalculator.calculateSummary(items, activeList?.budgetLimit)
    }
    val currency = activeList?.currency ?: "₹"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shopping & Purchase Planner") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { editingList = null; showListDialog = true }) {
                        Text("+ List")
                    }
                }
            )
        },
        floatingActionButton = {
            if (activeList != null) {
                ExtendedFloatingActionButton(
                    onClick = { editingItem = null; showItemDialog = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Add Item") },
                    modifier = Modifier.testTag("shopping_add_item_fab")
                )
            }
        },
        modifier = modifier.fillMaxSize().testTag("shopping_screen")
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            if (lists.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.ShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("No shopping lists yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Create a list such as Weekly Groceries or Monthly Essentials.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { editingList = null; showListDialog = true }) {
                            Text("Create Shopping List")
                        }
                    }
                }
                return@Scaffold
            }

            // List selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                lists.forEach { list ->
                    FilterChip(
                        selected = list.id == activeList?.id,
                        onClick = { selectedListId = list.id },
                        label = { Text(list.name) }
                    )
                }
                if (activeList != null) {
                    IconButton(onClick = { editingList = activeList; showListDialog = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit list")
                    }
                }
            }

            // Summary & budget card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (summary.isOverBudget) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ),
                border = if (summary.isOverBudget) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SummaryStat("Total", "${summary.totalItems}")
                        SummaryStat("Purchased", "${summary.purchasedItems}")
                        SummaryStat("Pending", "${summary.pendingItems}")
                        SummaryStat("High Pri.", "${summary.highPriorityPendingCount}")
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Est: $currency${formatMoney(summary.estimatedTotal)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Spent: $currency${formatMoney(summary.actualTotalSpent)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                    summary.budgetLimit?.let { limit ->
                        val frac = if (limit > 0) (summary.actualTotalSpent / limit).toFloat().coerceIn(0f, 1f) else 0f
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = if (summary.isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (summary.isOverBudget) {
                                Icon(Icons.Filled.Warning, contentDescription = "Over budget", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = if (summary.isOverBudget) {
                                    "Over budget by $currency${formatMoney(-(summary.budgetRemaining ?: 0.0))}"
                                } else {
                                    "Remaining: $currency${formatMoney(summary.budgetRemaining ?: 0.0)} of $currency${formatMoney(limit)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (summary.isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (categoryTotals.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            categoryTotals.forEach { (cat, total) ->
                                AssistChip(
                                    onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                                    label = { Text("${cat.emoji} $currency${formatMoney(total)}", fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Quick Add Item row
            if (activeList != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickAddText,
                        onValueChange = { quickAddText = it },
                        placeholder = { Text("Quick add item…") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("shopping_quick_add_input")
                    )
                    FilledTonalIconButton(
                        enabled = quickAddText.isNotBlank(),
                        onClick = {
                            val name = quickAddText.trim()
                            quickAddText = ""
                            scope.launch {
                                repository.saveShoppingItem(
                                    ShoppingItemEntity(
                                        profileId = profileId,
                                        listId = activeList.id,
                                        name = name
                                    )
                                )
                            }
                        },
                        modifier = Modifier.testTag("shopping_quick_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Quick add item")
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            // Live search + Clear Purchased action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search items, store, category…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("shopping_search_input")
                )
                if (summary.purchasedItems > 0) {
                    IconButton(onClick = { showClearPurchasedDialog = true }) {
                        Icon(
                            Icons.Filled.DeleteSweep,
                            contentDescription = "Clear purchased items",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (hasActiveFilters) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {
                        priorityFilter = null
                        categoryFilter = null
                        showOnlyPending = null
                        searchQuery = ""
                    }) {
                        Text("Clear Filters", fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Filters & Sort row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = showOnlyPending == null,
                    onClick = { showOnlyPending = null },
                    label = { Text("All") }
                )
                FilterChip(
                    selected = showOnlyPending == false,
                    onClick = { showOnlyPending = false },
                    label = { Text("Pending") }
                )
                FilterChip(
                    selected = showOnlyPending == true,
                    onClick = { showOnlyPending = true },
                    label = { Text("Purchased") }
                )
                ShoppingSortMode.entries.forEach { mode ->
                    FilterChip(
                        selected = sortMode == mode,
                        onClick = { sortMode = mode },
                        label = { Text("Sort: ${mode.label}") }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShoppingPriority.entries.forEach { p ->
                    FilterChip(
                        selected = priorityFilter == p,
                        onClick = { priorityFilter = if (priorityFilter == p) null else p },
                        label = { Text(p.label) }
                    )
                }
                ShoppingCategory.entries.forEach { c ->
                    FilterChip(
                        selected = categoryFilter == c,
                        onClick = { categoryFilter = if (categoryFilter == c) null else c },
                        label = { Text("${c.emoji} ${c.label}") }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            if (displayedItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        "No items match current filter.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().weight(1f),
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(displayedItems, key = { _, it -> it.id }) { idx, item ->
                        ShoppingItemCard(
                            item = item,
                            currency = currency,
                            canMoveUp = idx > 0,
                            canMoveDown = idx < displayedItems.lastIndex,
                            onTogglePurchased = { checked ->
                                scope.launch { repository.toggleShoppingItemPurchased(item.id, checked) }
                            },
                            onPartialPurchase = { partialPurchaseItem = item },
                            onEdit = { editingItem = item; showItemDialog = true },
                            onDelete = { scope.launch { repository.deleteShoppingItem(item.id) } },
                            onMoveUp = {
                                scope.launch {
                                    val prev = displayedItems[idx - 1]
                                    repository.saveShoppingItem(item.copy(orderIndex = prev.orderIndex - 1))
                                }
                            },
                            onMoveDown = {
                                scope.launch {
                                    val next = displayedItems[idx + 1]
                                    repository.saveShoppingItem(item.copy(orderIndex = next.orderIndex + 1))
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showListDialog) {
        ShoppingListDialog(
            existing = editingList,
            profileId = profileId,
            onDismiss = { showListDialog = false },
            onSave = { list ->
                scope.launch {
                    val id = repository.saveShoppingList(list)
                    selectedListId = id
                    showListDialog = false
                }
            },
            onDelete = editingList?.let { existing ->
                {
                    scope.launch {
                        repository.deleteShoppingList(existing.id)
                        showListDialog = false
                    }
                }
            }
        )
    }

    if (showItemDialog && activeList != null) {
        ShoppingItemDialog(
            existing = editingItem,
            profileId = profileId,
            listId = activeList.id,
            onDismiss = { showItemDialog = false },
            onSave = { item ->
                scope.launch {
                    repository.saveShoppingItem(item)
                    showItemDialog = false
                }
            }
        )
    }

    partialPurchaseItem?.let { item ->
        PartialPurchaseDialog(
            item = item,
            currency = currency,
            onDismiss = { partialPurchaseItem = null },
            onConfirm = { boughtQty, actualUnitPrice ->
                scope.launch {
                    repository.recordPartialShoppingPurchase(item.id, boughtQty, actualUnitPrice)
                    partialPurchaseItem = null
                }
            }
        )
    }

    if (showClearPurchasedDialog) {
        val purchasedIds = items.filter { it.isPurchased }.map { it.id }
        AlertDialog(
            onDismissRequest = { showClearPurchasedDialog = false },
            title = { Text("Clear Purchased Items?") },
            text = { Text("Remove ${purchasedIds.size} purchased item(s) from this list? Pending items will be kept.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        purchasedIds.forEach { repository.deleteShoppingItem(it) }
                        showClearPurchasedDialog = false
                    }
                }) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearPurchasedDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SummaryStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ShoppingItemCard(
    item: ShoppingItemEntity,
    currency: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onTogglePurchased: (Boolean) -> Unit,
    onPartialPurchase: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val estTotal = ShoppingCalculator.estimatedLineTotal(item)
    val actTotal = ShoppingCalculator.actualLineTotal(item)
    val unitLabel = ShoppingCalculator.formatUnit(item)
    val catLabel = ShoppingCalculator.formatCategory(item)
    val catEmoji = ShoppingCategory.fromString(item.category).emoji

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isPurchased) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = item.isPurchased,
                    onCheckedChange = onTogglePurchased
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (item.isPurchased) TextDecoration.LineThrough else null
                    )
                    Text(
                        text = "$catEmoji $catLabel • ${item.priority} • ${formatQty(item.purchasedQuantity)}/${formatQty(item.quantity)} $unitLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (item.store.isNotBlank() || !item.targetDateIso.isNullOrBlank()) {
                        Text(
                            text = listOfNotNull(
                                item.store.takeIf { it.isNotBlank() },
                                item.targetDateIso?.takeIf { it.isNotBlank() }?.let { "Due: $it" }
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$currency${formatMoney(estTotal)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (actTotal > 0.0) {
                        val diff = actTotal - estTotal
                        val diffText = when {
                            diff > 0.01 -> " (+$currency${formatMoney(diff)})"
                            diff < -0.01 -> " (-$currency${formatMoney(-diff)})"
                            else -> ""
                        }
                        Text(
                            text = "Paid $currency${formatMoney(actTotal)}$diffText",
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                diff > 0.01 -> MaterialTheme.colorScheme.error
                                diff < -0.01 -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.secondary
                            }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onPartialPurchase) {
                    Text("Partial / Price", fontSize = 12.sp)
                }
                if (canMoveUp) {
                    IconButton(onClick = onMoveUp, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                    }
                }
                if (canMoveDown) {
                    IconButton(onClick = onMoveDown, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit item", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete item", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ShoppingListDialog(
    existing: ShoppingListEntity?,
    profileId: Long,
    onDismiss: () -> Unit,
    onSave: (ShoppingListEntity) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var budgetText by remember { mutableStateOf(existing?.budgetLimit?.toString() ?: "") }
    var currency by remember { mutableStateOf(existing?.currency ?: "₹") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Shopping List" else "Edit Shopping List") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("List Name") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description (optional)") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it },
                        label = { Text("Budget (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { if (it.length <= 3) currency = it },
                        label = { Text("Cur.") },
                        modifier = Modifier.width(72.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val budget = budgetText.trim().toDoubleOrNull()?.takeIf { it >= 0.0 }
                    onSave(
                        (existing ?: ShoppingListEntity(profileId = profileId, name = name.trim())).copy(
                            name = name.trim(),
                            description = description.trim(),
                            budgetLimit = budget,
                            currency = currency.ifBlank { "₹" }
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun ShoppingItemDialog(
    existing: ShoppingItemEntity?,
    profileId: Long,
    listId: Long,
    onDismiss: () -> Unit,
    onSave: (ShoppingItemEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(ShoppingCategory.fromString(existing?.category)) }
    var customCategory by remember { mutableStateOf(existing?.customCategory ?: "") }
    var priority by remember { mutableStateOf(ShoppingPriority.fromString(existing?.priority)) }
    var qtyText by remember { mutableStateOf(existing?.quantity?.toString() ?: "1") }
    var unit by remember { mutableStateOf(ShoppingUnit.fromString(existing?.unit)) }
    var customUnit by remember { mutableStateOf(existing?.customUnit ?: "") }
    var estPriceText by remember { mutableStateOf(existing?.estimatedUnitPrice?.toString() ?: "0") }
    var store by remember { mutableStateOf(existing?.store ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var targetDateIso by remember { mutableStateOf(existing?.targetDateIso ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Shopping Item" else "Edit Item") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item Name") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description (optional)") })

                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShoppingCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text("${c.emoji} ${c.label}") })
                    }
                }
                if (category == ShoppingCategory.CUSTOM) {
                    OutlinedTextField(value = customCategory, onValueChange = { customCategory = it }, label = { Text("Custom Category") }, singleLine = true)
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShoppingPriority.entries.forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Quantity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = estPriceText,
                        onValueChange = { estPriceText = it },
                        label = { Text("Est. Unit Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Unit", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShoppingUnit.entries.forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u.label) })
                    }
                }
                if (unit == ShoppingUnit.CUSTOM) {
                    OutlinedTextField(value = customUnit, onValueChange = { customUnit = it }, label = { Text("Custom Unit") }, singleLine = true)
                }

                OutlinedTextField(value = store, onValueChange = { store = it }, label = { Text("Store (optional)") }, singleLine = true)
                OutlinedTextField(value = targetDateIso, onValueChange = { targetDateIso = it }, label = { Text("Target Date YYYY-MM-DD") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") })
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val qty = qtyText.toDoubleOrNull()?.coerceAtLeast(0.01) ?: 1.0
                    val est = estPriceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onSave(
                        (existing ?: ShoppingItemEntity(profileId = profileId, listId = listId, name = name.trim())).copy(
                            name = name.trim(),
                            description = description.trim(),
                            category = category.name,
                            customCategory = customCategory.trim(),
                            priority = priority.name,
                            quantity = qty,
                            unit = unit.name,
                            customUnit = customUnit.trim(),
                            estimatedUnitPrice = est,
                            store = store.trim(),
                            notes = notes.trim(),
                            targetDateIso = targetDateIso.trim().takeIf { it.isNotBlank() }
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PartialPurchaseDialog(
    item: ShoppingItemEntity,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (purchasedQty: Double, actualUnitPrice: Double?) -> Unit
) {
    var boughtQtyText by remember { mutableStateOf(item.purchasedQuantity.takeIf { it > 0 }?.toString() ?: item.quantity.toString()) }
    var actualPriceText by remember { mutableStateOf((item.actualUnitPrice ?: item.estimatedUnitPrice).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Purchase: ${item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Target qty: ${formatQty(item.quantity)} ${ShoppingCalculator.formatUnit(item)} • Est: $currency${formatMoney(item.estimatedUnitPrice)}/unit",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = boughtQtyText,
                    onValueChange = { boughtQtyText = it },
                    label = { Text("Purchased Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = actualPriceText,
                    onValueChange = { actualPriceText = it },
                    label = { Text("Actual Unit Price ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = boughtQtyText.toDoubleOrNull() ?: 0.0
                    val price = actualPriceText.toDoubleOrNull()?.takeIf { it >= 0.0 }
                    onConfirm(qty, price)
                }
            ) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatMoney(value: Double): String = String.format(Locale.US, "%.2f", value)
private fun formatQty(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString()
    else String.format(Locale.US, "%.2f", value)
