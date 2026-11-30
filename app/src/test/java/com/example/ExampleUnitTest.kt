package com.example

import com.example.data.model.BudgetSettings
import com.example.data.model.DefaultWalletIds
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.TransactionType
import com.example.data.model.WalletAccount
import com.example.ui.components.calculateCurrentMonthSpending
import com.example.ui.components.calculateMonthlyCategoryDistribution
import com.example.ui.components.filterExpenses
import com.example.ui.components.matchesExpenseSearchQuery
import com.example.ui.viewmodel.FinanceAnalytics
import com.example.util.Formatters
import com.example.util.ReportExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun formatRupiah_formatsIndonesianSeparatorsCorrectly() {
        assertEquals("Rp 0", Formatters.formatRupiah(0L))
        assertEquals("Rp 25.000", Formatters.formatRupiah(25_000L))
        assertEquals("Rp 1.500.000", Formatters.formatRupiah(1_500_000L))
    }

    @Test
    fun expenseCategory_fromRawFallsBackSafely() {
        assertEquals(ExpenseCategory.FOOD, ExpenseCategory.fromRaw("FOOD"))
        assertEquals(ExpenseCategory.OTHER, ExpenseCategory.fromRaw("UNKNOWN_VALUE"))
        assertEquals(ExpenseCategory.OTHER, ExpenseCategory.fromRaw(null))
    }

    @Test
    fun calculateCurrentMonthSpending_filtersAndSumsCurrentMonthOnly() {
        val expenses = listOf(
            Expense(id = "1", title = "Kopi", amount = 25_000L, dateKey = "2026-11-29"),
            Expense(id = "2", title = "Makan", amount = 50_000L, dateKey = "2026-11-28"),
            Expense(id = "3", title = "Bulan Lalu", amount = 100_000L, dateKey = "2026-10-15")
        )
        val summary = calculateCurrentMonthSpending(expenses, monthPrefix = "2026-11")
        assertEquals(75_000L, summary.totalAmount)
        assertEquals(2, summary.transactionCount)
        assertEquals(37_500L, summary.dailyAverage)
    }

    @Test
    fun calculateMonthlyCategoryDistribution_computesSortedPercentagesForCurrentMonth() {
        val expenses = listOf(
            Expense(id = "1", title = "Makan", amount = 60_000L, category = ExpenseCategory.FOOD.name, dateKey = "2026-11-29"),
            Expense(id = "2", title = "Kopi", amount = 20_000L, category = ExpenseCategory.FOOD.name, dateKey = "2026-11-28"),
            Expense(id = "3", title = "Ojek", amount = 20_000L, category = ExpenseCategory.TRANSPORT.name, dateKey = "2026-11-27"),
            Expense(id = "4", title = "Bulan Lalu", amount = 500_000L, category = ExpenseCategory.SHOPPING.name, dateKey = "2026-10-15")
        )
        val distribution = calculateMonthlyCategoryDistribution(expenses, monthPrefix = "2026-11")
        assertEquals(2, distribution.size)
        assertEquals(ExpenseCategory.FOOD, distribution[0].category)
        assertEquals(80_000L, distribution[0].total)
        assertEquals(2, distribution[0].count)
        assertEquals(0.8f, distribution[0].percentage, 0.001f)
        assertEquals(ExpenseCategory.TRANSPORT, distribution[1].category)
        assertEquals(20_000L, distribution[1].total)
        assertEquals(1, distribution[1].count)
        assertEquals(0.2f, distribution[1].percentage, 0.001f)
    }

    @Test
    fun filterExpenses_matchesKeywordInTitleOrNoteAndRespectsCategory() {
        val coffee = Expense(id = "1", title = "Kopi Susu", amount = 22_000L, category = ExpenseCategory.FOOD.name, note = "Bayar QRIS")
        val ride = Expense(id = "2", title = "Ojek Online", amount = 18_000L, category = ExpenseCategory.TRANSPORT.name, note = "Bayar QRIS ke kantor")
        val groceries = Expense(id = "3", title = "Belanja Sayur", amount = 45_000L, category = ExpenseCategory.SHOPPING.name, note = "Tunai")
        val all = listOf(coffee, ride, groceries)

        assertTrue(matchesExpenseSearchQuery(coffee, "  KOPI  "))
        assertTrue(matchesExpenseSearchQuery(ride, "kantor"))
        assertFalse(matchesExpenseSearchQuery(groceries, "qris"))

        val qrisMatches = filterExpenses(all, emptySet(), "qris")
        assertEquals(listOf(coffee, ride), qrisMatches)

        val foodQrisMatches = filterExpenses(all, setOf(ExpenseCategory.FOOD), "qris")
        assertEquals(listOf(coffee), foodQrisMatches)
    }

    @Test
    fun computeNextDueDateKey_handlesWeeklyAndMonthlyClamping() {
        assertEquals(
            "2026-12-06",
            Formatters.computeNextDueDateKey("2026-11-29", "WEEKLY", 7)
        )
        assertEquals(
            "2026-02-28",
            Formatters.computeNextDueDateKey("2026-01-31", "MONTHLY", 31)
        )
        assertEquals(
            "2026-03-31",
            Formatters.computeNextDueDateKey("2026-02-28", "MONTHLY", 31)
        )
    }

    @Test
    fun computeInitialDueDateKey_choosesUpcomingScheduleDate() {
        assertEquals(
            "2026-11-30",
            Formatters.computeInitialDueDateKey("MONTHLY", 30, todayKey = "2026-11-29")
        )
        assertEquals(
            "2026-12-10",
            Formatters.computeInitialDueDateKey("MONTHLY", 10, todayKey = "2026-11-29")
        )
        // 2026-11-29 is a Sunday (ISO day 7); Monday (ISO day 1) is 2026-11-30
        assertEquals(
            "2026-11-30",
            Formatters.computeInitialDueDateKey("WEEKLY", 1, todayKey = "2026-11-29")
        )
    }

    @Test
    fun buildCsvContent_includesBomHeadersAndEscapesSpecialChars() {
        val expenses = listOf(
            Expense(
                id = "1",
                title = "Makan, Minum",
                amount = 45_000L,
                category = ExpenseCategory.FOOD.name,
                type = TransactionType.EXPENSE.name,
                walletId = DefaultWalletIds.CASH,
                dateKey = "2026-11-29",
                note = "Promo \"Jumbo\""
            )
        )
        val csv = ReportExporter.buildCsvContent(expenses)
        assertTrue(csv.startsWith("\uFEFFTanggal,Tipe,Judul,Kategori,Dompet,Nominal (IDR),Catatan"))
        assertTrue(csv.contains("2026-11-29,Pengeluaran,\"Makan, Minum\",Makanan,Tunai,45000,\"Promo \"\"Jumbo\"\"\""))
    }

    @Test
    fun budgetSettings_limitForReturnsConfiguredAmountOrZero() {
        val settings = BudgetSettings(
            categoryLimits = mapOf(
                ExpenseCategory.FOOD.name to 1_200_000L,
                ExpenseCategory.TRANSPORT.name to 500_000L
            )
        )
        assertEquals(1_200_000L, settings.limitFor(ExpenseCategory.FOOD))
        assertEquals(500_000L, settings.limitFor(ExpenseCategory.TRANSPORT))
        assertEquals(0L, settings.limitFor(ExpenseCategory.HEALTH))
    }

    @Test
    fun cycleRangeForPayday_handlesPaydayBoundaryAndPreviousCycle() {
        val current = Formatters.cycleRangeForPayday(paydayStartDay = 25, cycleOffset = 0, todayKey = "2026-11-29")
        assertEquals("2026-11-25", current.startDateKey)
        assertEquals("2026-12-24", current.endDateKey)

        val beforePayday = Formatters.cycleRangeForPayday(paydayStartDay = 25, cycleOffset = 0, todayKey = "2026-11-10")
        assertEquals("2026-10-25", beforePayday.startDateKey)
        assertEquals("2026-11-24", beforePayday.endDateKey)

        val calMonth = Formatters.calendarMonthRange(monthOffset = 0, todayKey = "2026-11-15")
        assertEquals("2026-11-01", calMonth.startDateKey)
        assertEquals("2026-11-30", calMonth.endDateKey)
    }

    @Test
    fun buildWalletBalances_computesIncomeAndExpensePerWallet() {
        val wallets = listOf(
            WalletAccount(id = DefaultWalletIds.BANK, name = "BCA", walletKind = "BANK", initialBalance = 1_000_000L)
        )
        val txs = listOf(
            Expense(id = "1", title = "Gaji", amount = 5_000_000L, type = TransactionType.INCOME.name, walletId = DefaultWalletIds.BANK),
            Expense(id = "2", title = "Belanja", amount = 300_000L, type = TransactionType.EXPENSE.name, walletId = DefaultWalletIds.BANK),
            Expense(id = "3", title = "Parkir", amount = 5_000L, type = TransactionType.EXPENSE.name, walletId = DefaultWalletIds.CASH)
        )
        val balances = FinanceAnalytics.buildWalletBalances(wallets, txs)
        val bank = balances.first { it.id == DefaultWalletIds.BANK }
        val cash = balances.first { it.id == DefaultWalletIds.CASH }
        assertEquals(5_700_000L, bank.currentBalance)
        assertEquals(-5_000L, cash.currentBalance)
    }
}
