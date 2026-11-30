package com.example.ui.viewmodel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.CustomCategory
import com.example.data.model.DefaultWalletIds
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.TransactionType
import com.example.data.model.WalletAccount
import com.example.data.model.WalletBalanceUi
import com.example.data.model.WalletKind
import com.example.data.model.resolveCategoryDisplay
import com.example.util.Formatters

enum class PeriodFilter(val label: String) {
    TODAY("Hari Ini"),
    YESTERDAY("Kemarin"),
    THIS_MONTH("Siklus Ini"),
    CUSTOM_RANGE("Rentang"),
    ALL("Semua")
}

enum class SummaryRange(val label: String) {
    LAST_7_DAYS("7 Hari"),
    THIS_MONTH("Siklus Ini"),
    ALL("Semua")
}

data class DailyTotalPoint(
    val dateKey: String,
    val dayLabel: String,
    val total: Long,
    val isToday: Boolean
)

data class CategoryBreakdown(
    val category: ExpenseCategory,
    val total: Long,
    val percentage: Float,
    val count: Int
)

data class FlexibleCategoryBreakdown(
    val key: String,
    val displayName: String,
    val icon: ImageVector,
    val accentColor: Color,
    val total: Long,
    val percentage: Float,
    val count: Int,
    val isCustom: Boolean
)

data class CategoryBudgetStatus(
    val category: ExpenseCategory,
    val limit: Long,
    val spentThisMonth: Long,
    val ratio: Float,
    val isOver: Boolean,
    val isNearLimit: Boolean
)

object FinanceAnalytics {

    fun buildWalletBalances(
        walletsFromDb: List<WalletAccount>,
        allTransactions: List<Expense>
    ): List<WalletBalanceUi> {
        val dbById = walletsFromDb.associateBy { it.id }

        val builtInDefs = listOf(
            Triple(DefaultWalletIds.CASH, "Tunai", WalletKind.CASH),
            Triple(DefaultWalletIds.BANK, "Rekening Bank", WalletKind.BANK),
            Triple(DefaultWalletIds.EWALLET, "E-Wallet / QRIS", WalletKind.EWALLET)
        )

        val builtInWallets = builtInDefs.map { (id, defaultName, defaultKind) ->
            val override = dbById[id]
            WalletAccount(
                id = id,
                name = override?.name?.takeIf { it.isNotBlank() } ?: defaultName,
                walletKind = override?.walletKind ?: defaultKind.name,
                initialBalance = override?.initialBalance ?: 0L
            )
        }

        val builtInIds = builtInDefs.map { it.first }.toSet()
        val extraWallets = walletsFromDb.filter { it.id !in builtInIds }
        val combined = builtInWallets + extraWallets

        val txByWallet = allTransactions.groupBy { it.resolvedWalletId() }

        return combined.map { wallet ->
            val txs = txByWallet[wallet.id].orEmpty()
            val income = txs.filter { it.resolvedType() == TransactionType.INCOME }.sumOf { it.amount }
            val expense = txs.filter { it.resolvedType() == TransactionType.EXPENSE }.sumOf { it.amount }
            WalletBalanceUi(
                id = wallet.id,
                name = wallet.name,
                kind = wallet.resolvedKind(),
                initialBalance = wallet.initialBalance,
                incomeTotal = income,
                expenseTotal = expense,
                currentBalance = wallet.initialBalance + income - expense,
                isBuiltIn = wallet.id in builtInIds
            )
        }
    }

    fun calculateCycleCategoryDistribution(
        expenses: List<Expense>,
        cycle: Formatters.DateRangeCycle
    ): List<CategoryBreakdown> {
        val cycleExpenses = expenses.filter {
            it.resolvedType() == TransactionType.EXPENSE &&
                it.dateKey >= cycle.startDateKey &&
                it.dateKey <= cycle.endDateKey
        }
        val total = cycleExpenses.sumOf { it.amount }
        if (total <= 0L) return emptyList()
        return cycleExpenses
            .groupBy { it.resolvedCategory() }
            .map { (cat, items) ->
                val catTotal = items.sumOf { it.amount }
                CategoryBreakdown(
                    category = cat,
                    total = catTotal,
                    percentage = (catTotal.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                    count = items.size
                )
            }
            .sortedByDescending { it.total }
    }

    fun calculateFlexibleCategoryBreakdowns(
        expenses: List<Expense>,
        customCategories: List<CustomCategory>
    ): List<FlexibleCategoryBreakdown> {
        val expenseOnly = expenses.filter { it.resolvedType() == TransactionType.EXPENSE }
        val total = expenseOnly.sumOf { it.amount }
        if (total <= 0L) return emptyList()
        return expenseOnly
            .groupBy { it.resolveCategoryDisplay(customCategories) }
            .entries
            .groupBy { it.key.key }
            .values
            .map { grouped ->
                val display = grouped.first().key
                val items = grouped.flatMap { it.value }
                val catTotal = items.sumOf { it.amount }
                FlexibleCategoryBreakdown(
                    key = display.key,
                    displayName = display.displayName,
                    icon = display.icon,
                    accentColor = display.accentColor,
                    total = catTotal,
                    percentage = (catTotal.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                    count = items.size,
                    isCustom = display.isCustom
                )
            }
            .sortedByDescending { it.total }
    }
}
