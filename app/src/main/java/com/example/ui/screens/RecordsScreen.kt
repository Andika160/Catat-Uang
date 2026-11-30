package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.FavoriteTemplate
import com.example.data.model.RecurringExpense
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.ui.components.CategoryFilterChipBar
import com.example.ui.components.ExpenseList
import com.example.ui.components.ExpenseSearchBar
import com.example.ui.components.MonthlyCategoryDistributionCard
import com.example.ui.components.MonthlySummaryCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.ExpenseDashboardState
import com.example.ui.viewmodel.PeriodFilter
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsScreen(
    state: ExpenseDashboardState,
    onSelectPeriod: (PeriodFilter) -> Unit,
    onShiftDay: (Int) -> Unit,
    onJumpToToday: () -> Unit,
    onShiftCycle: (Int) -> Unit,
    onSetCustomRange: (String, String) -> Unit,
    onSetTypeFilter: (TransactionType?) -> Unit,
    onSetWalletFilter: (String?) -> Unit,
    onToggleCategory: (ExpenseCategory?) -> Unit,
    onToggleCustomCategory: (String?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddExpenseClick: () -> Unit,
    onEditExpenseClick: (Expense) -> Unit,
    onRecordRecurringNow: (RecurringExpense) -> Unit,
    onUseFavorite: (FavoriteTemplate) -> Unit,
    onManageFavorites: () -> Unit,
    onNavigateToBudget: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDateRangeDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            ExpenseSearchBar(
                query = state.searchQuery,
                onQueryChange = onSearchQueryChange,
                resultCount = state.filteredExpenses.size,
                resultTotal = state.filteredTotal,
                showSearchAllPeriodsAction = state.periodFilter != PeriodFilter.ALL,
                onSearchAllPeriods = { onSelectPeriod(PeriodFilter.ALL) },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)
            )

            ExpenseList(
                expensesState = state.expensesState,
                groupedExpenses = state.groupedExpenses,
                onExpenseClick = onEditExpenseClick,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                hasActiveFilters = state.selectedCategories.isNotEmpty() ||
                    !state.selectedCustomCategoryId.isNullOrBlank() ||
                    state.selectedTypeFilter != null ||
                    state.selectedWalletIdFilter != null ||
                    state.searchQuery.isNotBlank(),
                periodLabel = when (state.periodFilter) {
                    PeriodFilter.TODAY -> Formatters.formatDateKeyLabel(state.customDateKey)
                    PeriodFilter.THIS_MONTH -> state.activeCycleLabel
                    PeriodFilter.CUSTOM_RANGE -> Formatters.formatShortRangeLabel(state.customRangeStart, state.customRangeEnd)
                    else -> state.periodFilter.label
                },
                customCategories = state.customCategories,
                walletNamesById = state.walletNamesById,
                onAddExpenseClick = onAddExpenseClick
            ) {
                item(key = "hero_summary") {
                    MonthlySummaryCard(
                        monthTotal = state.monthTotal,
                        monthCount = state.monthCount,
                        monthDailyAverage = state.monthDailyAverage,
                        todayTotal = state.todayTotal,
                        todayCount = state.todayCount,
                        monthlyLimit = state.budgetSettings.monthlyLimit,
                        dailyLimit = state.budgetSettings.dailyLimit,
                        isLoading = state.expensesState is UiState.Loading,
                        cycleLabel = state.activeCycleLabel,
                        cycleIncomeTotal = state.cycleTotalIncome,
                        netCashflow = state.netCashflow,
                        paydayStartDay = state.budgetSettings.resolvedPaydayStartDay(),
                        onConfigureBudget = onNavigateToBudget
                    )
                }

                // Favorite 1-Tap Templates Strip
                if (state.favorites.isNotEmpty()) {
                    item(key = "favorites_strip") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.FlashOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Catat Cepat 1-Tap", style = MaterialTheme.typography.labelLarge)
                                }
                                TextButton(onClick = onManageFavorites, modifier = Modifier.testTag("manage_favorites_button")) {
                                    Text("Kelola", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.favorites, key = { it.id }) { fav ->
                                    AssistChip(
                                        onClick = { onUseFavorite(fav) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        },
                                        label = {
                                            Text("${fav.title} • ${Formatters.formatRupiahCompact(fav.amount)}")
                                        },
                                        modifier = Modifier.testTag("favorite_1tap_${fav.id}")
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "monthly_category_distribution") {
                    MonthlyCategoryDistributionCard(
                        breakdowns = state.monthlyCategoryBreakdowns,
                        monthTotal = state.monthTotal,
                        selectedCategories = state.selectedCategories,
                        onCategoryClick = { category -> onToggleCategory(category) },
                        isLoading = state.expensesState is UiState.Loading,
                        cycleLabel = state.activeCycleLabel
                    )
                }

                if (state.dueRecurringExpenses.isNotEmpty()) {
                    item(key = "due_recurring_banner") {
                        val nextBill = state.dueRecurringExpenses.first()
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().testTag("due_recurring_banner")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.EventRepeat, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Jatuh Tempo (${state.dueRecurringExpenses.size}): ${nextBill.title}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${Formatters.formatRupiah(nextBill.amount)} • ${nextBill.nextDueDateKey}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                FilledTonalButton(
                                    onClick = { onRecordRecurringNow(nextBill) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("record_due_recurring_button")
                                ) { Text("Catat") }
                            }
                        }
                    }
                }

                val flaggedCategories = state.categoryBudgetStatuses.filter { it.isOver || it.isNearLimit }
                if (flaggedCategories.isNotEmpty()) {
                    item(key = "category_budget_alert") {
                        val topAlert = flaggedCategories.first()
                        val alertColor = if (topAlert.isOver) CoralError else AmberWarning
                        Surface(
                            onClick = onNavigateToBudget,
                            shape = RoundedCornerShape(16.dp),
                            color = alertColor.copy(alpha = 0.11f),
                            border = BorderStroke(1.dp, alertColor.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().testTag("category_budget_alert_strip")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = alertColor, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (topAlert.isOver) {
                                        "Anggaran ${topAlert.category.displayName} terlampaui (${Formatters.formatRupiah(topAlert.spentThisMonth)} / ${Formatters.formatRupiah(topAlert.limit)})"
                                    } else {
                                        "Anggaran ${topAlert.category.displayName} hampir penuh (${(topAlert.ratio * 100).toInt()}%)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Period, Type, and Wallet Filters
                item(key = "period_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PeriodFilter.entries.forEach { period ->
                                FilterChip(
                                    selected = state.periodFilter == period,
                                    onClick = {
                                        if (period == PeriodFilter.CUSTOM_RANGE) {
                                            showDateRangeDialog = true
                                        } else {
                                            onSelectPeriod(period)
                                        }
                                    },
                                    label = { Text(period.label) },
                                    modifier = Modifier.testTag("period_chip_${period.name.lowercase()}")
                                )
                            }
                        }

                        AnimatedVisibility(visible = state.periodFilter == PeriodFilter.TODAY) {
                            DateStepperBar(
                                dateKey = state.customDateKey,
                                filteredTotal = state.filteredTotal,
                                onPrevDay = { onShiftDay(-1) },
                                onNextDay = { onShiftDay(1) },
                                onJumpToToday = onJumpToToday
                            )
                        }

                        AnimatedVisibility(visible = state.periodFilter == PeriodFilter.THIS_MONTH) {
                            CycleStepperBar(
                                cycleLabel = state.activeCycleLabel,
                                cycleOffset = state.cycleOffset,
                                onPrevCycle = { onShiftCycle(-1) },
                                onNextCycle = { onShiftCycle(1) },
                                onResetCycle = { onSelectPeriod(PeriodFilter.THIS_MONTH) }
                            )
                        }

                        AnimatedVisibility(visible = state.periodFilter == PeriodFilter.CUSTOM_RANGE) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = Formatters.formatShortRangeLabel(state.customRangeStart, state.customRangeEnd),
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }
                                    TextButton(onClick = { showDateRangeDialog = true }) { Text("Ubah") }
                                }
                            }
                        }

                        // Type & Wallet quick filter row
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = state.selectedTypeFilter == null && state.selectedWalletIdFilter == null,
                                onClick = { onSetTypeFilter(null); onSetWalletFilter(null) },
                                label = { Text("Semua Tipe & Dompet") }
                            )
                            FilterChip(
                                selected = state.selectedTypeFilter == TransactionType.EXPENSE,
                                onClick = {
                                    onSetTypeFilter(if (state.selectedTypeFilter == TransactionType.EXPENSE) null else TransactionType.EXPENSE)
                                },
                                label = { Text("Keluar") }
                            )
                            FilterChip(
                                selected = state.selectedTypeFilter == TransactionType.INCOME,
                                onClick = {
                                    onSetTypeFilter(if (state.selectedTypeFilter == TransactionType.INCOME) null else TransactionType.INCOME)
                                },
                                label = { Text("Masuk", color = if (state.selectedTypeFilter == TransactionType.INCOME) MintSuccess else MaterialTheme.colorScheme.onSurface) }
                            )
                            state.walletBalances.forEach { wallet ->
                                FilterChip(
                                    selected = state.selectedWalletIdFilter == wallet.id,
                                    onClick = {
                                        onSetWalletFilter(if (state.selectedWalletIdFilter == wallet.id) null else wallet.id)
                                    },
                                    label = { Text(wallet.name) }
                                )
                            }
                        }
                    }
                }

                item(key = "category_filters") {
                    CategoryFilterChipBar(
                        selectedCategories = state.selectedCategories,
                        onToggleCategory = onToggleCategory,
                        categoryCounts = state.categoryCounts,
                        filteredCount = state.filteredExpenses.size,
                        filteredTotal = state.filteredTotal,
                        customCategories = state.customCategories,
                        selectedCustomCategoryId = state.selectedCustomCategoryId,
                        onToggleCustomCategory = onToggleCustomCategory
                    )
                }
            }
        }
    }

    if (showDateRangeDialog) {
        val pickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedStartDateMillis != null && pickerState.selectedEndDateMillis != null,
                    onClick = {
                        val s = pickerState.selectedStartDateMillis
                        val e = pickerState.selectedEndDateMillis
                        if (s != null && e != null) {
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onSetCustomRange(fmt.format(Date(s)), fmt.format(Date(e)))
                        }
                        showDateRangeDialog = false
                    }
                ) { Text("Terapkan") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) { Text("Batal") }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                title = { Text("Pilih Rentang Tanggal", modifier = Modifier.padding(16.dp)) },
                modifier = Modifier.height(420.dp)
            )
        }
    }
}

@Composable
private fun DateStepperBar(
    dateKey: String,
    filteredTotal: Long,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToToday: () -> Unit
) {
    val isToday = dateKey == Formatters.todayDateKey()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevDay) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Tanggal sebelumnya")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Formatters.formatDateKeyLabel(dateKey), style = MaterialTheme.typography.titleSmall)
                Text("Keluar: ${Formatters.formatRupiah(filteredTotal)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isToday) {
                    TextButton(onClick = onJumpToToday) { Text("Hari Ini", style = MaterialTheme.typography.labelMedium) }
                }
                IconButton(onClick = onNextDay) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Tanggal berikutnya")
                }
            }
        }
    }
}

@Composable
private fun CycleStepperBar(
    cycleLabel: String,
    cycleOffset: Int,
    onPrevCycle: () -> Unit,
    onNextCycle: () -> Unit,
    onResetCycle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevCycle) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Siklus sebelumnya")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(cycleLabel, style = MaterialTheme.typography.titleSmall)
                if (cycleOffset != 0) {
                    Text("Ketuk Ini untuk kembali", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (cycleOffset != 0) {
                    TextButton(onClick = onResetCycle) { Text("Sekarang", style = MaterialTheme.typography.labelMedium) }
                }
                IconButton(onClick = onNextCycle) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Siklus berikutnya")
                }
            }
        }
    }
}
