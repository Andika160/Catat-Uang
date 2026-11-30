package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomCategory
import com.example.data.model.ExpenseCategory
import com.example.ui.theme.CatatUangTheme
import com.example.util.Formatters

@Composable
fun CategoryFilterChipBar(
    selectedCategories: Set<ExpenseCategory>,
    onToggleCategory: (ExpenseCategory?) -> Unit,
    modifier: Modifier = Modifier,
    categoryCounts: Map<ExpenseCategory, Int> = emptyMap(),
    filteredCount: Int = 0,
    filteredTotal: Long = 0L,
    customCategories: List<CustomCategory> = emptyList(),
    selectedCustomCategoryId: String? = null,
    onToggleCustomCategory: ((String?) -> Unit)? = null
) {
    val allSelected = selectedCategories.isEmpty() && selectedCustomCategoryId.isNullOrBlank()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("category_filter_chip_bar"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "filter_all") {
                FilterChip(
                    selected = allSelected,
                    onClick = { onToggleCategory(null) },
                    label = {
                        Text(
                            text = "Semua",
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    leadingIcon = if (allSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("category_filter_all")
                )
            }

            items(
                items = ExpenseCategory.entries,
                key = { it.name }
            ) { category ->
                val isSelected = category in selectedCategories
                val count = categoryCounts[category] ?: 0
                val labelText = if (count > 0) "${category.displayName} ($count)" else category.displayName

                FilterChip(
                    selected = isSelected,
                    onClick = { onToggleCategory(category) },
                    label = {
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.Check else category.icon,
                            contentDescription = null,
                            tint = category.accentColor,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = category.accentColor.copy(alpha = 0.14f),
                        selectedLabelColor = category.accentColor
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        selectedBorderColor = category.accentColor.copy(alpha = 0.55f),
                        borderWidth = 1.dp,
                        selectedBorderWidth = 1.5.dp
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("category_filter_${category.name.lowercase()}")
                )
            }

            if (customCategories.isNotEmpty() && onToggleCustomCategory != null) {
                items(
                    items = customCategories,
                    key = { "custom_${it.id}" }
                ) { custom ->
                    val isSelected = selectedCustomCategoryId == custom.id
                    val accent = custom.resolvedColor()
                    FilterChip(
                        selected = isSelected,
                        onClick = { onToggleCustomCategory(custom.id) },
                        label = {
                            Text(
                                text = custom.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.Check else custom.resolvedIcon().icon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(17.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = accent.copy(alpha = 0.14f),
                            selectedLabelColor = accent
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                            selectedBorderColor = accent.copy(alpha = 0.55f),
                            borderWidth = 1.dp,
                            selectedBorderWidth = 1.5.dp
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("custom_category_filter_${custom.id}")
                    )
                }
            }
        }

        AnimatedVisibility(visible = !allSelected) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$filteredCount transaksi • ${Formatters.formatRupiah(filteredTotal)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(
                        onClick = { onToggleCategory(null) },
                        modifier = Modifier.testTag("clear_category_filter_button")
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CategoryFilterChipBarPreview() {
    CatatUangTheme {
        CategoryFilterChipBar(
            selectedCategories = setOf(ExpenseCategory.FOOD, ExpenseCategory.TRANSPORT),
            onToggleCategory = {},
            categoryCounts = mapOf(
                ExpenseCategory.FOOD to 4,
                ExpenseCategory.TRANSPORT to 2
            ),
            filteredCount = 6,
            filteredTotal = 145_000L,
            modifier = Modifier.padding(12.dp)
        )
    }
}
