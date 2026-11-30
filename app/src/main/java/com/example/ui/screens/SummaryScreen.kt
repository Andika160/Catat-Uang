package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AiFinancialInsight
import com.example.data.model.UiState
import com.example.data.model.WalletBalanceUi
import com.example.data.model.resolveCategoryDisplay
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.MintSuccess
import com.example.ui.viewmodel.DailyTotalPoint
import com.example.ui.viewmodel.ExpenseDashboardState
import com.example.ui.viewmodel.FlexibleCategoryBreakdown
import com.example.ui.viewmodel.SummaryRange
import com.example.util.Formatters
import com.example.util.ReportExporter
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SummaryScreen(
    state: ExpenseDashboardState,
    aiInsightState: UiState<AiFinancialInsight>?,
    onSelectSummaryRange: (SummaryRange) -> Unit,
    onGenerateAiInsight: () -> Unit,
    onManageWallets: () -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "summary_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ringkasan Keuangan",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SummaryRange.entries.forEach { range ->
                            FilterChip(
                                selected = state.summaryRange == range,
                                onClick = { onSelectSummaryRange(range) },
                                label = { Text(range.label) },
                                modifier = Modifier.testTag("summary_range_${range.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Wallet Balances & Net Cashflow Card
            item(key = "wallet_cashflow_card") {
                WalletCashflowCard(
                    walletBalances = state.walletBalances,
                    totalBalance = state.totalWalletBalance,
                    cycleIncome = state.cycleTotalIncome,
                    cycleExpense = state.monthTotal,
                    netCashflow = state.netCashflow,
                    cycleLabel = state.activeCycleLabel,
                    onManageWallets = onManageWallets
                )
            }

            // Key Metrics Row
            item(key = "metrics_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        title = "Keluar (${state.summaryRange.label})",
                        value = Formatters.formatRupiah(state.summaryTotal),
                        subtitle = "${state.summaryCount} transaksi",
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Masuk (${state.summaryRange.label})",
                        value = Formatters.formatRupiah(state.summaryIncomeTotal),
                        subtitle = "Rata keluar: ${Formatters.formatRupiahCompact(state.summaryDailyAverage)}/hr",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Month-over-Month Comparison
            item(key = "mom_comparison_card") {
                MonthComparisonCard(
                    currentTotal = state.monthTotal,
                    previousTotal = state.previousCycleExpense,
                    deltaPercent = state.cycleExpenseDeltaPercent,
                    cycleLabel = state.activeCycleLabel
                )
            }

            // AI Financial Evaluation Card
            item(key = "ai_insight_card") {
                AiInsightCard(
                    insightState = aiInsightState,
                    onGenerate = onGenerateAiInsight
                )
            }

            // 7-Day Bar Chart
            item(key = "trend_chart") {
                WeeklyTrendCard(
                    points = state.last7DaysTrend,
                    dailyLimit = state.budgetSettings.dailyLimit
                )
            }

            // Flexible Category Donut Chart (supports custom categories too)
            item(key = "category_donut") {
                CategoryBreakdownCard(
                    breakdowns = state.flexibleCategoryBreakdowns,
                    total = state.summaryTotal
                )
            }

            // Top Expense Spotlight
            state.highestExpense?.let { topExpense ->
                item(key = "highest_expense") {
                    val catDisplay = topExpense.resolveCategoryDisplay(state.customCategories)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(CircleShape).background(AmberWarning.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Pengeluaran Terbesar", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                Text(topExpense.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${catDisplay.displayName} • ${Formatters.formatDateKeyLabel(topExpense.dateKey)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(Formatters.formatRupiah(topExpense.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Export Report Card (PDF & CSV)
            item(key = "export_report") {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("export_report_card"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Ekspor Laporan", style = MaterialTheme.typography.titleMedium)
                                Text("Unduh data ${state.summaryRange.label} (${state.summaryCount} transaksi)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (state.summaryExpenses.isEmpty()) {
                                        onNotify("Belum ada transaksi untuk diekspor.")
                                    } else {
                                        runCatching {
                                            val file = ReportExporter.exportCsvToCache(
                                                context = context,
                                                expenses = state.summaryExpenses,
                                                customCategories = state.customCategories,
                                                walletNamesById = state.walletNamesById
                                            )
                                            ReportExporter.shareFile(context, file, "text/csv", "Bagikan Laporan CSV")
                                        }.onFailure { onNotify("Gagal mengekspor CSV.") }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("export_csv_button")
                            ) {
                                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ekspor CSV")
                            }
                            Button(
                                onClick = {
                                    if (state.summaryExpenses.isEmpty()) {
                                        onNotify("Belum ada transaksi untuk diekspor.")
                                    } else {
                                        runCatching {
                                            val file = ReportExporter.exportPdfToCache(
                                                context = context,
                                                expenses = state.summaryExpenses,
                                                periodLabel = state.summaryRange.label,
                                                totalAmount = state.summaryTotal,
                                                customCategories = state.customCategories,
                                                walletNamesById = state.walletNamesById
                                            )
                                            ReportExporter.shareFile(context, file, "application/pdf", "Bagikan Laporan PDF")
                                        }.onFailure { onNotify("Gagal mengekspor PDF.") }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_button")
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ekspor PDF")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletCashflowCard(
    walletBalances: List<WalletBalanceUi>,
    totalBalance: Long,
    cycleIncome: Long,
    cycleExpense: Long,
    netCashflow: Long,
    cycleLabel: String,
    onManageWallets: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("wallet_cashflow_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Dompet & Arus Kas", style = MaterialTheme.typography.titleMedium)
                        Text("Siklus $cycleLabel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                TextButton(onClick = onManageWallets, modifier = Modifier.testTag("manage_wallets_button")) {
                    Text("Kelola")
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Total Saldo Dompet", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Formatters.formatRupiah(totalBalance), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Arus Kas Bersih", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = (if (netCashflow > 0L) "+" else "") + Formatters.formatRupiah(netCashflow),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (netCashflow >= 0L) MintSuccess else CoralError
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                walletBalances.forEach { w ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(w.kind.icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(4.dp))
                                Text(w.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(Formatters.formatRupiah(w.currentBalance), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Text(
                text = "Pemasukan siklus: +${Formatters.formatRupiah(cycleIncome)} • Pengeluaran siklus: -${Formatters.formatRupiah(cycleExpense)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MonthComparisonCard(
    currentTotal: Long,
    previousTotal: Long,
    deltaPercent: Float?,
    cycleLabel: String
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("mom_comparison_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Perbandingan Antar Siklus", style = MaterialTheme.typography.titleSmall)
                    Text("Siklus ($cycleLabel): ${Formatters.formatRupiah(currentTotal)}", style = MaterialTheme.typography.bodySmall)
                    Text("Siklus sebelumnya: ${Formatters.formatRupiah(previousTotal)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (deltaPercent != null) {
                val rounded = deltaPercent.roundToInt()
                val isHigher = rounded > 0
                val badgeColor = if (isHigher) CoralError else MintSuccess
                Surface(shape = RoundedCornerShape(50), color = badgeColor.copy(alpha = 0.14f)) {
                    Text(
                        text = if (isHigher) "+${abs(rounded)}%" else "-${abs(rounded)}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiInsightCard(
    insightState: UiState<AiFinancialInsight>?,
    onGenerate: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("ai_insight_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("Asisten Evaluasi AI", style = MaterialTheme.typography.titleMedium)
                }
                FilledTonalButton(
                    onClick = onGenerate,
                    enabled = insightState !is UiState.Loading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("generate_ai_insight_button")
                ) {
                    Text(if (insightState is UiState.Success) "Perbarui" else "Analisis AI")
                }
            }

            when (insightState) {
                null -> Text(
                    text = "Ketuk Analisis AI untuk mendapatkan ringkasan kebiasaan belanja dan tips hemat pribadi Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                UiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Mengevaluasi pola keuangan Anda...", style = MaterialTheme.typography.bodySmall)
                }
                is UiState.Error -> Text(insightState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    val data = insightState.data
                    val statusColor = when (data.healthStatus) {
                        "SEHAT" -> MintSuccess
                        "BOROS" -> CoralError
                        else -> AmberWarning
                    }
                    Surface(shape = RoundedCornerShape(50), color = statusColor.copy(alpha = 0.16f)) {
                        Text(
                            text = "Status: ${data.healthStatus}",
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Text(data.headline, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    data.highlights.forEach { bullet ->
                        Text("• $bullet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Saran: ${data.savingTip}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun WeeklyTrendCard(
    points: List<DailyTotalPoint>,
    dailyLimit: Long
) {
    val maxPoint = points.maxOfOrNull { it.total } ?: 0L
    val chartMax = maxOf(maxPoint, dailyLimit, 1L)
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val limitColor = MaterialTheme.colorScheme.secondary

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Tren 7 Hari Terakhir", style = MaterialTheme.typography.titleMedium)
                    Text("Puncak: ${Formatters.formatRupiah(maxPoint)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (dailyLimit > 0L) {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text("Batas ${Formatters.formatRupiahCompact(dailyLimit)}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(148.dp)) {
                if (points.isEmpty()) return@Canvas
                val barSlotWidth = size.width / points.size
                val barWidth = (barSlotWidth * 0.46f).coerceIn(14.dp.toPx(), 36.dp.toPx())
                val chartHeight = size.height
                if (dailyLimit > 0L) {
                    val limitRatio = (dailyLimit.toFloat() / chartMax.toFloat()).coerceIn(0f, 1f)
                    val yPos = chartHeight * (1f - limitRatio)
                    drawLine(
                        color = limitColor.copy(alpha = 0.75f),
                        start = Offset(0f, yPos),
                        end = Offset(size.width, yPos),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    )
                }
                points.forEachIndexed { index, point ->
                    val left = index * barSlotWidth + (barSlotWidth - barWidth) / 2f
                    drawRoundRect(
                        color = trackColor.copy(alpha = 0.55f),
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, chartHeight),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )
                    if (point.total > 0L) {
                        val ratio = (point.total.toFloat() / chartMax.toFloat()).coerceIn(0.06f, 1f)
                        val barH = chartHeight * ratio
                        val top = chartHeight - barH
                        val barColor = when {
                            dailyLimit > 0L && point.total > dailyLimit -> Color(0xFFDC2626)
                            point.isToday -> primaryColor
                            else -> primaryColor.copy(alpha = 0.65f)
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                points.forEach { point ->
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = point.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (point.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (point.isToday) FontWeight.Bold else FontWeight.Medium
                        )
                        if (point.total > 0L) {
                            Text(Formatters.formatRupiahCompact(point.total), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    breakdowns: List<FlexibleCategoryBreakdown>,
    total: Long
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("Distribusi per Kategori", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(14.dp))
            if (breakdowns.isEmpty() || total <= 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    Text("Belum ada pengeluaran pada rentang ini.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(164.dp)) {
                        val strokeWidth = 24.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                        val arcSize = Size(diameter, diameter)
                        drawArc(color = trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(width = strokeWidth))
                        var startAngle = -90f
                        val gap = if (breakdowns.size > 1) 3f else 0f
                        breakdowns.forEach { item ->
                            val sweep = (item.percentage * 360f - gap).coerceAtLeast(2f)
                            drawArc(
                                color = item.accentColor,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            startAngle += item.percentage * 360f
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatRupiahCompact(total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    breakdowns.forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(item.accentColor))
                                    Spacer(Modifier.width(8.dp))
                                    Text("${item.displayName} (${item.count})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(Formatters.formatRupiah(item.total), style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.width(6.dp))
                                    Text("${(item.percentage * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { item.percentage },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                                color = item.accentColor,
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
