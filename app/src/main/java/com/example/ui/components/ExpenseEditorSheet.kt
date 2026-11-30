package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.CategoryApplyType
import com.example.data.model.CustomCategory
import com.example.data.model.DefaultWalletIds
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.ParsedExpenseDraft
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.WalletBalanceUi
import com.example.ui.theme.MintSuccess
import com.example.util.Formatters
import com.example.util.ReceiptStorage
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpenseEditorSheet(
    initialExpense: Expense?,
    defaultDateKey: String,
    walletBalances: List<WalletBalanceUi>,
    customCategories: List<CustomCategory>,
    isSaving: Boolean,
    aiParseState: UiState<ParsedExpenseDraft>?,
    onParseQuickText: (String) -> Unit,
    onParseReceiptUri: (Uri) -> Unit,
    onClearAiParseState: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        expenseId: String?,
        title: String,
        amount: Long,
        categoryName: String,
        type: TransactionType,
        walletId: String,
        customCategoryId: String?,
        receiptPath: String?,
        dateKey: String,
        note: String?,
        saveAsFavorite: Boolean
    ) -> Unit,
    onDelete: (expenseId: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = initialExpense != null

    var quickAiInput by remember { mutableStateOf("") }
    var txType by remember(initialExpense) {
        mutableStateOf(initialExpense?.resolvedType() ?: TransactionType.EXPENSE)
    }
    var selectedWalletId by remember(initialExpense) {
        mutableStateOf(initialExpense?.resolvedWalletId() ?: DefaultWalletIds.CASH)
    }
    var amountValue by remember(initialExpense) { mutableLongStateOf(initialExpense?.amount ?: 0L) }
    var amountText by remember(initialExpense) {
        mutableStateOf(if (initialExpense != null && initialExpense.amount > 0L) initialExpense.amount.toString() else "")
    }
    var title by remember(initialExpense) { mutableStateOf(initialExpense?.title ?: "") }
    var selectedExpenseCategory by remember(initialExpense) {
        mutableStateOf(initialExpense?.resolvedCategory() ?: ExpenseCategory.FOOD)
    }
    var selectedIncomeCategory by remember(initialExpense) {
        mutableStateOf(initialExpense?.resolvedIncomeCategory() ?: IncomeCategory.SALARY)
    }
    var selectedCustomCategoryId by remember(initialExpense) {
        mutableStateOf(initialExpense?.customCategoryId?.takeIf { it.isNotBlank() })
    }
    var receiptPath by remember(initialExpense) {
        mutableStateOf(initialExpense?.receiptPath?.takeIf { it.isNotBlank() })
    }
    var dateKey by remember(initialExpense, defaultDateKey) {
        mutableStateOf(initialExpense?.dateKey?.takeIf { it.isNotBlank() } ?: defaultDateKey)
    }
    var note by remember(initialExpense) { mutableStateOf(initialExpense?.note ?: "") }
    var saveAsFavorite by remember { mutableStateOf(false) }

    var validationError by remember { mutableStateOf<String?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(aiParseState) {
        if (aiParseState is UiState.Success) {
            val draft = aiParseState.data
            txType = TransactionType.EXPENSE
            selectedCustomCategoryId = null
            title = draft.title
            amountValue = draft.amount
            amountText = draft.amount.toString()
            selectedExpenseCategory = draft.category
            dateKey = draft.dateKey
            note = draft.note.orEmpty()
            validationError = null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                cameraError = null
                onParseReceiptUri(uri)
                scope.launch {
                    ReceiptStorage.saveReceiptCopy(context, uri).onSuccess { receiptPath = it }
                }
            }
        }
    )

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            val capturedUri = pendingCameraUri
            if (success && capturedUri != null) {
                cameraError = null
                onParseReceiptUri(capturedUri)
                scope.launch {
                    ReceiptStorage.saveReceiptCopy(context, capturedUri).onSuccess { receiptPath = it }
                }
            }
        }
    )

    fun launchCameraCapture() {
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val photoFile = File(receiptsDir, "receipt_${System.currentTimeMillis()}.jpg")
        val photoUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        pendingCameraUri = photoUri
        takePictureLauncher.launch(photoUri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                cameraError = null
                launchCameraCapture()
            } else {
                cameraError = "Izin kamera ditolak. Gunakan Galeri Struk untuk memilih foto."
            }
        }
    )

    ModalBottomSheet(
        onDismissRequest = { onClearAiParseState(); onDismiss() },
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
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEditing) "Ubah Transaksi" else "Catat Transaksi",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isEditing && initialExpense != null) {
                    IconButton(
                        onClick = { confirmDelete = !confirmDelete },
                        modifier = Modifier.testTag("delete_expense_toggle")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus transaksi", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Transaction Type Toggle (Pengeluaran vs Pemasukan)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransactionType.entries.forEach { option ->
                    val selected = txType == option
                    FilterChip(
                        selected = selected,
                        onClick = {
                            txType = option
                            selectedCustomCategoryId = null
                        },
                        label = {
                            Text(
                                text = option.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (option == TransactionType.INCOME) MintSuccess.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = if (option == TransactionType.INCOME) MintSuccess else MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.weight(1f).testTag("tx_type_${option.name.lowercase()}")
                    )
                }
            }

            if (!isEditing && txType == TransactionType.EXPENSE) {
                Spacer(modifier = Modifier.height(8.dp))
                AiQuickScanCard(
                    quickAiInput = quickAiInput,
                    onQuickAiInputChange = { quickAiInput = it },
                    aiParseState = aiParseState,
                    cameraError = cameraError,
                    onParseQuickText = onParseQuickText,
                    onPickGallery = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onCaptureCamera = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (granted) launchCameraCapture() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                )
            }

            AnimatedVisibility(visible = confirmDelete && initialExpense != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hapus catatan ini?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onErrorContainer)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { confirmDelete = false }) { Text("Batal") }
                            Button(
                                onClick = { initialExpense?.id?.let(onDelete) },
                                enabled = !isSaving,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier.testTag("confirm_delete_button")
                            ) { Text("Hapus") }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Amount Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = (if (txType == TransactionType.INCOME) MintSuccess else MaterialTheme.colorScheme.primaryContainer).copy(alpha = if (txType == TransactionType.INCOME) 0.12f else 0.35f),
                border = BorderStroke(1.dp, (if (txType == TransactionType.INCOME) MintSuccess else MaterialTheme.colorScheme.primary).copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (txType == TransactionType.INCOME) "Nominal Pemasukan" else "Nominal Pengeluaran",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (txType == TransactionType.INCOME) MintSuccess else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(10)
                            amountText = digits
                            amountValue = digits.toLongOrNull() ?: 0L
                            validationError = null
                        },
                        prefix = {
                            Text("Rp ", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        },
                        placeholder = { Text("0", style = MaterialTheme.typography.titleLarge) },
                        supportingText = if (amountValue > 0L) {
                            { Text(Formatters.formatRupiah(amountValue), style = MaterialTheme.typography.labelMedium) }
                        } else null,
                        textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5_000L to "+5 rb", 10_000L to "+10 rb", 25_000L to "+25 rb", 50_000L to "+50 rb", 100_000L to "+100 rb").forEach { (delta, label) ->
                            SuggestionChip(
                                onClick = {
                                    val updated = (amountValue + delta).coerceAtMost(1_000_000_000L)
                                    amountValue = updated
                                    amountText = updated.toString()
                                    validationError = null
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("quick_amount_$delta")
                            )
                        }
                        if (amountValue > 0L) {
                            SuggestionChip(
                                onClick = { amountValue = 0L; amountText = "" },
                                label = { Text("Reset", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Wallet Selector
            Text("Sumber Dana / Dompet", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                walletBalances.forEach { wallet ->
                    FilterChip(
                        selected = selectedWalletId == wallet.id,
                        onClick = { selectedWalletId = wallet.id },
                        leadingIcon = { Icon(wallet.kind.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(wallet.name) },
                        modifier = Modifier.testTag("editor_wallet_${wallet.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Categories (Built-in + matching Custom Categories)
            Text("Kategori", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (txType == TransactionType.EXPENSE) {
                    ExpenseCategory.entries.forEach { cat ->
                        val isSelected = selectedCustomCategoryId == null && selectedExpenseCategory == cat
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCustomCategoryId = null; selectedExpenseCategory = cat },
                            label = { Text(cat.displayName, style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = { Icon(cat.icon, contentDescription = null, tint = cat.accentColor, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("category_chip_${cat.name.lowercase()}")
                        )
                    }
                } else {
                    IncomeCategory.entries.forEach { cat ->
                        val isSelected = selectedCustomCategoryId == null && selectedIncomeCategory == cat
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCustomCategoryId = null; selectedIncomeCategory = cat },
                            label = { Text(cat.displayName, style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = { Icon(cat.icon, contentDescription = null, tint = cat.accentColor, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.testTag("income_category_chip_${cat.name.lowercase()}")
                        )
                    }
                }

                val matchingCustom = customCategories.filter {
                    val apply = it.resolvedApplyType()
                    apply == CategoryApplyType.BOTH ||
                        (txType == TransactionType.EXPENSE && apply == CategoryApplyType.EXPENSE) ||
                        (txType == TransactionType.INCOME && apply == CategoryApplyType.INCOME)
                }
                matchingCustom.forEach { custom ->
                    val isSelected = selectedCustomCategoryId == custom.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCustomCategoryId = custom.id },
                        label = { Text(custom.name, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = {
                            Icon(custom.resolvedIcon().icon, contentDescription = null, tint = custom.resolvedColor(), modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier.testTag("custom_category_chip_${custom.id}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) { title = it; validationError = null } },
                label = { Text(if (txType == TransactionType.INCOME) "Sumber pemasukan" else "Nama pengeluaran") },
                placeholder = { Text(if (txType == TransactionType.INCOME) "Contoh: Gaji, Bonus, Freelance" else "Contoh: Makan siang, Kopi, Bensin") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
            )

            Spacer(modifier = Modifier.height(6.dp))
            val suggestions = if (txType == TransactionType.INCOME) selectedIncomeCategory.quickSuggestions else selectedExpenseCategory.quickSuggestions
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestions.forEach { suggestion ->
                    SuggestionChip(
                        onClick = { title = suggestion; validationError = null },
                        label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text("Tanggal", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val todayKey = Formatters.todayDateKey()
                    val yesterdayKey = Formatters.yesterdayDateKey()
                    FilterChip(selected = dateKey == todayKey, onClick = { dateKey = todayKey }, label = { Text("Hari Ini") })
                    FilterChip(selected = dateKey == yesterdayKey, onClick = { dateKey = yesterdayKey }, label = { Text("Kemarin") })
                }
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                        IconButton(onClick = { dateKey = Formatters.shiftDateKey(dateKey, -1) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Hari sebelumnya")
                        }
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(4.dp))
                        Text(Formatters.formatDateKeyLabel(dateKey).substringAfter(", "), style = MaterialTheme.typography.labelMedium)
                        IconButton(onClick = { dateKey = Formatters.shiftDateKey(dateKey, 1) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Hari berikutnya")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 160) note = it },
                label = { Text("Catatan (opsional)") },
                placeholder = { Text("Misal: bayar pakai QRIS") },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("expense_note_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            ReceiptAttachmentSection(
                receiptPath = receiptPath,
                onReceiptPathChanged = { receiptPath = it }
            )

            if (!isEditing) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = saveAsFavorite,
                        onCheckedChange = { saveAsFavorite = it }
                    )
                    Text(
                        text = "Simpan sebagai Template Favorit 1-Tap",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            AnimatedVisibility(visible = validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { onClearAiParseState(); onDismiss() },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(52.dp)
                ) { Text("Batal") }

                Button(
                    onClick = {
                        val trimmedTitle = title.trim()
                        val catName = if (txType == TransactionType.INCOME) {
                            selectedIncomeCategory.name
                        } else {
                            selectedExpenseCategory.name
                        }
                        when {
                            amountValue <= 0L -> validationError = "Masukkan nominal lebih dari Rp 0."
                            amountValue > 1_000_000_000L -> validationError = "Nominal maksimal Rp 1.000.000.000."
                            trimmedTitle.isEmpty() -> validationError = "Judul transaksi tidak boleh kosong."
                            else -> onSave(
                                initialExpense?.id,
                                trimmedTitle,
                                amountValue,
                                catName,
                                txType,
                                selectedWalletId,
                                selectedCustomCategoryId,
                                receiptPath,
                                dateKey,
                                note.trim().takeIf { it.isNotEmpty() },
                                saveAsFavorite
                            )
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.7f).height(52.dp).testTag("save_expense_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isEditing) "Simpan Perubahan" else "Simpan", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun AiQuickScanCard(
    quickAiInput: String,
    onQuickAiInputChange: (String) -> Unit,
    aiParseState: UiState<ParsedExpenseDraft>?,
    cameraError: String?,
    onParseQuickText: (String) -> Unit,
    onPickGallery: () -> Unit,
    onCaptureCamera: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("ai_quick_entry_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.36f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Isi Cepat AI atau Pindai Struk", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = quickAiInput,
                    onValueChange = onQuickAiInputChange,
                    placeholder = { Text("Contoh: kopi 25rb qris") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (quickAiInput.isNotBlank() && aiParseState !is UiState.Loading) onParseQuickText(quickAiInput)
                    }),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("ai_quick_text_input")
                )
                FilledTonalButton(
                    onClick = { onParseQuickText(quickAiInput) },
                    enabled = quickAiInput.isNotBlank() && aiParseState !is UiState.Loading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(50.dp).testTag("ai_quick_text_button")
                ) { Text("Isi") }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onPickGallery,
                    enabled = aiParseState !is UiState.Loading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(44.dp).testTag("scan_receipt_gallery_button")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pindai Galeri", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onCaptureCamera,
                    enabled = aiParseState !is UiState.Loading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(44.dp).testTag("scan_receipt_camera_button")
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Foto Struk", style = MaterialTheme.typography.labelMedium)
                }
            }
            when (aiParseState) {
                UiState.Loading -> Row(modifier = Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Menganalisis transaksi...", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                is UiState.Error -> Text(aiParseState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
                is UiState.Success -> Text("Kolom terisi otomatis & struk dilampirkan.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
                null -> Unit
            }
            if (cameraError != null) {
                Text(cameraError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}
