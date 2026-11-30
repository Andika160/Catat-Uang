package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiExpenseParser
import com.example.data.model.AiFinancialInsight
import com.example.data.model.BudgetSettings
import com.example.data.model.CategoryApplyType
import com.example.data.model.CustomCategory
import com.example.data.model.CustomCategoryIcon
import com.example.data.model.DebtRecord
import com.example.data.model.DebtType
import com.example.data.model.DefaultWalletIds
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.FavoriteTemplate
import com.example.data.model.GoalIconKey
import com.example.data.model.ParsedExpenseDraft
import com.example.data.model.RecurringExpense
import com.example.data.model.RecurringFrequency
import com.example.data.model.SavingsGoal
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.WalletAccount
import com.example.data.model.WalletBalanceUi
import com.example.data.model.WalletKind
import com.example.data.model.resolveCategoryDisplay
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.FinanceExtrasRepository
import com.example.util.Formatters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExpenseDashboardState(
    val expensesState: UiState<List<Expense>> = UiState.Loading,
    val budgetSettings: BudgetSettings = BudgetSettings(),
    val recurringExpenses: List<RecurringExpense> = emptyList(),
    val dueRecurringExpenses: List<RecurringExpense> = emptyList(),
    val wallets: List<WalletAccount> = emptyList(),
    val walletBalances: List<WalletBalanceUi> = emptyList(),
    val walletNamesById: Map<String, String> = emptyMap(),
    val totalWalletBalance: Long = 0L,
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val customCategories: List<CustomCategory> = emptyList(),
    val debts: List<DebtRecord> = emptyList(),
    val favorites: List<FavoriteTemplate> = emptyList(),
    val periodFilter: PeriodFilter = PeriodFilter.TODAY,
    val customDateKey: String = Formatters.todayDateKey(),
    val cycleOffset: Int = 0,
    val customRangeStart: String = Formatters.shiftDateKey(Formatters.todayDateKey(), -6),
    val customRangeEnd: String = Formatters.todayDateKey(),
    val activeCycleLabel: String = Formatters.formatMonthLabel(),
    val selectedTypeFilter: TransactionType? = null,
    val selectedWalletIdFilter: String? = null,
    val selectedCategories: Set<ExpenseCategory> = emptySet(),
    val selectedCustomCategoryId: String? = null,
    val categoryCounts: Map<ExpenseCategory, Int> = emptyMap(),
    val searchQuery: String = "",
    val summaryRange: SummaryRange = SummaryRange.LAST_7_DAYS,
    val todayTotal: Long = 0L,
    val todayIncomeTotal: Long = 0L,
    val todayCount: Int = 0,
    val monthTotal: Long = 0L,
    val cycleTotalIncome: Long = 0L,
    val previousCycleExpense: Long = 0L,
    val cycleExpenseDeltaPercent: Float? = null,
    val netCashflow: Long = 0L,
    val monthCount: Int = 0,
    val monthDailyAverage: Long = 0L,
    val filteredExpenses: List<Expense> = emptyList(),
    val groupedExpenses: Map<String, List<Expense>> = emptyMap(),
    val filteredTotal: Long = 0L,
    val filteredIncomeTotal: Long = 0L,
    val last7DaysTrend: List<DailyTotalPoint> = emptyList(),
    val summaryExpenses: List<Expense> = emptyList(),
    val summaryTotal: Long = 0L,
    val summaryIncomeTotal: Long = 0L,
    val summaryCount: Int = 0,
    val summaryDailyAverage: Long = 0L,
    val categoryBreakdowns: List<CategoryBreakdown> = emptyList(),
    val flexibleCategoryBreakdowns: List<FlexibleCategoryBreakdown> = emptyList(),
    val monthlyCategoryBreakdowns: List<CategoryBreakdown> = emptyList(),
    val categoryBudgetStatuses: List<CategoryBudgetStatus> = emptyList(),
    val highestExpense: Expense? = null
)

class ExpenseViewModel(
    private val repository: ExpenseRepository,
    private val extrasRepository: FinanceExtrasRepository,
    private val currentUserId: String,
    private val onTotalsChanged: ((todayTotal: Long, cycleTotal: Long, dailyLimit: Long) -> Unit)? = null,
    private val aiExpenseParser: AiExpenseParser = AiExpenseParser()
) : ViewModel() {

    private val _periodFilter = MutableStateFlow(PeriodFilter.TODAY)
    private val _customDateKey = MutableStateFlow(Formatters.todayDateKey())
    private val _cycleOffset = MutableStateFlow(0)
    private val _customRangeStart = MutableStateFlow(Formatters.shiftDateKey(Formatters.todayDateKey(), -6))
    private val _customRangeEnd = MutableStateFlow(Formatters.todayDateKey())
    private val _selectedTypeFilter = MutableStateFlow<TransactionType?>(null)
    private val _selectedWalletIdFilter = MutableStateFlow<String?>(null)
    private val _selectedCategories = MutableStateFlow<Set<ExpenseCategory>>(emptySet())
    private val _selectedCustomCategoryId = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _summaryRange = MutableStateFlow(SummaryRange.LAST_7_DAYS)

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _aiParseState = MutableStateFlow<UiState<ParsedExpenseDraft>?>(null)
    val aiParseState: StateFlow<UiState<ParsedExpenseDraft>?> = _aiParseState.asStateFlow()

    private val _aiInsightState = MutableStateFlow<UiState<AiFinancialInsight>?>(null)
    val aiInsightState: StateFlow<UiState<AiFinancialInsight>?> = _aiInsightState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private fun <T> Flow<T>.catchFirestore(fallback: T, label: String): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Error observing $label", firestoreError ?: error)
        emit(fallback)
    }

    private val expensesFlow = repository.observeExpenses(currentUserId)
        .map<List<Expense>, UiState<List<Expense>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing expenses", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat catatan transaksi."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val budgetFlow = repository.observeBudgetSettings(currentUserId)
        .catchFirestore(BudgetSettings(userId = currentUserId), "budget")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), BudgetSettings(userId = currentUserId))

    private val recurringFlow = repository.observeRecurringExpenses(currentUserId)
        .catchFirestore(emptyList(), "recurring")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    private val extrasFlow = combine(
        extrasRepository.observeWallets(currentUserId).catchFirestore(emptyList(), "wallets"),
        extrasRepository.observeSavingsGoals(currentUserId).catchFirestore(emptyList(), "savings_goals"),
        extrasRepository.observeCustomCategories(currentUserId).catchFirestore(emptyList(), "custom_categories"),
        extrasRepository.observeDebts(currentUserId).catchFirestore(emptyList(), "debts"),
        extrasRepository.observeFavorites(currentUserId).catchFirestore(emptyList(), "favorites")
    ) { wallets, goals, customCats, debts, favorites ->
        ExtrasBundle(wallets, goals, customCats, debts, favorites)
    }

    private val dateParamsFlow = combine(
        _periodFilter,
        _customDateKey,
        _cycleOffset,
        _customRangeStart,
        _customRangeEnd
    ) { period, dateKey, cycleOffset, rangeStart, rangeEnd ->
        DateFilterParams(period, dateKey, cycleOffset, rangeStart, rangeEnd)
    }

    private val queryParamsFlow = combine(
        _selectedTypeFilter,
        _selectedWalletIdFilter,
        _selectedCategories,
        _selectedCustomCategoryId,
        _searchQuery,
        _summaryRange
    ) { arr: Array<Any?> ->
        @Suppress("UNCHECKED_CAST")
        QueryFilterParams(
            typeFilter = arr[0] as TransactionType?,
            walletIdFilter = arr[1] as String?,
            categories = arr[2] as Set<ExpenseCategory>,
            customCategoryId = arr[3] as String?,
            searchQuery = arr[4] as String,
            summaryRange = arr[5] as SummaryRange
        )
    }

    val dashboardState: StateFlow<ExpenseDashboardState> = combine(
        expensesFlow,
        budgetFlow,
        recurringFlow,
        extrasFlow,
        combine(dateParamsFlow, queryParamsFlow) { d, q -> d to q }
    ) { expensesState, budget, recurringList, extras, (dateParams, queryParams) ->
        computeDashboardState(expensesState, budget, recurringList, extras, dateParams, queryParams)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ExpenseDashboardState())

    private fun computeDashboardState(
        expensesState: UiState<List<Expense>>,
        budget: BudgetSettings,
        recurringList: List<RecurringExpense>,
        extras: ExtrasBundle,
        dateParams: DateFilterParams,
        queryParams: QueryFilterParams
    ): ExpenseDashboardState {
        val allTx = (expensesState as? UiState.Success)?.data.orEmpty()
        val todayKey = Formatters.todayDateKey()
        val yesterdayKey = Formatters.yesterdayDateKey()
        val payday = budget.resolvedPaydayStartDay()

        val currentCycle = Formatters.cycleRangeForPayday(payday, cycleOffset = 0, todayKey = todayKey)
        val selectedCycle = Formatters.cycleRangeForPayday(payday, cycleOffset = dateParams.cycleOffset, todayKey = todayKey)
        val previousCycle = Formatters.cycleRangeForPayday(payday, cycleOffset = -1, todayKey = todayKey)

        val walletBalances = FinanceAnalytics.buildWalletBalances(extras.wallets, allTx)
        val walletNamesById = walletBalances.associate { it.id to it.name }
        val totalWalletBalance = walletBalances.sumOf { it.currentBalance }

        val todayTx = allTx.filter { it.dateKey == todayKey }
        val todayExpenseTotal = todayTx.filter { it.resolvedType() == TransactionType.EXPENSE }.sumOf { it.amount }
        val todayIncomeTotal = todayTx.filter { it.resolvedType() == TransactionType.INCOME }.sumOf { it.amount }

        val currentCycleTx = allTx.filter { it.dateKey >= currentCycle.startDateKey && it.dateKey <= currentCycle.endDateKey }
        val currentCycleExpenses = currentCycleTx.filter { it.resolvedType() == TransactionType.EXPENSE }
        val currentCycleIncomes = currentCycleTx.filter { it.resolvedType() == TransactionType.INCOME }
        val monthTotal = currentCycleExpenses.sumOf { it.amount }
        val cycleTotalIncome = currentCycleIncomes.sumOf { it.amount }
        val activeCycleDays = currentCycleExpenses.map { it.dateKey }.distinct().size.coerceAtLeast(1)
        val monthDailyAverage = if (currentCycleExpenses.isEmpty()) 0L else monthTotal / activeCycleDays

        val previousCycleExpense = allTx
            .filter {
                it.resolvedType() == TransactionType.EXPENSE &&
                    it.dateKey >= previousCycle.startDateKey &&
                    it.dateKey <= previousCycle.endDateKey
            }
            .sumOf { it.amount }
        val cycleDeltaPercent = if (previousCycleExpense > 0L) {
            ((monthTotal - previousCycleExpense).toFloat() / previousCycleExpense.toFloat()) * 100f
        } else null

        if (expensesState is UiState.Success) {
            onTotalsChanged?.invoke(todayExpenseTotal, monthTotal, budget.dailyLimit)
        }

        val monthlyBreakdowns = FinanceAnalytics.calculateCycleCategoryDistribution(allTx, currentCycle)
        val monthSpentByCat = monthlyBreakdowns.associate { it.category to it.total }
        val categoryBudgetStatuses = ExpenseCategory.entries.mapNotNull { category ->
            val limit = budget.limitFor(category)
            if (limit <= 0L) null
            else {
                val spent = monthSpentByCat[category] ?: 0L
                val rawRatio = spent.toFloat() / limit.toFloat()
                CategoryBudgetStatus(
                    category = category,
                    limit = limit,
                    spentThisMonth = spent,
                    ratio = rawRatio.coerceIn(0f, 1f),
                    isOver = spent > limit,
                    isNearLimit = spent <= limit && rawRatio >= 0.8f
                )
            }
        }

        val dueRecurring = recurringList.filter { item ->
            item.active && item.nextDueDateKey.isNotBlank() && item.nextDueDateKey <= todayKey
        }

        val periodFiltered = when (dateParams.period) {
            PeriodFilter.TODAY -> allTx.filter { it.dateKey == dateParams.customDateKey }
            PeriodFilter.YESTERDAY -> allTx.filter { it.dateKey == yesterdayKey }
            PeriodFilter.THIS_MONTH -> allTx.filter {
                it.dateKey >= selectedCycle.startDateKey && it.dateKey <= selectedCycle.endDateKey
            }
            PeriodFilter.CUSTOM_RANGE -> allTx.filter {
                it.dateKey >= dateParams.customRangeStart && it.dateKey <= dateParams.customRangeEnd
            }
            PeriodFilter.ALL -> allTx
        }

        val typeAndWalletFiltered = periodFiltered.filter { tx ->
            val typeOk = queryParams.typeFilter == null || tx.resolvedType() == queryParams.typeFilter
            val walletOk = queryParams.walletIdFilter == null || tx.resolvedWalletId() == queryParams.walletIdFilter
            typeOk && walletOk
        }

        val categoryCounts = typeAndWalletFiltered
            .filter { it.resolvedType() == TransactionType.EXPENSE && it.customCategoryId.isNullOrBlank() }
            .groupingBy { it.resolvedCategory() }
            .eachCount()

        val q = queryParams.searchQuery.trim().lowercase()
        val finalFiltered = typeAndWalletFiltered.filter { tx ->
            val customMatch = if (!queryParams.customCategoryId.isNullOrBlank()) {
                tx.customCategoryId == queryParams.customCategoryId
            } else {
                queryParams.categories.isEmpty() ||
                    (tx.resolvedType() == TransactionType.EXPENSE && tx.resolvedCategory() in queryParams.categories)
            }
            val queryMatch = if (q.isEmpty()) true else {
                val catName = tx.resolveCategoryDisplay(extras.customCategories).displayName.lowercase()
                val walletName = (walletNamesById[tx.resolvedWalletId()] ?: "").lowercase()
                tx.title.lowercase().contains(q) ||
                    (tx.note?.lowercase()?.contains(q) == true) ||
                    catName.contains(q) ||
                    walletName.contains(q)
            }
            customMatch && queryMatch
        }

        val grouped = finalFiltered.groupBy { it.dateKey }
        val filteredExpenseTotal = finalFiltered.filter { it.resolvedType() == TransactionType.EXPENSE }.sumOf { it.amount }
        val filteredIncomeTotal = finalFiltered.filter { it.resolvedType() == TransactionType.INCOME }.sumOf { it.amount }

        val last7Keys = Formatters.lastNDaysKeys(7)
        val totalsByDay = allTx
            .filter { it.resolvedType() == TransactionType.EXPENSE }
            .groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val trendPoints = last7Keys.map { key ->
            DailyTotalPoint(
                dateKey = key,
                dayLabel = Formatters.formatShortDayLabel(key),
                total = totalsByDay[key] ?: 0L,
                isToday = key == todayKey
            )
        }

        val summaryTx = when (queryParams.summaryRange) {
            SummaryRange.LAST_7_DAYS -> {
                val keySet = last7Keys.toSet()
                allTx.filter { it.dateKey in keySet }
            }
            SummaryRange.THIS_MONTH -> currentCycleTx
            SummaryRange.ALL -> allTx
        }
        val summaryExpensesOnly = summaryTx.filter { it.resolvedType() == TransactionType.EXPENSE }
        val summaryTotal = summaryExpensesOnly.sumOf { it.amount }
        val summaryIncomeTotal = summaryTx.filter { it.resolvedType() == TransactionType.INCOME }.sumOf { it.amount }
        val summaryActiveDays = summaryExpensesOnly.map { it.dateKey }.distinct().size.coerceAtLeast(1)
        val summaryDailyAverage = if (summaryExpensesOnly.isEmpty()) 0L else summaryTotal / summaryActiveDays

        val breakdowns = if (summaryTotal <= 0L) emptyList() else {
            summaryExpensesOnly.groupBy { it.resolvedCategory() }
                .map { (cat, items) ->
                    val catTotal = items.sumOf { it.amount }
                    CategoryBreakdown(
                        category = cat,
                        total = catTotal,
                        percentage = (catTotal.toFloat() / summaryTotal.toFloat()).coerceIn(0f, 1f),
                        count = items.size
                    )
                }.sortedByDescending { it.total }
        }
        val flexibleBreakdowns = FinanceAnalytics.calculateFlexibleCategoryBreakdowns(summaryTx, extras.customCategories)
        val highestExpense = summaryExpensesOnly.maxByOrNull { it.amount }

        return ExpenseDashboardState(
            expensesState = expensesState,
            budgetSettings = budget,
            recurringExpenses = recurringList,
            dueRecurringExpenses = dueRecurring,
            wallets = extras.wallets,
            walletBalances = walletBalances,
            walletNamesById = walletNamesById,
            totalWalletBalance = totalWalletBalance,
            savingsGoals = extras.goals,
            customCategories = extras.customCategories,
            debts = extras.debts,
            favorites = extras.favorites,
            periodFilter = dateParams.period,
            customDateKey = dateParams.customDateKey,
            cycleOffset = dateParams.cycleOffset,
            customRangeStart = dateParams.customRangeStart,
            customRangeEnd = dateParams.customRangeEnd,
            activeCycleLabel = if (dateParams.period == PeriodFilter.THIS_MONTH) selectedCycle.label else currentCycle.label,
            selectedTypeFilter = queryParams.typeFilter,
            selectedWalletIdFilter = queryParams.walletIdFilter,
            selectedCategories = queryParams.categories,
            selectedCustomCategoryId = queryParams.customCategoryId,
            categoryCounts = categoryCounts,
            searchQuery = queryParams.searchQuery,
            summaryRange = queryParams.summaryRange,
            todayTotal = todayExpenseTotal,
            todayIncomeTotal = todayIncomeTotal,
            todayCount = todayTx.size,
            monthTotal = monthTotal,
            cycleTotalIncome = cycleTotalIncome,
            previousCycleExpense = previousCycleExpense,
            cycleExpenseDeltaPercent = cycleDeltaPercent,
            netCashflow = cycleTotalIncome - monthTotal,
            monthCount = currentCycleExpenses.size,
            monthDailyAverage = monthDailyAverage,
            filteredExpenses = finalFiltered,
            groupedExpenses = grouped,
            filteredTotal = filteredExpenseTotal,
            filteredIncomeTotal = filteredIncomeTotal,
            last7DaysTrend = trendPoints,
            summaryExpenses = summaryTx,
            summaryTotal = summaryTotal,
            summaryIncomeTotal = summaryIncomeTotal,
            summaryCount = summaryTx.size,
            summaryDailyAverage = summaryDailyAverage,
            categoryBreakdowns = breakdowns,
            flexibleCategoryBreakdowns = flexibleBreakdowns,
            monthlyCategoryBreakdowns = monthlyBreakdowns,
            categoryBudgetStatuses = categoryBudgetStatuses,
            highestExpense = highestExpense
        )
    }

    // --- Filter Controls ---
    fun setPeriodFilter(filter: PeriodFilter) {
        _periodFilter.value = filter
        when (filter) {
            PeriodFilter.TODAY -> _customDateKey.value = Formatters.todayDateKey()
            PeriodFilter.YESTERDAY -> _customDateKey.value = Formatters.yesterdayDateKey()
            PeriodFilter.THIS_MONTH -> _cycleOffset.value = 0
            else -> Unit
        }
    }

    fun shiftSelectedDay(deltaDays: Int) {
        _periodFilter.value = PeriodFilter.TODAY
        _customDateKey.value = Formatters.shiftDateKey(_customDateKey.value, deltaDays)
    }

    fun jumpToToday() {
        _periodFilter.value = PeriodFilter.TODAY
        _customDateKey.value = Formatters.todayDateKey()
    }

    fun shiftCycleOffset(delta: Int) {
        _periodFilter.value = PeriodFilter.THIS_MONTH
        _cycleOffset.value += delta
    }

    fun setCustomDateRange(startKey: String, endKey: String) {
        val (s, e) = if (startKey <= endKey) startKey to endKey else endKey to startKey
        _customRangeStart.value = s
        _customRangeEnd.value = e
        _periodFilter.value = PeriodFilter.CUSTOM_RANGE
    }

    fun setTypeFilter(type: TransactionType?) {
        _selectedTypeFilter.value = type
    }

    fun setWalletFilter(walletId: String?) {
        _selectedWalletIdFilter.value = walletId
    }

    fun toggleCategoryFilter(category: ExpenseCategory?) {
        _selectedCustomCategoryId.value = null
        if (category == null) {
            _selectedCategories.value = emptySet()
        } else {
            val current = _selectedCategories.value
            _selectedCategories.value = if (category in current) current - category else current + category
        }
    }

    fun toggleCustomCategoryFilter(customId: String?) {
        _selectedCategories.value = emptySet()
        _selectedCustomCategoryId.value = if (_selectedCustomCategoryId.value == customId) null else customId
    }

    fun updateSearchQuery(query: String) { _searchQuery.value = query }
    fun setSummaryRange(range: SummaryRange) { _summaryRange.value = range }

    // --- Transaction CRUD ---
    fun saveExpense(
        expenseId: String?,
        title: String,
        amount: Long,
        categoryName: String,
        type: TransactionType = TransactionType.EXPENSE,
        walletId: String = DefaultWalletIds.CASH,
        customCategoryId: String? = null,
        receiptPath: String? = null,
        dateKey: String,
        note: String?,
        saveAsFavorite: Boolean = false,
        onSuccess: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (expenseId.isNullOrBlank()) {
                repository.addExpense(currentUserId, title, amount, categoryName, type, walletId, customCategoryId, receiptPath, dateKey, note)
            } else {
                repository.updateExpense(currentUserId, expenseId, title, amount, categoryName, type, walletId, customCategoryId, receiptPath, dateKey, note)
            }
            if (result.isSuccess && saveAsFavorite) {
                extrasRepository.saveFavoriteTemplate(
                    userId = currentUserId,
                    templateId = null,
                    title = title,
                    amount = amount,
                    categoryName = categoryName,
                    customCategoryId = customCategoryId,
                    type = type,
                    walletId = walletId,
                    note = note
                )
            }
            _isSaving.value = false
            result.onSuccess {
                val label = if (type == TransactionType.INCOME) "Pemasukan" else "Pengeluaran"
                _events.tryEmit(if (expenseId.isNullOrBlank()) "$label dicatat" else "$label diperbarui")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Gagal menyimpan transaksi")
            }
        }
    }

    fun deleteExpense(expenseId: String, onSuccess: () -> Unit = {}) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteExpense(currentUserId, expenseId)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit("Transaksi dihapus")
                onSuccess()
            }.onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Gagal menghapus transaksi") }
        }
    }

    fun recordFavoriteNow(template: FavoriteTemplate) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addExpense(
                userId = currentUserId,
                title = template.title,
                amount = template.amount,
                categoryName = template.category,
                type = template.resolvedType(),
                walletId = template.walletId,
                customCategoryId = template.customCategoryId,
                receiptPath = null,
                dateKey = Formatters.todayDateKey(),
                note = template.note
            )
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit("${template.title} (${Formatters.formatRupiah(template.amount)}) dicatat")
            }.onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Gagal mencatat favorit") }
        }
    }

    // --- Budget & Recurring ---
    fun saveBudget(
        dailyLimit: Long,
        monthlyLimit: Long,
        paydayStartDay: Int = dashboardState.value.budgetSettings.resolvedPaydayStartDay(),
        categoryLimits: Map<String, Long> = dashboardState.value.budgetSettings.categoryLimits
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveBudgetSettings(currentUserId, dailyLimit, monthlyLimit, paydayStartDay, categoryLimits)
            _isSaving.value = false
            result.onSuccess { _events.tryEmit("Pengaturan anggaran disimpan") }
                .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Gagal menyimpan anggaran") }
        }
    }

    fun saveRecurringExpense(
        recurringId: String?, title: String, amount: Long, category: ExpenseCategory,
        frequency: RecurringFrequency, dayOfSchedule: Int, note: String?, active: Boolean, onSuccess: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val nextDue = Formatters.computeInitialDueDateKey(frequency.name, dayOfSchedule)
            val result = repository.saveRecurringExpense(currentUserId, recurringId, title, amount, category, frequency, dayOfSchedule, nextDue, note, active)
            _isSaving.value = false
            result.onSuccess {
                _events.tryEmit(if (recurringId.isNullOrBlank()) "Pengeluaran rutin ditambahkan" else "Pengeluaran rutin diperbarui")
                onSuccess()
            }.onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Gagal menyimpan pengeluaran rutin") }
        }
    }

    fun toggleRecurringActive(recurringId: String, active: Boolean) {
        viewModelScope.launch {
            repository.toggleRecurringActive(currentUserId, recurringId, active)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal memperbarui status rutin") }
        }
    }

    fun deleteRecurringExpense(recurringId: String, onSuccess: () -> Unit = {}) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteRecurringExpense(currentUserId, recurringId)
            _isSaving.value = false
            result.onSuccess { _events.tryEmit("Jadwal rutin dihapus"); onSuccess() }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus jadwal rutin") }
        }
    }

    fun recordRecurringNow(recurring: RecurringExpense) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.recordRecurringOccurrence(currentUserId, recurring)
            _isSaving.value = false
            result.onSuccess { _events.tryEmit("${recurring.title} dicatat & jadwal diperbarui") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal mencatat pengeluaran rutin") }
        }
    }

    // --- Wallets, Savings, Custom Categories, Debts, Favorites ---
    fun saveWallet(walletId: String?, name: String, kind: WalletKind, initialBalance: Long, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = extrasRepository.saveWallet(currentUserId, walletId, name, kind, initialBalance)
            _isSaving.value = false
            res.onSuccess { _events.tryEmit("Dompet disimpan"); onSuccess() }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menyimpan dompet") }
        }
    }

    fun deleteWallet(walletId: String) {
        viewModelScope.launch {
            extrasRepository.deleteWallet(currentUserId, walletId)
                .onSuccess { _events.tryEmit("Dompet dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus dompet") }
        }
    }

    fun saveSavingsGoal(goalId: String?, title: String, targetAmount: Long, savedAmount: Long, iconKey: GoalIconKey, targetDateKey: String?, note: String?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = extrasRepository.saveSavingsGoal(currentUserId, goalId, title, targetAmount, savedAmount, iconKey, targetDateKey, note)
            _isSaving.value = false
            res.onSuccess { _events.tryEmit("Target tabungan disimpan"); onSuccess() }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menyimpan target tabungan") }
        }
    }

    fun depositToSavingsGoal(goal: SavingsGoal, amount: Long) {
        viewModelScope.launch {
            extrasRepository.depositToSavingsGoal(currentUserId, goal, amount)
                .onSuccess { _events.tryEmit("Setoran ${Formatters.formatRupiah(amount)} ditambahkan") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menyetor tabungan") }
        }
    }

    fun deleteSavingsGoal(goalId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            extrasRepository.deleteSavingsGoal(currentUserId, goalId)
                .onSuccess { _events.tryEmit("Target tabungan dihapus"); onSuccess() }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus target tabungan") }
        }
    }

    fun saveCustomCategory(categoryId: String?, name: String, iconKey: CustomCategoryIcon, colorHex: Long, applyType: CategoryApplyType, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = extrasRepository.saveCustomCategory(currentUserId, categoryId, name, iconKey, colorHex, applyType)
            _isSaving.value = false
            res.onSuccess { _events.tryEmit("Kategori kustom disimpan"); onSuccess() }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menyimpan kategori kustom") }
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        viewModelScope.launch {
            extrasRepository.deleteCustomCategory(currentUserId, categoryId)
                .onSuccess { _events.tryEmit("Kategori kustom dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus kategori kustom") }
        }
    }

    fun saveDebtRecord(debtId: String?, personName: String, title: String, amount: Long, debtType: DebtType, dueDateKey: String?, settled: Boolean, note: String?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = extrasRepository.saveDebtRecord(currentUserId, debtId, personName, title, amount, debtType, dueDateKey, settled, note)
            _isSaving.value = false
            res.onSuccess { _events.tryEmit("Catatan utang/piutang disimpan"); onSuccess() }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menyimpan catatan") }
        }
    }

    fun saveSplitBillReceivables(title: String, perPersonAmount: Long, friendNames: List<String>, dueDateKey: String?, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = extrasRepository.saveSplitBillReceivables(currentUserId, title, perPersonAmount, friendNames, dueDateKey)
            _isSaving.value = false
            res.onSuccess { _events.tryEmit("${friendNames.size} tagihan patungan dibuat"); onSuccess() }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal membuat split bill") }
        }
    }

    fun toggleDebtSettled(debtId: String, settled: Boolean) {
        viewModelScope.launch {
            extrasRepository.toggleDebtSettled(currentUserId, debtId, settled)
                .onSuccess { _events.tryEmit(if (settled) "Ditandai lunas" else "Dibuka kembali") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal mengubah status") }
        }
    }

    fun deleteDebtRecord(debtId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            extrasRepository.deleteDebtRecord(currentUserId, debtId)
                .onSuccess { _events.tryEmit("Catatan dihapus"); onSuccess() }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus catatan") }
        }
    }

    fun deleteFavoriteTemplate(templateId: String) {
        viewModelScope.launch {
            extrasRepository.deleteFavoriteTemplate(currentUserId, templateId)
                .onSuccess { _events.tryEmit("Template favorit dihapus") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Gagal menghapus template") }
        }
    }

    // --- AI Features ---
    fun generateAiFinancialInsight() {
        val st = dashboardState.value
        val topCats = st.flexibleCategoryBreakdowns.take(4).joinToString(", ") {
            "${it.displayName} ${Formatters.formatRupiah(it.total)} (${(it.percentage * 100).toInt()}%)"
        }.ifBlank { "Belum ada pengeluaran tercatat" }
        viewModelScope.launch {
            _aiInsightState.value = UiState.Loading
            val res = aiExpenseParser.generateFinancialInsight(
                cycleLabel = st.activeCycleLabel,
                currentExpenseTotal = st.monthTotal,
                previousExpenseTotal = st.previousCycleExpense,
                currentIncomeTotal = st.cycleTotalIncome,
                monthlyLimit = st.budgetSettings.monthlyLimit,
                topCategoriesSummary = topCats
            )
            res.onSuccess { _aiInsightState.value = UiState.Success(it) }
                .onFailure { err -> _aiInsightState.value = UiState.Error(err.localizedMessage ?: "Gagal menganalisis keuangan.") }
        }
    }

    fun parseQuickExpenseText(rawText: String) {
        viewModelScope.launch {
            _aiParseState.value = UiState.Loading
            aiExpenseParser.parseQuickText(rawText, Formatters.todayDateKey())
                .onSuccess { _aiParseState.value = UiState.Success(it) }
                .onFailure { _aiParseState.value = UiState.Error(it.localizedMessage ?: "Gagal memproses teks pengeluaran.") }
        }
    }

    fun parseReceiptFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _aiParseState.value = UiState.Loading
            aiExpenseParser.parseReceiptUri(context, uri, Formatters.todayDateKey())
                .onSuccess { _aiParseState.value = UiState.Success(it) }
                .onFailure { _aiParseState.value = UiState.Error(it.localizedMessage ?: "Gagal memindai gambar struk.") }
        }
    }

    fun parseReceiptFromBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            _aiParseState.value = UiState.Loading
            aiExpenseParser.parseReceiptImage(bitmap, Formatters.todayDateKey())
                .onSuccess { _aiParseState.value = UiState.Success(it) }
                .onFailure { _aiParseState.value = UiState.Error(it.localizedMessage ?: "Gagal memindai foto struk.") }
        }
    }

    fun clearAiParseState() { _aiParseState.value = null }
    fun emitMessage(message: String) { _events.tryEmit(message) }

    private data class ExtrasBundle(
        val wallets: List<WalletAccount>,
        val goals: List<SavingsGoal>,
        val customCategories: List<CustomCategory>,
        val debts: List<DebtRecord>,
        val favorites: List<FavoriteTemplate>
    )

    private data class DateFilterParams(
        val period: PeriodFilter,
        val customDateKey: String,
        val cycleOffset: Int,
        val customRangeStart: String,
        val customRangeEnd: String
    )

    private data class QueryFilterParams(
        val typeFilter: TransactionType?,
        val walletIdFilter: String?,
        val categories: Set<ExpenseCategory>,
        val customCategoryId: String?,
        val searchQuery: String,
        val summaryRange: SummaryRange
    )

    private companion object {
        const val TAG = "ExpenseViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
