package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DebtRecord
import com.example.data.model.ExpenseCategory
import com.example.data.model.RecurringExpense
import com.example.data.model.SavingsGoal
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.ExpenseDashboardState
import com.example.util.Formatters

private enum class BudgetSubTab(val label: String) {
    BUDGET("Anggaran & Rutin"),
    SAVINGS("Tabungan"),
    DEBTS("Utang & Split")
}

@Composable
fun BudgetScreen(
    state: ExpenseDashboardState,
    isSaving: Boolean,
    onSaveBudget: (dailyLimit: Long, monthlyLimit: Long, paydayStartDay: Int, categoryLimits: Map<String, Long>) -> Unit,
    onAddRecurringClick: () -> Unit,
    onEditRecurringClick: (RecurringExpense) -> Unit,
    onToggleRecurringActive: (String, Boolean) -> Unit,
    onRecordRecurringNow: (RecurringExpense) -> Unit,
    onAddGoalClick: () -> Unit,
    onEditGoalClick: (SavingsGoal) -> Unit,
    onDepositGoalClick: (SavingsGoal) -> Unit,
    onAddDebtOrSplitClick: () -> Unit,
    onEditDebtClick: (DebtRecord) -> Unit,
    onToggleDebtSettled: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSubTab by remember { mutableStateOf(BudgetSubTab.BUDGET) }
    var dailyInput by remember { mutableStateOf("") }
    var monthlyInput by remember { mutableStateOf("") }
    var paydayStartDay by remember { mutableIntStateOf(1) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var editingCategoryLimit by remember { mutableStateOf<ExpenseCategory?>(null) }

    LaunchedEffect(
        state.budgetSettings.dailyLimit,
        state.budgetSettings.monthlyLimit,
        state.budgetSettings.paydayStartDay
    ) {
        dailyInput = if (state.budgetSettings.dailyLimit > 0L) state.budgetSettings.dailyLimit.toString() else ""
        monthlyInput = if (state.budgetSettings.monthlyLimit > 0L) state.budgetSettings.monthlyLimit.toString() else ""
        paydayStartDay = state.budgetSettings.resolvedPaydayStartDay()
    }

    val currentDaily = dailyInput.toLongOrNull() ?: 0L
    val currentMonthly = monthlyInput.toLongOrNull() ?: 0L
    val monthlySpentByCategory = remember(state.monthlyCategoryBreakdowns) {
        state.monthlyCategoryBreakdowns.associate { it.category to it.total }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "budget_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Perencanaan Keuangan",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BudgetSubTab.entries.forEach { tab ->
                            FilterChip(
                                selected = activeSubTab == tab,
                                onClick = { activeSubTab = tab },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("budget_subtab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            when (activeSubTab) {
                BudgetSubTab.SAVINGS -> {
                    item(key = "savings_tab_content") {
                        SavingsGoalsTabContent(
                            goals = state.savingsGoals,
                            onAddGoal = onAddGoalClick,
                            onEditGoal = onEditGoalClick,
                            onDepositGoal = onDepositGoalClick
                        )
                    }
                }

                BudgetSubTab.DEBTS -> {
                    item(key = "debts_tab_content") {
                        DebtsAndSplitTabContent(
                            debts = state.debts,
                            onAddDebtOrSplit = onAddDebtOrSplitClick,
                            onEditDebt = onEditDebtClick,
                            onToggleSettled = onToggleDebtSettled
                        )
                    }
                }

                BudgetSubTab.BUDGET -> {
                    if (state.budgetSettings.monthlyLimit > 0L) {
                        item(key = "monthly_status") {
                            val limit = state.budgetSettings.monthlyLimit
                            val ratio = (state.monthTotal.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
                            val over = state.monthTotal > limit
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Pemakaian Siklus (${state.activeCycleLabel})", style = MaterialTheme.typography.titleSmall)
                                        Text("${(ratio * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = if (over) CoralError else MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text("${Formatters.formatRupiah(state.monthTotal)} dari ${Formatters.formatRupiah(limit)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(10.dp))
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                        color = if (over) CoralError else MintSuccess,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }

                    item(key = "budget_editor") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("Batas & Siklus Gajian", style = MaterialTheme.typography.titleMedium)
                                        Text("Atur limit harian/bulanan & tanggal mulai gajian.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(Modifier.height(14.dp))

                                OutlinedTextField(
                                    value = dailyInput,
                                    onValueChange = { raw -> dailyInput = raw.filter { it.isDigit() }.take(10); validationError = null },
                                    label = { Text("Batas Harian (Rp)") },
                                    prefix = { Text("Rp ") },
                                    supportingText = if (currentDaily > 0L) { { Text(Formatters.formatRupiah(currentDaily)) } } else null,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("daily_limit_input")
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(50_000L, 100_000L, 150_000L, 250_000L).forEach { preset ->
                                        SuggestionChip(
                                            onClick = {
                                                dailyInput = preset.toString()
                                                if (currentMonthly == 0L) monthlyInput = (preset * 30).toString()
                                                validationError = null
                                            },
                                            label = { Text(Formatters.formatRupiahCompact(preset)) }
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = monthlyInput,
                                    onValueChange = { raw -> monthlyInput = raw.filter { it.isDigit() }.take(11); validationError = null },
                                    label = { Text("Batas per Siklus / Bulanan (Rp)") },
                                    prefix = { Text("Rp ") },
                                    supportingText = if (currentMonthly > 0L) { { Text(Formatters.formatRupiah(currentMonthly)) } } else null,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("monthly_limit_input")
                                )

                                Spacer(Modifier.height(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Column {
                                                Text("Tanggal Mulai Gajian", style = MaterialTheme.typography.labelLarge)
                                                Text(
                                                    text = if (paydayStartDay == 1) "Tgl 1 (kalender normal)" else "Setiap tanggal $paydayStartDay",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { paydayStartDay = if (paydayStartDay <= 1) 28 else paydayStartDay - 1 },
                                                modifier = Modifier.testTag("payday_dec_button")
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Kurangi tanggal gajian")
                                            }
                                            Text("$paydayStartDay", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            IconButton(
                                                onClick = { paydayStartDay = if (paydayStartDay >= 28) 1 else paydayStartDay + 1 },
                                                modifier = Modifier.testTag("payday_inc_button")
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Tambah tanggal gajian")
                                            }
                                        }
                                    }
                                }

                                if (validationError != null) {
                                    Text(validationError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
                                }

                                Spacer(Modifier.height(14.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            dailyInput = ""
                                            monthlyInput = ""
                                            paydayStartDay = 1
                                            onSaveBudget(0L, 0L, 1, state.budgetSettings.categoryLimits)
                                        },
                                        enabled = !isSaving,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Reset") }
                                    Button(
                                        onClick = {
                                            when {
                                                currentDaily > 1_000_000_000L -> validationError = "Batas harian maksimal Rp 1.000.000.000."
                                                currentMonthly > 10_000_000_000L -> validationError = "Batas bulanan maksimal Rp 10.000.000.000."
                                                else -> onSaveBudget(currentDaily, currentMonthly, paydayStartDay, state.budgetSettings.categoryLimits)
                                            }
                                        },
                                        enabled = !isSaving,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1.6f).height(48.dp).testTag("save_budget_button")
                                    ) {
                                        if (isSaving) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Simpan Target")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "category_budgets_card") {
                        Card(
                            modifier = Modifier.fillMaxWidth().testTag("category_budgets_card"),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Category, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("Anggaran per Kategori", style = MaterialTheme.typography.titleMedium)
                                        Text("Ketuk kategori untuk mengatur batas siklus.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ExpenseCategory.entries.forEach { category ->
                                        val limit = state.budgetSettings.limitFor(category)
                                        val spent = monthlySpentByCategory[category] ?: 0L
                                        val ratio = if (limit > 0L) (spent.toFloat() / limit.toFloat()).coerceIn(0f, 1f) else 0f
                                        val barColor = when {
                                            limit <= 0L -> category.accentColor
                                            spent > limit -> CoralError
                                            ratio >= 0.8f -> AmberWarning
                                            else -> MintSuccess
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { editingCategoryLimit = category }
                                                .testTag("category_budget_row_${category.name.lowercase()}")
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(category.icon, contentDescription = null, tint = category.accentColor, modifier = Modifier.size(18.dp))
                                                        Spacer(Modifier.width(8.dp))
                                                        Text(category.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                                    }
                                                    Text(
                                                        text = if (limit > 0L) "${Formatters.formatRupiahCompact(spent)} / ${Formatters.formatRupiahCompact(limit)}" else "Atur batas",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (limit > 0L && spent > limit) CoralError else MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                if (limit > 0L) {
                                                    Spacer(Modifier.height(6.dp))
                                                    LinearProgressIndicator(
                                                        progress = { ratio },
                                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                                                        color = barColor,
                                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                                        strokeCap = StrokeCap.Round
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "recurring_expenses_card") {
                        Card(
                            modifier = Modifier.fillMaxWidth().testTag("recurring_expenses_card"),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.EventRepeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text("Pengeluaran Rutin", style = MaterialTheme.typography.titleMedium)
                                            Text("Tagihan mingguan atau bulanan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = onAddRecurringClick,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("add_recurring_button")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Tambah")
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                if (state.recurringExpenses.isEmpty()) {
                                    Text("Belum ada tagihan rutin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        state.recurringExpenses.forEach { item ->
                                            val cat = item.resolvedCategory()
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { onEditRecurringClick(item) }
                                                    .testTag("recurring_item_${item.id}")
                                            ) {
                                                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(cat.accentColor.copy(alpha = 0.14f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(cat.icon, contentDescription = cat.displayName, tint = cat.accentColor, modifier = Modifier.size(18.dp))
                                                    }
                                                    Spacer(Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text("${Formatters.formatRupiah(item.amount)} • ${item.resolvedFrequency().label} (${item.nextDueDateKey})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    TextButton(onClick = { onRecordRecurringNow(item) }, modifier = Modifier.testTag("record_recurring_${item.id}")) {
                                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Catat sekarang", modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(2.dp))
                                                        Text("Catat", style = MaterialTheme.typography.labelMedium)
                                                    }
                                                    Switch(checked = item.active, onCheckedChange = { onToggleRecurringActive(item.id, it) })
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingCategoryLimit?.let { targetCategory ->
        CategoryLimitDialog(
            category = targetCategory,
            currentLimit = state.budgetSettings.limitFor(targetCategory),
            onDismiss = { editingCategoryLimit = null },
            onSave = { newLimit ->
                val updatedMap = state.budgetSettings.categoryLimits.toMutableMap()
                if (newLimit <= 0L) updatedMap.remove(targetCategory.name) else updatedMap[targetCategory.name] = newLimit
                onSaveBudget(
                    state.budgetSettings.dailyLimit,
                    state.budgetSettings.monthlyLimit,
                    state.budgetSettings.resolvedPaydayStartDay(),
                    updatedMap
                )
                editingCategoryLimit = null
            }
        )
    }
}

@Composable
private fun CategoryLimitDialog(
    category: ExpenseCategory,
    currentLimit: Long,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var input by remember(category) { mutableStateOf(if (currentLimit > 0L) currentLimit.toString() else "") }
    val parsed = input.toLongOrNull() ?: 0L
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Batas ${category.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Atur batas pengeluaran siklus untuk ${category.displayName}. Isi 0 untuk menonaktifkan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw -> input = raw.filter { it.isDigit() }.take(11) },
                    label = { Text("Batas Siklus (Rp)") },
                    prefix = { Text("Rp ") },
                    supportingText = if (parsed > 0L) { { Text(Formatters.formatRupiah(parsed)) } } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { Button(onClick = { onSave(parsed) }) { Text("Simpan") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
