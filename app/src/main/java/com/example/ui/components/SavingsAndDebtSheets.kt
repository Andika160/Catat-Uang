package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DebtRecord
import com.example.data.model.DebtType
import com.example.data.model.GoalIconKey
import com.example.data.model.SavingsGoal
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SavingsGoalEditorSheet(
    initialGoal: SavingsGoal?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        goalId: String?,
        title: String,
        targetAmount: Long,
        savedAmount: Long,
        iconKey: GoalIconKey,
        targetDateKey: String?,
        note: String?
    ) -> Unit,
    onDelete: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = initialGoal != null
    var title by remember(initialGoal) { mutableStateOf(initialGoal?.title ?: "") }
    var targetText by remember(initialGoal) {
        mutableStateOf(if (initialGoal != null && initialGoal.targetAmount > 0L) initialGoal.targetAmount.toString() else "")
    }
    var savedText by remember(initialGoal) {
        mutableStateOf(if (initialGoal != null && initialGoal.savedAmount > 0L) initialGoal.savedAmount.toString() else "")
    }
    var iconKey by remember(initialGoal) { mutableStateOf(initialGoal?.resolvedIcon() ?: GoalIconKey.SAVINGS) }
    var targetDateKey by remember(initialGoal) { mutableStateOf(initialGoal?.targetDateKey ?: "") }
    var note by remember(initialGoal) { mutableStateOf(initialGoal?.note ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEditing) "Ubah Target Tabungan" else "Target Tabungan Baru",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (isEditing && initialGoal != null) {
                    IconButton(onClick = { onDelete(initialGoal.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus target", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) { title = it; error = null } },
                label = { Text("Nama impian / target") },
                placeholder = { Text("Misal: Dana Darurat, Laptop Baru, Liburan") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("goal_title_input")
            )

            OutlinedTextField(
                value = targetText,
                onValueChange = { raw -> targetText = raw.filter { it.isDigit() }.take(11); error = null },
                label = { Text("Target Dana (Rp)") },
                prefix = { Text("Rp ") },
                supportingText = targetText.toLongOrNull()?.takeIf { it > 0L }?.let {
                    { Text(Formatters.formatRupiah(it)) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("goal_target_input")
            )

            OutlinedTextField(
                value = savedText,
                onValueChange = { raw -> savedText = raw.filter { it.isDigit() }.take(11); error = null },
                label = { Text("Dana Terkumpul Saat Ini (Rp)") },
                prefix = { Text("Rp ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text("Ikon", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GoalIconKey.entries.forEach { item ->
                    FilterChip(
                        selected = iconKey == item,
                        onClick = { iconKey = item },
                        leadingIcon = { Icon(item.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(item.label) }
                    )
                }
            }

            OutlinedTextField(
                value = targetDateKey,
                onValueChange = { if (it.length <= 10) targetDateKey = it },
                label = { Text("Target tanggal YYYY-MM-DD (opsional)") },
                placeholder = { Text("2027-06-01") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 160) note = it },
                label = { Text("Catatan (opsional)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (error != null) {
                Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp)
                ) { Text("Batal") }
                Button(
                    enabled = !isSaving,
                    onClick = {
                        val cleanTitle = title.trim()
                        val target = targetText.toLongOrNull() ?: 0L
                        val saved = savedText.toLongOrNull() ?: 0L
                        when {
                            cleanTitle.isEmpty() -> error = "Nama target tidak boleh kosong."
                            target <= 0L -> error = "Masukkan nominal target lebih dari Rp 0."
                            else -> onSave(
                                initialGoal?.id,
                                cleanTitle,
                                target,
                                saved,
                                iconKey,
                                targetDateKey.trim().takeIf { it.isNotEmpty() },
                                note.trim().takeIf { it.isNotEmpty() }
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.5f).height(50.dp).testTag("save_goal_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan")
                }
            }
        }
    }
}

@Composable
fun SavingsDepositDialog(
    goal: SavingsGoal,
    onDismiss: () -> Unit,
    onDeposit: (Long) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val amount = input.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Setor ke ${goal.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Terkumpul ${Formatters.formatRupiah(goal.savedAmount)} dari ${Formatters.formatRupiah(goal.targetAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw -> input = raw.filter { it.isDigit() }.take(10) },
                    label = { Text("Nominal setoran (Rp)") },
                    prefix = { Text("Rp ") },
                    supportingText = if (amount > 0L) {
                        { Text(Formatters.formatRupiah(amount)) }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(enabled = amount > 0L, onClick = { onDeposit(amount) }) {
                Text("Setor")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtAndSplitBillSheet(
    initialDebt: DebtRecord?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSaveDebt: (
        debtId: String?,
        personName: String,
        title: String,
        amount: Long,
        debtType: DebtType,
        dueDateKey: String?,
        settled: Boolean,
        note: String?
    ) -> Unit,
    onSaveSplitBill: (
        title: String,
        perPersonAmount: Long,
        friendNames: List<String>,
        dueDateKey: String?
    ) -> Unit,
    onDeleteDebt: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = initialDebt != null
    var splitMode by remember(initialDebt) { mutableStateOf(false) }

    // Single debt fields
    var personName by remember(initialDebt) { mutableStateOf(initialDebt?.personName ?: "") }
    var title by remember(initialDebt) { mutableStateOf(initialDebt?.title ?: "") }
    var amountText by remember(initialDebt) {
        mutableStateOf(if (initialDebt != null && initialDebt.amount > 0L) initialDebt.amount.toString() else "")
    }
    var debtType by remember(initialDebt) { mutableStateOf(initialDebt?.resolvedDebtType() ?: DebtType.RECEIVABLE) }
    var dueDateKey by remember(initialDebt) { mutableStateOf(initialDebt?.dueDateKey ?: "") }
    var note by remember(initialDebt) { mutableStateOf(initialDebt?.note ?: "") }

    // Split bill fields
    var totalBillText by remember { mutableStateOf("") }
    var friendsText by remember { mutableStateOf("") }
    var includeSelfInSplit by remember { mutableStateOf(true) }

    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEditing) "Ubah Catatan" else if (splitMode) "Split Bill Patungan" else "Catat Utang / Piutang",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (isEditing && initialDebt != null) {
                    IconButton(onClick = { onDeleteDebt(initialDebt.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus catatan", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (!isEditing) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !splitMode,
                        onClick = { splitMode = false; error = null },
                        label = { Text("Perorangan") }
                    )
                    FilterChip(
                        selected = splitMode,
                        onClick = { splitMode = true; error = null },
                        leadingIcon = { Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Split Bill Patungan") }
                    )
                }
            }

            if (splitMode && !isEditing) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) { title = it; error = null } },
                    label = { Text("Judul patungan") },
                    placeholder = { Text("Misal: Makan Malam Bareng, Karaoke") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = totalBillText,
                    onValueChange = { raw -> totalBillText = raw.filter { it.isDigit() }.take(10); error = null },
                    label = { Text("Total tagihan (Rp)") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = friendsText,
                    onValueChange = { friendsText = it; error = null },
                    label = { Text("Nama teman (pisahkan koma)") },
                    placeholder = { Text("Budi, Ani, Rina") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = includeSelfInSplit,
                        onClick = { includeSelfInSplit = true },
                        label = { Text("Bagi rata termasuk saya") }
                    )
                    FilterChip(
                        selected = !includeSelfInSplit,
                        onClick = { includeSelfInSplit = false },
                        label = { Text("Bagi teman saja") }
                    )
                }
                val parsedFriends = friendsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val totalBill = totalBillText.toLongOrNull() ?: 0L
                val divisor = (parsedFriends.size + if (includeSelfInSplit) 1 else 0).coerceAtLeast(1)
                val perPerson = if (totalBill > 0L && parsedFriends.isNotEmpty()) totalBill / divisor else 0L
                if (perPerson > 0L) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Bagian per orang: ${Formatters.formatRupiah(perPerson)} (dibagi $divisor orang -> membuat ${parsedFriends.size} piutang)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    enabled = !isSaving,
                    onClick = {
                        val cleanTitle = title.trim()
                        when {
                            cleanTitle.isEmpty() -> error = "Judul patungan wajib diisi."
                            totalBill <= 0L -> error = "Masukkan total tagihan lebih dari Rp 0."
                            parsedFriends.isEmpty() -> error = "Masukkan minimal 1 nama teman."
                            perPerson <= 0L -> error = "Nominal per orang terlalu kecil."
                            else -> onSaveSplitBill(cleanTitle, perPerson, parsedFriends, dueDateKey.trim().takeIf { it.isNotEmpty() })
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Buat Tagihan Patungan")
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DebtType.entries.forEach { t ->
                        FilterChip(
                            selected = debtType == t,
                            onClick = { debtType = t },
                            label = { Text(t.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = personName,
                    onValueChange = { if (it.length <= 60) { personName = it; error = null } },
                    label = { Text(if (debtType == DebtType.RECEIVABLE) "Nama peminjam / teman" else "Nama pemberi pinjaman") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) { title = it; error = null } },
                    label = { Text("Keterangan / keperluan") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw -> amountText = raw.filter { it.isDigit() }.take(10); error = null },
                    label = { Text("Nominal (Rp)") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDateKey,
                    onValueChange = { if (it.length <= 10) dueDateKey = it },
                    label = { Text("Jatuh tempo YYYY-MM-DD (opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 160) note = it },
                    label = { Text("Catatan (opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) { Text("Batal") }
                    Button(
                        enabled = !isSaving,
                        onClick = {
                            val cleanPerson = personName.trim()
                            val cleanTitle = title.trim()
                            val amount = amountText.toLongOrNull() ?: 0L
                            when {
                                cleanPerson.isEmpty() -> error = "Nama orang wajib diisi."
                                cleanTitle.isEmpty() -> error = "Keterangan wajib diisi."
                                amount <= 0L -> error = "Masukkan nominal lebih dari Rp 0."
                                else -> onSaveDebt(
                                    initialDebt?.id,
                                    cleanPerson,
                                    cleanTitle,
                                    amount,
                                    debtType,
                                    dueDateKey.trim().takeIf { it.isNotEmpty() },
                                    initialDebt?.settled ?: false,
                                    note.trim().takeIf { it.isNotEmpty() }
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.5f).height(50.dp)
                    ) {
                        Text("Simpan")
                    }
                }
            }
        }
    }
}
