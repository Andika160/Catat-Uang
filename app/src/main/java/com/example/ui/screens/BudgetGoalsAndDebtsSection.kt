package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DebtRecord
import com.example.data.model.DebtType
import com.example.data.model.SavingsGoal
import com.example.ui.theme.CoralError
import com.example.ui.theme.MintSuccess
import com.example.util.Formatters

@Composable
fun SavingsGoalsTabContent(
    goals: List<SavingsGoal>,
    onAddGoal: () -> Unit,
    onEditGoal: (SavingsGoal) -> Unit,
    onDepositGoal: (SavingsGoal) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Target Tabungan", style = MaterialTheme.typography.titleMedium)
                Text("Pantau progres dana darurat & impian Anda", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = onAddGoal,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_savings_goal_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tambah")
            }
        }

        if (goals.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Belum ada target tabungan", style = MaterialTheme.typography.titleSmall)
                    Text("Buat target seperti Dana Darurat atau Liburan lalu setor secara bertahap.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            goals.forEach { goal ->
                val iconDef = goal.resolvedIcon()
                val ratio = goal.progressRatio()
                val reached = goal.savedAmount >= goal.targetAmount && goal.targetAmount > 0L

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onEditGoal(goal) }
                        .testTag("savings_goal_card_${goal.id}"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(iconDef.icon, contentDescription = iconDef.label, tint = MaterialTheme.colorScheme.primary)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(goal.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (!goal.targetDateKey.isNullOrBlank()) "Target: ${goal.targetDateKey}" else iconDef.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = { onDepositGoal(goal) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("deposit_goal_${goal.id}")
                            ) {
                                Text("+ Setor")
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "${Formatters.formatRupiah(goal.savedAmount)} / ${Formatters.formatRupiah(goal.targetAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${(ratio * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (reached) MintSuccess else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                            color = if (reached) MintSuccess else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DebtsAndSplitTabContent(
    debts: List<DebtRecord>,
    onAddDebtOrSplit: () -> Unit,
    onEditDebt: (DebtRecord) -> Unit,
    onToggleSettled: (String, Boolean) -> Unit
) {
    val openReceivable = debts.filter { !it.settled && it.resolvedDebtType() == DebtType.RECEIVABLE }.sumOf { it.amount }
    val openPayable = debts.filter { !it.settled && it.resolvedDebtType() == DebtType.PAYABLE }.sumOf { it.amount }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Piutang & Split Bill", style = MaterialTheme.typography.titleMedium)
                Text("Catat patungan teman atau utang/cicilan Anda", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = onAddDebtOrSplit,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_debt_split_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Catat")
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MintSuccess.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, MintSuccess.copy(alpha = 0.3f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Piutang Aktif", style = MaterialTheme.typography.labelSmall, color = MintSuccess)
                    Text(Formatters.formatRupiah(openReceivable), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CoralError.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, CoralError.copy(alpha = 0.3f)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Utang Aktif", style = MaterialTheme.typography.labelSmall, color = CoralError)
                    Text(Formatters.formatRupiah(openPayable), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (debts.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Belum ada catatan utang/piutang", style = MaterialTheme.typography.titleSmall)
                    Text("Gunakan fitur Split Bill untuk membagi tagihan makan bersama secara otomatis.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            debts.forEach { item ->
                val isReceivable = item.resolvedDebtType() == DebtType.RECEIVABLE
                val badgeColor = if (item.settled) MaterialTheme.colorScheme.onSurfaceVariant else if (isReceivable) MintSuccess else CoralError
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onEditDebt(item) }
                        .testTag("debt_card_${item.id}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.personName} • ${item.title}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    textDecoration = if (item.settled) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(if (isReceivable) "Piutang" else "Utang")
                                    if (!item.dueDateKey.isNullOrBlank()) append(" • Tempo ${item.dueDateKey}")
                                    if (item.settled) append(" • Lunas")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatRupiah(item.amount),
                            style = MaterialTheme.typography.titleSmall,
                            color = badgeColor,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(4.dp))
                        TextButton(
                            onClick = { onToggleSettled(item.id, !item.settled) },
                            modifier = Modifier.testTag("toggle_debt_settled_${item.id}")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = if (item.settled) MintSuccess else MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(3.dp))
                            Text(if (item.settled) "Buka" else "Lunas", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
