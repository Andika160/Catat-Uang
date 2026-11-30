package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object DefaultWalletIds {
    const val CASH = "CASH"
    const val BANK = "BANK"
    const val EWALLET = "EWALLET"
}

enum class WalletKind(val label: String, val icon: ImageVector) {
    CASH("Tunai", Icons.Rounded.Payments),
    BANK("Rekening Bank", Icons.Rounded.AccountBalance),
    EWALLET("E-Wallet / QRIS", Icons.Rounded.QrCode2),
    OTHER("Dompet Lain", Icons.Rounded.AccountBalanceWallet);

    companion object {
        fun fromRaw(raw: String?): WalletKind {
            return entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: OTHER
        }
    }
}

@Keep
@IgnoreExtraProperties
data class WalletAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val walletKind: String = WalletKind.CASH.name,
    val initialBalance: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedKind(): WalletKind = WalletKind.fromRaw(walletKind)
}

data class WalletBalanceUi(
    val id: String,
    val name: String,
    val kind: WalletKind,
    val initialBalance: Long,
    val incomeTotal: Long,
    val expenseTotal: Long,
    val currentBalance: Long,
    val isBuiltIn: Boolean
)

enum class GoalIconKey(val label: String, val icon: ImageVector) {
    SAVINGS("Tabungan", Icons.Rounded.Savings),
    EMERGENCY("Dana Darurat", Icons.Rounded.HealthAndSafety),
    TRAVEL("Liburan", Icons.Rounded.Flight),
    GADGET("Gadget", Icons.Rounded.PhoneAndroid),
    HOME("Rumah", Icons.Rounded.Home),
    EDUCATION("Pendidikan", Icons.Rounded.School);

    companion object {
        fun fromRaw(raw: String?): GoalIconKey {
            return entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: SAVINGS
        }
    }
}

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val targetAmount: Long = 0L,
    val savedAmount: Long = 0L,
    val iconKey: String = GoalIconKey.SAVINGS.name,
    val targetDateKey: String? = null,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedIcon(): GoalIconKey = GoalIconKey.fromRaw(iconKey)
    fun progressRatio(): Float {
        if (targetAmount <= 0L) return 0f
        return (savedAmount.toFloat() / targetAmount.toFloat()).coerceIn(0f, 1f)
    }
}

enum class CustomCategoryIcon(val label: String, val icon: ImageVector) {
    SCHOOL("Pendidikan", Icons.Rounded.School),
    PETS("Hewan", Icons.Rounded.Pets),
    HOME("Rumah", Icons.Rounded.Home),
    WORK("Kerja", Icons.Rounded.WorkOutline),
    GIFT("Hadiah", Icons.Rounded.CardGiftcard),
    COFFEE("Ngopi", Icons.Rounded.LocalCafe),
    FITNESS("Olahraga", Icons.Rounded.FitnessCenter),
    CAR("Kendaraan", Icons.Rounded.DirectionsCar),
    GAMING("Game", Icons.Rounded.SportsEsports),
    STAR("Lainnya", Icons.Rounded.Star);

    companion object {
        fun fromRaw(raw: String?): CustomCategoryIcon {
            return entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: STAR
        }
    }
}

enum class CategoryApplyType(val label: String) {
    EXPENSE("Pengeluaran"),
    INCOME("Pemasukan"),
    BOTH("Keduanya");

    companion object {
        fun fromRaw(raw: String?): CategoryApplyType {
            return entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: EXPENSE
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CustomCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val iconKey: String = CustomCategoryIcon.STAR.name,
    val colorHex: Long = 0xFF0EA5E9L,
    val categoryType: String = CategoryApplyType.EXPENSE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedIcon(): CustomCategoryIcon = CustomCategoryIcon.fromRaw(iconKey)
    fun resolvedColor(): Color = Color(colorHex.toInt())
    fun resolvedApplyType(): CategoryApplyType = CategoryApplyType.fromRaw(categoryType)
}

enum class DebtType(val label: String) {
    RECEIVABLE("Piutang / Patungan"),
    PAYABLE("Utang / Cicilan");

    companion object {
        fun fromRaw(raw: String?): DebtType {
            return entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: RECEIVABLE
        }
    }
}

@Keep
@IgnoreExtraProperties
data class DebtRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val personName: String = "",
    val title: String = "",
    val amount: Long = 0L,
    val debtType: String = DebtType.RECEIVABLE.name,
    val dueDateKey: String? = null,
    val settled: Boolean = false,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedDebtType(): DebtType = DebtType.fromRaw(debtType)
}

@Keep
@IgnoreExtraProperties
data class FavoriteTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Long = 0L,
    val category: String = ExpenseCategory.FOOD.name,
    val customCategoryId: String? = null,
    val type: String = TransactionType.EXPENSE.name,
    val walletId: String = DefaultWalletIds.CASH,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): TransactionType = TransactionType.fromRaw(type)
    fun resolvedCategory(): ExpenseCategory = ExpenseCategory.fromRaw(category)
    fun resolvedIncomeCategory(): IncomeCategory = IncomeCategory.fromRaw(category)
}

data class AiFinancialInsight(
    val headline: String,
    val healthStatus: String,
    val highlights: List<String>,
    val savingTip: String
)

data class ResolvedCategoryDisplay(
    val key: String,
    val displayName: String,
    val icon: ImageVector,
    val accentColor: Color,
    val isCustom: Boolean
)

fun Expense.resolveCategoryDisplay(customCategories: List<CustomCategory>): ResolvedCategoryDisplay {
    val custom = customCategoryId?.takeIf { it.isNotBlank() }?.let { cid ->
        customCategories.firstOrNull { it.id == cid }
    }
    if (custom != null) {
        return ResolvedCategoryDisplay(
            key = "custom:${custom.id}",
            displayName = custom.name,
            icon = custom.resolvedIcon().icon,
            accentColor = custom.resolvedColor(),
            isCustom = true
        )
    }
    return if (resolvedType() == TransactionType.INCOME) {
        val inc = resolvedIncomeCategory()
        ResolvedCategoryDisplay(
            key = inc.name,
            displayName = inc.displayName,
            icon = inc.icon,
            accentColor = inc.accentColor,
            isCustom = false
        )
    } else {
        val exp = resolvedCategory()
        ResolvedCategoryDisplay(
            key = exp.name,
            displayName = exp.displayName,
            icon = exp.icon,
            accentColor = exp.accentColor,
            isCustom = false
        )
    }
}
