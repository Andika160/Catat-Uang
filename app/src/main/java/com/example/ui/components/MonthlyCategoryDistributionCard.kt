package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.TransactionType
import com.example.ui.theme.CatatUangTheme
import com.example.ui.viewmodel.CategoryBreakdown
import com.example.util.Formatters
import kotlin.math.roundToInt

fun calculateMonthlyCategoryDistribution(
    expenses: List<Expense>,
    monthPrefix: String = Formatters.currentMonthPrefix()
): List<CategoryBreakdown> {
    val monthExpenses = expenses.filter {
        it.resolvedType() == TransactionType.EXPENSE && it.dateKey.startsWith(monthPrefix)
    }
    val monthTotal = monthExpenses.sumOf { it.amount }
    if (monthTotal <= 0L) return emptyList()

    return monthExpenses
        .groupBy { it.resolvedCategory() }
        .map { (category, items) ->
            val categoryTotal = items.sumOf { it.amount }
            CategoryBreakdown(
                category = category,
                total = categoryTotal,
                percentage = (categoryTotal.toFloat() / monthTotal.toFloat()).coerceIn(0f, 1f),
                count = items.size
            )
        }
        .sortedByDescending { it.total }
}

@Composable
fun MonthlyCategoryDistributionCard(
    breakdowns: List<CategoryBreakdown>,
    monthTotal: Long,
    modifier: Modifier = Modifier,
    selectedCategories: Set<ExpenseCategory> = emptySet(),
    onCategoryClick: ((ExpenseCategory) -> Unit)? = null,
    isLoading: Boolean = false,
    cycleLabel: String = Formatters.formatMonthLabel()
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val maxCollapsedItems = 4
    val hasMore = breakdowns.size > maxCollapsedItems
    val visibleItems = remember(breakdowns, expanded) {
        if (expanded || !hasMore) breakdowns else breakdowns.take(maxCollapsedItems)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_category_distribution_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Distribusi Kategori",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = cycleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (hasMore) {
                    TextButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.testTag("distribution_toggle_expand_button")
                    ) {
                        Text(
                            text = if (expanded) "Ringkas" else "Semua (${breakdowns.size})",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (expanded) "Ringkas daftar kategori" else "Lihat semua kategori",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when {
                isLoading -> {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        strokeCap = StrokeCap.Round
                    )
                }

                breakdowns.isEmpty() || monthTotal <= 0L -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Belum ada pengeluaran untuk bulan ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    // Stacked proportional bar overview
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("monthly_distribution_stacked_bar"),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        breakdowns.forEach { item ->
                            Box(
                                modifier = Modifier
                                    .weight(item.percentage.coerceAtLeast(0.02f))
                                    .fillMaxHeight()
                                    .background(item.category.accentColor)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        visibleItems.forEach { item ->
                            CategoryDistributionProgressRow(
                                item = item,
                                isSelected = item.category in selectedCategories,
                                onClick = onCategoryClick?.let { callback -> { callback(item.category) } }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryDistributionProgressRow(
    item: CategoryBreakdown,
    isSelected: Boolean,
    onClick: (() -> Unit)?
) {
    val animatedProgress by animateFloatAsState(
        targetValue = item.percentage,
        animationSpec = spring(),
        label = "categoryDistributionProgress_${item.category.name}"
    )
    val percentInt = (item.percentage * 100f).roundToInt()

    val containerColor = if (isSelected) {
        item.category.accentColor.copy(alpha = 0.09f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderStroke = if (isSelected) {
        BorderStroke(1.dp, item.category.accentColor.copy(alpha = 0.45f))
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .testTag("distribution_row_${item.category.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(item.category.accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.category.icon,
                            contentDescription = null,
                            tint = item.category.accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item.category.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "• ${item.count}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = Formatters.formatRupiah(item.total),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = item.category.accentColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "$percentInt%",
                            style = MaterialTheme.typography.labelSmall,
                            color = item.category.accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50)),
                color = item.category.accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MonthlyCategoryDistributionCardPreview() {
    val sampleBreakdowns = listOf(
        CategoryBreakdown(ExpenseCategory.FOOD, 450_000L, 0.45f, 9),
        CategoryBreakdown(ExpenseCategory.SHOPPING, 300_000L, 0.30f, 3),
        CategoryBreakdown(ExpenseCategory.TRANSPORT, 150_000L, 0.15f, 5),
        CategoryBreakdown(ExpenseCategory.BILLS, 100_000L, 0.10f, 1)
    )
    CatatUangTheme {
        MonthlyCategoryDistributionCard(
            breakdowns = sampleBreakdowns,
            monthTotal = 1_000_000L,
            selectedCategories = setOf(ExpenseCategory.FOOD),
            onCategoryClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
