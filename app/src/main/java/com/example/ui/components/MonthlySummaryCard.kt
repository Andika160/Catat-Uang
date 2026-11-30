package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.TransactionType
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CatatUangTheme
import com.example.ui.theme.CoralError
import com.example.ui.theme.HeroJadeEnd
import com.example.ui.theme.HeroJadeStart
import com.example.ui.theme.MintSuccess
import com.example.util.Formatters

data class MonthlySpendingSummary(
    val totalAmount: Long,
    val transactionCount: Int,
    val dailyAverage: Long
)

fun calculateCurrentMonthSpending(
    expenses: List<Expense>,
    monthPrefix: String = Formatters.currentMonthPrefix()
): MonthlySpendingSummary {
    val monthExpenses = expenses.filter {
        it.resolvedType() == TransactionType.EXPENSE && it.dateKey.startsWith(monthPrefix)
    }
    val total = monthExpenses.sumOf { it.amount }
    val activeDays = monthExpenses.map { it.dateKey }.distinct().size
    val average = if (activeDays > 0) total / activeDays else 0L
    return MonthlySpendingSummary(
        totalAmount = total,
        transactionCount = monthExpenses.size,
        dailyAverage = average
    )
}

/**
 * Convenience overload that calculates the current month's spending directly from Firestore [Expense] records.
 */
@Composable
fun MonthlySummaryCard(
    expenses: List<Expense>,
    todayTotal: Long,
    todayCount: Int,
    monthlyLimit: Long,
    dailyLimit: Long,
    onConfigureBudget: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false
) {
    val monthSummary = remember(expenses) {
        calculateCurrentMonthSpending(expenses)
    }
    MonthlySummaryCard(
        monthTotal = monthSummary.totalAmount,
        monthCount = monthSummary.transactionCount,
        monthDailyAverage = monthSummary.dailyAverage,
        todayTotal = todayTotal,
        todayCount = todayCount,
        monthlyLimit = monthlyLimit,
        dailyLimit = dailyLimit,
        onConfigureBudget = onConfigureBudget,
        modifier = modifier,
        isLoading = isLoading
    )
}

@Composable
fun MonthlySummaryCard(
    monthTotal: Long,
    monthCount: Int,
    monthDailyAverage: Long,
    todayTotal: Long,
    todayCount: Int,
    monthlyLimit: Long,
    dailyLimit: Long,
    onConfigureBudget: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    cycleLabel: String = Formatters.formatMonthLabel(),
    cycleIncomeTotal: Long = 0L,
    netCashflow: Long = 0L,
    paydayStartDay: Int = 1
) {
    val activeBudgetLimit = if (monthlyLimit > 0L) monthlyLimit else dailyLimit
    val activeSpend = if (monthlyLimit > 0L) monthTotal else todayTotal
    val hasMonthlyBudget = monthlyLimit > 0L
    val hasAnyBudget = activeBudgetLimit > 0L

    val rawRatio = if (hasAnyBudget) (activeSpend.toFloat() / activeBudgetLimit.toFloat()) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "monthlyBudgetProgress"
    )
    val remaining = (activeBudgetLimit - activeSpend).coerceAtLeast(0L)
    val overBudget = hasAnyBudget && activeSpend > activeBudgetLimit
    val statusColor = when {
        overBudget -> CoralError
        rawRatio >= 0.8f -> AmberWarning
        else -> MintSuccess
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_summary_card"),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(HeroJadeStart, HeroJadeEnd)
                    )
                )
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.height * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.15f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.04f),
                    radius = size.height * 0.45f,
                    center = Offset(size.width * 0.78f, size.height * 0.95f)
                )
            }

            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (paydayStartDay > 1) "Siklus $cycleLabel" else "Pengeluaran $cycleLabel",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (isLoading) "Memuat..." else "$monthCount transaksi",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (isLoading) "Rp —" else Formatters.formatRupiah(monthTotal),
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("monthly_total_amount")
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (hasAnyBudget) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val scopeLabel = if (hasMonthlyBudget) "bulan ini" else "hari ini"
                        Text(
                            text = if (overBudget) {
                                "Melebihi batas $scopeLabel ${Formatters.formatRupiah(activeSpend - activeBudgetLimit)}"
                            } else {
                                "Sisa $scopeLabel: ${Formatters.formatRupiah(remaining)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f),
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Target ${Formatters.formatRupiahCompact(activeBudgetLimit)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = statusColor,
                        trackColor = Color.White.copy(alpha = 0.2f),
                        strokeCap = StrokeCap.Round
                    )
                } else {
                    Surface(
                        onClick = onConfigureBudget,
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Atur batas anggaran bulanan",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Hari Ini ($todayCount transaksi)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Text(
                                text = Formatters.formatRupiah(todayTotal),
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Rata-rata / Hari Aktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Text(
                                text = Formatters.formatRupiah(monthDailyAverage),
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (cycleIncomeTotal > 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Masuk: +${Formatters.formatRupiah(cycleIncomeTotal)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            val netPrefix = if (netCashflow > 0L) "+" else ""
                            Text(
                                text = "Bersih: $netPrefix${Formatters.formatRupiah(netCashflow)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.92f),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MonthlySummaryCardPreview() {
    val sampleExpenses = listOf(
        Expense(
            id = "1",
            title = "Makan Siang",
            amount = 45_000L,
            category = ExpenseCategory.FOOD.name,
            dateKey = Formatters.todayDateKey()
        ),
        Expense(
            id = "2",
            title = "Belanja Mingguan",
            amount = 230_000L,
            category = ExpenseCategory.SHOPPING.name,
            dateKey = Formatters.todayDateKey()
        )
    )
    CatatUangTheme {
        MonthlySummaryCard(
            expenses = sampleExpenses,
            todayTotal = 275_000L,
            todayCount = 2,
            monthlyLimit = 2_000_000L,
            dailyLimit = 100_000L,
            onConfigureBudget = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
