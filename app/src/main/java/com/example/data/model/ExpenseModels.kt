package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CategoryBillsColor
import com.example.ui.theme.CategoryEntertainmentColor
import com.example.ui.theme.CategoryFoodColor
import com.example.ui.theme.CategoryHealthColor
import com.example.ui.theme.CategoryOtherColor
import com.example.ui.theme.CategoryShoppingColor
import com.example.ui.theme.CategoryTransportColor
import com.example.ui.theme.MintSuccess
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TransactionType(val label: String) {
    EXPENSE("Pengeluaran"),
    INCOME("Pemasukan");

    companion object {
        fun fromRaw(raw: String?): TransactionType {
            return if (raw?.trim()?.uppercase() == INCOME.name) INCOME else EXPENSE
        }
    }
}

enum class ExpenseCategory(
    val displayName: String,
    val icon: ImageVector,
    val accentColor: Color,
    val quickSuggestions: List<String>
) {
    FOOD(
        displayName = "Makanan",
        icon = Icons.Rounded.Restaurant,
        accentColor = CategoryFoodColor,
        quickSuggestions = listOf("Makan Siang", "Kopi & Minuman", "Sarapan", "Makan Malam", "Jajan")
    ),
    TRANSPORT(
        displayName = "Transportasi",
        icon = Icons.Rounded.DirectionsCar,
        accentColor = CategoryTransportColor,
        quickSuggestions = listOf("Ojek Online", "Bensin", "Parkir", "KRL / Bus", "Tol")
    ),
    SHOPPING(
        displayName = "Belanja",
        icon = Icons.Rounded.ShoppingBag,
        accentColor = CategoryShoppingColor,
        quickSuggestions = listOf("Kebutuhan Harian", "Minimarket", "Pakaian", "Rumah Tangga")
    ),
    BILLS(
        displayName = "Tagihan",
        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
        accentColor = CategoryBillsColor,
        quickSuggestions = listOf("Listrik / Token", "Paket Data", "Internet", "Air PDAM")
    ),
    ENTERTAINMENT(
        displayName = "Hiburan",
        icon = Icons.Rounded.Movie,
        accentColor = CategoryEntertainmentColor,
        quickSuggestions = listOf("Nonton Bioskop", "Langganan Streaming", "Hobi", "Nongkrong")
    ),
    HEALTH(
        displayName = "Kesehatan",
        icon = Icons.Rounded.LocalHospital,
        accentColor = CategoryHealthColor,
        quickSuggestions = listOf("Vitamin / Obat", "Klinik", "Olahraga")
    ),
    OTHER(
        displayName = "Lainnya",
        icon = Icons.Rounded.Category,
        accentColor = CategoryOtherColor,
        quickSuggestions = listOf("Donasi", "Administrasi", "Keperluan Lain")
    );

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory {
            if (raw.isNullOrBlank()) return OTHER
            return entries.firstOrNull { it.name == raw.trim().uppercase() } ?: OTHER
        }
    }
}

enum class IncomeCategory(
    val displayName: String,
    val icon: ImageVector,
    val accentColor: Color,
    val quickSuggestions: List<String>
) {
    SALARY(
        displayName = "Gaji",
        icon = Icons.Rounded.Payments,
        accentColor = MintSuccess,
        quickSuggestions = listOf("Gaji Bulanan", "Tunjangan", "Uang Lembur")
    ),
    BONUS(
        displayName = "Bonus",
        icon = Icons.Rounded.AccountBalance,
        accentColor = Color(0xFF0D9488),
        quickSuggestions = listOf("Bonus Kinerja", "THR", "Komisi")
    ),
    FREELANCE(
        displayName = "Freelance",
        icon = Icons.Rounded.WorkOutline,
        accentColor = Color(0xFF2563EB),
        quickSuggestions = listOf("Proyek Desain", "Jasa Konsultasi", "Side Job")
    ),
    INVESTMENT(
        displayName = "Investasi",
        icon = Icons.Rounded.TrendingUp,
        accentColor = Color(0xFF7C3AED),
        quickSuggestions = listOf("Dividen", "Bunga Deposito", "Hasil Reksadana")
    ),
    GIFT(
        displayName = "Hadiah",
        icon = Icons.Rounded.CardGiftcard,
        accentColor = Color(0xFFD97706),
        quickSuggestions = listOf("Cashback", "Hadiah", "Refund")
    ),
    OTHER(
        displayName = "Lainnya",
        icon = Icons.Rounded.Category,
        accentColor = CategoryOtherColor,
        quickSuggestions = listOf("Transfer Masuk", "Penjualan Barang")
    );

    companion object {
        fun fromRaw(raw: String?): IncomeCategory {
            if (raw.isNullOrBlank()) return OTHER
            return entries.firstOrNull { it.name == raw.trim().uppercase() } ?: OTHER
        }
    }
}

enum class RecurringFrequency(val label: String) {
    WEEKLY("Mingguan"),
    MONTHLY("Bulanan");

    companion object {
        fun fromRaw(raw: String?): RecurringFrequency {
            return entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: MONTHLY
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Long = 0L,
    val category: String = ExpenseCategory.OTHER.name,
    val type: String = TransactionType.EXPENSE.name,
    val walletId: String = DefaultWalletIds.CASH,
    val customCategoryId: String? = null,
    val receiptPath: String? = null,
    val dateKey: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): TransactionType = TransactionType.fromRaw(type)
    fun resolvedCategory(): ExpenseCategory = ExpenseCategory.fromRaw(category)
    fun resolvedIncomeCategory(): IncomeCategory = IncomeCategory.fromRaw(category)
    fun resolvedWalletId(): String = walletId.ifBlank { DefaultWalletIds.CASH }
}

@Keep
@IgnoreExtraProperties
data class BudgetSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dailyLimit: Long = 0L,
    val monthlyLimit: Long = 0L,
    val paydayStartDay: Int = 1,
    val categoryLimits: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun limitFor(category: ExpenseCategory): Long = categoryLimits[category.name] ?: 0L
    fun resolvedPaydayStartDay(): Int = paydayStartDay.coerceIn(1, 28)
}

@Keep
@IgnoreExtraProperties
data class RecurringExpense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Long = 0L,
    val category: String = ExpenseCategory.BILLS.name,
    val frequency: String = RecurringFrequency.MONTHLY.name,
    val dayOfSchedule: Int = 1,
    val nextDueDateKey: String = "",
    val note: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): ExpenseCategory = ExpenseCategory.fromRaw(category)
    fun resolvedFrequency(): RecurringFrequency = RecurringFrequency.fromRaw(frequency)
}

data class ParsedExpenseDraft(
    val title: String,
    val amount: Long,
    val category: ExpenseCategory,
    val dateKey: String,
    val note: String? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
