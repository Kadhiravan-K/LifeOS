package com.example.domain.shopping

import com.example.data.local.entities.ShoppingItemEntity
import com.example.data.local.entities.ShoppingListEntity

enum class ShoppingCategory(val label: String, val emoji: String) {
    GROCERIES("Groceries", "🥦"),
    HOUSEHOLD("Household", "🏠"),
    ELECTRONICS("Electronics", "💻"),
    CLOTHING("Clothing", "👕"),
    PERSONAL_CARE("Personal Care", "🧴"),
    MEDICINE("Medicine", "💊"),
    CUSTOM("Custom", "📦");

    companion object {
        fun fromString(raw: String?): ShoppingCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOM
    }
}

enum class ShoppingPriority(val label: String, val rank: Int) {
    URGENT("Urgent", 0),
    HIGH("High", 1),
    MEDIUM("Medium", 2),
    LOW("Low", 3);

    companion object {
        fun fromString(raw: String?): ShoppingPriority =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

enum class ShoppingUnit(val label: String) {
    PIECES("pcs"),
    KG("kg"),
    GRAMS("g"),
    LITRES("L"),
    ML("ml"),
    PACKS("packs"),
    BOXES("boxes"),
    CUSTOM("custom");

    companion object {
        fun fromString(raw: String?): ShoppingUnit =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PIECES
    }
}

enum class ShoppingSortMode(val label: String) {
    PRIORITY("Priority"),
    NAME("Item Name"),
    ESTIMATED_PRICE("Estimated Price")
}

data class ShoppingSummary(
    val totalItems: Int,
    val purchasedItems: Int,
    val pendingItems: Int,
    val estimatedTotal: Double,
    val actualTotalSpent: Double,
    val budgetLimit: Double?,
    val budgetRemaining: Double?,
    val isOverBudget: Boolean,
    val highPriorityPendingCount: Int
)

object ShoppingCalculator {

    fun estimatedLineTotal(item: ShoppingItemEntity): Double {
        return (item.quantity.coerceAtLeast(0.0)) * (item.estimatedUnitPrice.coerceAtLeast(0.0))
    }

    fun actualLineTotal(item: ShoppingItemEntity): Double {
        val qtyPurchased = when {
            item.isPurchased && item.purchasedQuantity <= 0.0 -> item.quantity
            else -> item.purchasedQuantity
        }.coerceAtLeast(0.0)
        if (qtyPurchased <= 0.0) return 0.0
        val unitPrice = (item.actualUnitPrice ?: item.estimatedUnitPrice).coerceAtLeast(0.0)
        return qtyPurchased * unitPrice
    }

    fun calculateSummary(
        items: List<ShoppingItemEntity>,
        budgetLimit: Double?
    ): ShoppingSummary {
        val purchasedCount = items.count { it.isPurchased }
        val pendingCount = items.size - purchasedCount
        val estimatedTotal = items.sumOf { estimatedLineTotal(it) }
        val actualSpent = items.sumOf { actualLineTotal(it) }
        val remaining = budgetLimit?.let { it - actualSpent }
        val isOverBudget = remaining != null && remaining < 0.0
        val highPending = items.count {
            !it.isPurchased && (
                ShoppingPriority.fromString(it.priority) == ShoppingPriority.URGENT ||
                    ShoppingPriority.fromString(it.priority) == ShoppingPriority.HIGH
                )
        }
        return ShoppingSummary(
            totalItems = items.size,
            purchasedItems = purchasedCount,
            pendingItems = pendingCount,
            estimatedTotal = estimatedTotal,
            actualTotalSpent = actualSpent,
            budgetLimit = budgetLimit,
            budgetRemaining = remaining,
            isOverBudget = isOverBudget,
            highPriorityPendingCount = highPending
        )
    }

    fun filterAndSort(
        items: List<ShoppingItemEntity>,
        priorityFilter: ShoppingPriority? = null,
        categoryFilter: ShoppingCategory? = null,
        purchasedFilter: Boolean? = null,
        sortMode: ShoppingSortMode = ShoppingSortMode.PRIORITY
    ): List<ShoppingItemEntity> {
        val filtered = items.filter { item ->
            (priorityFilter == null || ShoppingPriority.fromString(item.priority) == priorityFilter) &&
                (categoryFilter == null || ShoppingCategory.fromString(item.category) == categoryFilter) &&
                (purchasedFilter == null || item.isPurchased == purchasedFilter)
        }
        return when (sortMode) {
            ShoppingSortMode.PRIORITY -> filtered.sortedWith(
                compareBy<ShoppingItemEntity> { it.isPurchased }
                    .thenBy { ShoppingPriority.fromString(it.priority).rank }
                    .thenBy { it.orderIndex }
            )
            ShoppingSortMode.NAME -> filtered.sortedWith(
                compareBy<ShoppingItemEntity> { it.isPurchased }
                    .thenBy { it.name.lowercase() }
            )
            ShoppingSortMode.ESTIMATED_PRICE -> filtered.sortedWith(
                compareBy<ShoppingItemEntity> { it.isPurchased }
                    .thenByDescending { estimatedLineTotal(it) }
            )
        }
    }

    fun formatUnit(item: ShoppingItemEntity): String {
        val unit = ShoppingUnit.fromString(item.unit)
        return if (unit == ShoppingUnit.CUSTOM && item.customUnit.isNotBlank()) item.customUnit else unit.label
    }

    fun formatCategory(item: ShoppingItemEntity): String {
        val cat = ShoppingCategory.fromString(item.category)
        return if (cat == ShoppingCategory.CUSTOM && item.customCategory.isNotBlank()) item.customCategory else cat.label
    }

    /**
     * Partial purchase transition helper — preserves original quantity & unit price history.
     */
    fun applyPartialPurchase(
        item: ShoppingItemEntity,
        newlyPurchasedQty: Double,
        actualUnitPrice: Double? = item.actualUnitPrice,
        nowMillis: Long = System.currentTimeMillis()
    ): ShoppingItemEntity {
        val clamped = newlyPurchasedQty.coerceIn(0.0, item.quantity.coerceAtLeast(0.0))
        val fullyPurchased = clamped >= item.quantity && item.quantity > 0.0
        return item.copy(
            purchasedQuantity = clamped,
            actualUnitPrice = actualUnitPrice ?: item.actualUnitPrice,
            isPurchased = fullyPurchased,
            purchasedAt = if (fullyPurchased) nowMillis else item.purchasedAt,
            updatedAt = nowMillis
        )
    }

    fun defaultList(profileId: Long): ShoppingListEntity = ShoppingListEntity(
        profileId = profileId,
        name = "Weekly Groceries",
        description = "Daily essentials & groceries"
    )
}
