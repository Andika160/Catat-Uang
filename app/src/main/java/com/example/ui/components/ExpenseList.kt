package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomCategory
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.resolveCategoryDisplay
import com.example.ui.theme.CatatUangTheme
import com.example.ui.theme.MintSuccess
import com.example.util.Formatters

@Composable
fun ExpenseList(
    expenses: List<Expense>,
    onExpenseClick: (Expense) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    onAddExpenseClick: (() -> Unit)? = null
) {
    val grouped = remember(expenses) { expenses.groupBy { it.dateKey } }
    ExpenseList(
        expensesState = UiState.Success(expenses),
        groupedExpenses = grouped,
        onExpenseClick = onExpenseClick,
        modifier = modifier,
        contentPadding = contentPadding,
        hasActiveFilters = false,
        periodLabel = Formatters.formatDateKeyLabel(Formatters.todayDateKey()),
        onAddExpenseClick = onAddExpenseClick,
        headerContent = null
    )
}

@Composable
fun ExpenseList(
    expensesState: UiState<List<Expense>>,
    groupedExpenses: Map<String, List<Expense>>,
    onExpenseClick: (Expense) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
    hasActiveFilters: Boolean = false,
    periodLabel: String = "",
    customCategories: List<CustomCategory> = emptyList(),
    walletNamesById: Map<String, String> = emptyMap(),
    onAddExpenseClick: (() -> Unit)? = null,
    headerContent: (LazyListScope.() -> Unit)? = null
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("expense_list"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        headerContent?.invoke(this)

        when (expensesState) {
            UiState.Loading -> {
                item(key = "expense_list_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp)
                            .testTag("expense_list_loading"),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item(key = "expense_list_error") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_list_error")
                    ) {
                        Text(
                            text = expensesState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                if (groupedExpenses.isEmpty()) {
                    item(key = "expense_list_empty") {
                        EmptyExpensesCard(
                            hasActiveFilters = hasActiveFilters,
                            periodLabel = periodLabel,
                            onAddExpenseClick = onAddExpenseClick
                        )
                    }
                } else {
                    groupedExpenses.forEach { (dateKey, dayExpenses) ->
                        val dayExpenseSum = dayExpenses
                            .filter { it.resolvedType() == TransactionType.EXPENSE }
                            .sumOf { it.amount }
                        val dayIncomeSum = dayExpenses
                            .filter { it.resolvedType() == TransactionType.INCOME }
                            .sumOf { it.amount }
                        item(key = "header_$dateKey") {
                            ExpenseDateHeader(
                                dateKey = dateKey,
                                daySubtotal = dayExpenseSum,
                                dayIncomeSubtotal = dayIncomeSum
                            )
                        }

                        items(
                            items = dayExpenses,
                            key = { expense ->
                                expense.id.ifBlank { "${expense.dateKey}_${expense.title}_${expense.amount}" }
                            }
                        ) { expense ->
                            ExpenseListItem(
                                expense = expense,
                                customCategories = customCategories,
                                walletName = walletNamesById[expense.resolvedWalletId()],
                                onClick = { onExpenseClick(expense) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseDateHeader(
    dateKey: String,
    daySubtotal: Long,
    dayIncomeSubtotal: Long = 0L,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = Formatters.formatDateKeyLabel(dateKey),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (dayIncomeSubtotal > 0L) {
                Text(
                    text = "+${Formatters.formatRupiah(dayIncomeSubtotal)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MintSuccess
                )
            }
            if (daySubtotal > 0L || dayIncomeSubtotal == 0L) {
                Text(
                    text = Formatters.formatRupiah(daySubtotal),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun CategoryBadge(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.24f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ExpenseListItem(
    expense: Expense,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    customCategories: List<CustomCategory> = emptyList(),
    walletName: String? = null
) {
    val categoryDisplay = expense.resolveCategoryDisplay(customCategories)
    val isIncome = expense.resolvedType() == TransactionType.INCOME
    val timeText = Formatters.formatTimeFromDate(expense.createdAt?.toDate())
    val hasReceipt = !expense.receiptPath.isNullOrBlank()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("expense_card_${expense.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .size(46.dp)
                    .testTag("expense_category_icon_${expense.id}"),
                shape = RoundedCornerShape(14.dp),
                color = categoryDisplay.accentColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, categoryDisplay.accentColor.copy(alpha = 0.28f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = categoryDisplay.icon,
                        contentDescription = categoryDisplay.displayName,
                        tint = categoryDisplay.accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = expense.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (hasReceipt) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = "Memiliki foto struk",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryBadge(
                        label = categoryDisplay.displayName,
                        accentColor = categoryDisplay.accentColor,
                        modifier = Modifier.testTag("expense_category_badge_${expense.id}")
                    )
                    val trailingMeta = buildString {
                        if (!walletName.isNullOrBlank()) append(walletName)
                        if (timeText.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(timeText)
                        }
                        if (!expense.note.isNullOrBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(expense.note)
                        }
                    }
                    if (trailingMeta.isNotEmpty()) {
                        Text(
                            text = trailingMeta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = (if (isIncome) "+" else "-") + Formatters.formatRupiah(expense.amount),
                style = MaterialTheme.typography.titleMedium,
                color = if (isIncome) MintSuccess else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun EmptyExpensesCard(
    hasActiveFilters: Boolean,
    periodLabel: String,
    onAddExpenseClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag("expense_list_empty"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (hasActiveFilters) {
                    "Tidak ada transaksi yang cocok"
                } else if (periodLabel.isNotBlank()) {
                    "Belum ada transaksi ($periodLabel)"
                } else {
                    "Belum ada transaksi tercatat"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasActiveFilters) {
                    "Coba ubah kata kunci, dompet, atau pilih kategori lain."
                } else {
                    "Ketuk tombol Catat untuk merekam transaksi harian Anda dengan cepat."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasActiveFilters && onAddExpenseClick != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAddExpenseClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("empty_add_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Catat Transaksi")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ExpenseListPreview() {
    val sampleExpenses = listOf(
        Expense(
            id = "1",
            title = "Kopi Susu Gula Aren",
            amount = 22_000L,
            category = ExpenseCategory.FOOD.name,
            dateKey = Formatters.todayDateKey(),
            note = "QRIS"
        ),
        Expense(
            id = "2",
            title = "Gaji Bulanan",
            amount = 5_500_000L,
            category = "SALARY",
            type = TransactionType.INCOME.name,
            walletId = "BANK",
            dateKey = Formatters.todayDateKey()
        )
    )
    CatatUangTheme {
        ExpenseList(
            expenses = sampleExpenses,
            onExpenseClick = {}
        )
    }
}
