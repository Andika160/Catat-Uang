package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.BudgetSettings
import com.example.data.model.DefaultWalletIds
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.RecurringExpense
import com.example.data.model.RecurringFrequency
import com.example.data.model.TransactionType
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ExpenseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum mengakses data.")
        check(uid == expectedUserId) { "Sesi pengguna berubah; operasi dibatalkan." }
        return uid
    }

    fun observeExpenses(userId: String): Flow<List<Expense>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/expenses"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("expenses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Expense::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Expense> { it.dateKey }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBudgetSettings(userId: String): Flow<BudgetSettings> = flow {
        if (userId.isBlank()) {
            emit(BudgetSettings())
            return@flow
        }
        val path = "users/$userId/settings/budget"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("settings")
                .document("budget")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            BudgetSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: BudgetSettings(userId = userId)
                    } else {
                        BudgetSettings(userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRecurringExpenses(userId: String): Flow<List<RecurringExpense>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/recurring_expenses"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("recurring_expenses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RecurringExpense::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<RecurringExpense> { it.active }
                            .thenBy { it.nextDueDateKey }
                            .thenBy { it.title }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addExpense(
        userId: String,
        title: String,
        amount: Long,
        categoryName: String,
        type: TransactionType = TransactionType.EXPENSE,
        walletId: String = DefaultWalletIds.CASH,
        customCategoryId: String? = null,
        receiptPath: String? = null,
        dateKey: String,
        note: String?
    ): Result<Unit> {
        var docPath = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
            val cleanWalletId = walletId.trim().ifBlank { DefaultWalletIds.CASH }.take(64)
            val cleanCustomCatId = customCategoryId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
            val cleanReceiptPath = receiptPath?.trim()?.takeIf { it.isNotEmpty() }?.take(240)
            val safeCategory = resolveSafeCategoryName(categoryName, type)
            validateExpenseFields(cleanTitle, amount, dateKey, cleanNote)

            val docRef = db.collection("users")
                .document(uid)
                .collection("expenses")
                .document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "amount" to amount,
                "category" to safeCategory,
                "type" to type.name,
                "walletId" to cleanWalletId,
                "customCategoryId" to cleanCustomCatId,
                "receiptPath" to cleanReceiptPath,
                "dateKey" to dateKey,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateExpense(
        userId: String,
        expenseId: String,
        title: String,
        amount: Long,
        categoryName: String,
        type: TransactionType = TransactionType.EXPENSE,
        walletId: String = DefaultWalletIds.CASH,
        customCategoryId: String? = null,
        receiptPath: String? = null,
        dateKey: String,
        note: String?
    ): Result<Unit> {
        var docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "ID pengeluaran tidak valid." }
            val cleanTitle = title.trim()
            val cleanNote = note?.trim() ?: ""
            val cleanWalletId = walletId.trim().ifBlank { DefaultWalletIds.CASH }.take(64)
            val cleanCustomCatId = customCategoryId?.trim()?.take(64) ?: ""
            val cleanReceiptPath = receiptPath?.trim()?.take(240) ?: ""
            val safeCategory = resolveSafeCategoryName(categoryName, type)
            validateExpenseFields(cleanTitle, amount, dateKey, cleanNote)

            val docRef = db.collection("users")
                .document(uid)
                .collection("expenses")
                .document(expenseId)
            docPath = docRef.path

            val updates = mapOf(
                "title" to cleanTitle,
                "amount" to amount,
                "category" to safeCategory,
                "type" to type.name,
                "walletId" to cleanWalletId,
                "customCategoryId" to cleanCustomCatId,
                "receiptPath" to cleanReceiptPath,
                "dateKey" to dateKey,
                "note" to cleanNote,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        var docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "ID pengeluaran tidak valid." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("expenses")
                .document(expenseId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveBudgetSettings(
        userId: String,
        dailyLimit: Long,
        monthlyLimit: Long,
        paydayStartDay: Int,
        categoryLimits: Map<String, Long>
    ): Result<Unit> {
        val docPath = "users/$userId/settings/budget"
        return try {
            val uid = requireUserId(userId)
            require(dailyLimit in 0L..1_000_000_000L) {
                "Batas harian harus antara Rp 0 hingga Rp 1.000.000.000."
            }
            require(monthlyLimit in 0L..10_000_000_000L) {
                "Batas bulanan harus antara Rp 0 hingga Rp 10.000.000.000."
            }
            val safePayday = paydayStartDay.coerceIn(1, 28)
            val allowedKeys = ExpenseCategory.entries.map { it.name }.toSet()
            val cleanCategoryLimits = categoryLimits
                .filterKeys { it in allowedKeys }
                .filterValues { it in 1L..10_000_000_000L }

            val docRef = db.collection("users")
                .document(uid)
                .collection("settings")
                .document("budget")

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "dailyLimit" to dailyLimit,
                        "monthlyLimit" to monthlyLimit,
                        "paydayStartDay" to safePayday,
                        "categoryLimits" to cleanCategoryLimits,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dailyLimit" to dailyLimit,
                        "monthlyLimit" to monthlyLimit,
                        "paydayStartDay" to safePayday,
                        "categoryLimits" to cleanCategoryLimits,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun resolveSafeCategoryName(raw: String, type: TransactionType): String {
        val upper = raw.trim().uppercase()
        return if (type == TransactionType.INCOME) {
            IncomeCategory.fromRaw(upper).name
        } else {
            ExpenseCategory.fromRaw(upper).name
        }
    }

    suspend fun saveRecurringExpense(
        userId: String,
        recurringId: String?,
        title: String,
        amount: Long,
        category: ExpenseCategory,
        frequency: RecurringFrequency,
        dayOfSchedule: Int,
        nextDueDateKey: String,
        note: String?,
        active: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/recurring_expenses"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
            val boundedDay = if (frequency == RecurringFrequency.WEEKLY) {
                dayOfSchedule.coerceIn(1, 7)
            } else {
                dayOfSchedule.coerceIn(1, 31)
            }
            validateExpenseFields(cleanTitle, amount, nextDueDateKey, cleanNote)

            val collection = db.collection("users")
                .document(uid)
                .collection("recurring_expenses")

            if (recurringId.isNullOrBlank()) {
                val docRef = collection.document()
                docPath = docRef.path
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "amount" to amount,
                    "category" to category.name,
                    "frequency" to frequency.name,
                    "dayOfSchedule" to boundedDay,
                    "nextDueDateKey" to nextDueDateKey,
                    "note" to cleanNote,
                    "active" to active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = collection.document(recurringId)
                docPath = docRef.path
                val updates = mapOf(
                    "title" to cleanTitle,
                    "amount" to amount,
                    "category" to category.name,
                    "frequency" to frequency.name,
                    "dayOfSchedule" to boundedDay,
                    "nextDueDateKey" to nextDueDateKey,
                    "note" to (cleanNote ?: ""),
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleRecurringActive(
        userId: String,
        recurringId: String,
        active: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/recurring_expenses/$recurringId"
        return try {
            val uid = requireUserId(userId)
            require(recurringId.isNotBlank()) { "ID pengeluaran rutin tidak valid." }
            db.collection("users")
                .document(uid)
                .collection("recurring_expenses")
                .document(recurringId)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRecurringExpense(userId: String, recurringId: String): Result<Unit> {
        val docPath = "users/$userId/recurring_expenses/$recurringId"
        return try {
            val uid = requireUserId(userId)
            require(recurringId.isNotBlank()) { "ID pengeluaran rutin tidak valid." }
            db.collection("users")
                .document(uid)
                .collection("recurring_expenses")
                .document(recurringId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordRecurringOccurrence(
        userId: String,
        recurring: RecurringExpense,
        recordDateKey: String = Formatters.todayDateKey()
    ): Result<Unit> {
        val docPath = "users/$userId/recurring_expenses/${recurring.id}"
        return try {
            val uid = requireUserId(userId)
            require(recurring.id.isNotBlank()) { "ID pengeluaran rutin tidak valid." }
            val userDoc = db.collection("users").document(uid)
            val recurringRef = userDoc.collection("recurring_expenses").document(recurring.id)
            val expenseRef = userDoc.collection("expenses").document()

            val baseKey = if (recurring.nextDueDateKey.isNotBlank()) recurring.nextDueDateKey else recordDateKey
            var nextDue = Formatters.computeNextDueDateKey(baseKey, recurring.frequency, recurring.dayOfSchedule)
            while (nextDue <= recordDateKey) {
                nextDue = Formatters.computeNextDueDateKey(nextDue, recurring.frequency, recurring.dayOfSchedule)
            }

            val cleanNote = recurring.note?.trim()?.takeIf { it.isNotEmpty() } ?: "Otomatis (${recurring.resolvedFrequency().label})"
            val expensePayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to recurring.title.trim().take(80),
                "amount" to recurring.amount,
                "category" to recurring.resolvedCategory().name,
                "dateKey" to recordDateKey,
                "note" to cleanNote.take(160),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.runTransaction { tx ->
                tx.set(expenseRef, expensePayload)
                tx.update(
                    recurringRef,
                    mapOf(
                        "nextDueDateKey" to nextDue,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun validateExpenseFields(
        title: String,
        amount: Long,
        dateKey: String,
        note: String?
    ) {
        require(title.length in 1..80) { "Nama pengeluaran harus 1–80 karakter." }
        require(amount in 1L..1_000_000_000L) { "Nominal harus antara Rp 1 hingga Rp 1.000.000.000." }
        require(DATE_KEY_REGEX.matches(dateKey)) { "Format tanggal harus YYYY-MM-DD." }
        if (note != null) {
            require(note.length <= 160) { "Catatan maksimal 160 karakter." }
        }
    }

    private companion object {
        val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    }
}
