package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CategoryApplyType
import com.example.data.model.CustomCategory
import com.example.data.model.CustomCategoryIcon
import com.example.data.model.DebtRecord
import com.example.data.model.DebtType
import com.example.data.model.DefaultWalletIds
import com.example.data.model.ExpenseCategory
import com.example.data.model.FavoriteTemplate
import com.example.data.model.GoalIconKey
import com.example.data.model.IncomeCategory
import com.example.data.model.SavingsGoal
import com.example.data.model.TransactionType
import com.example.data.model.WalletAccount
import com.example.data.model.WalletKind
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

class FinanceExtrasRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google sebelum mengakses data.")
        check(uid == expectedUserId) { "Sesi pengguna berubah; operasi dibatalkan." }
        return uid
    }

    private inline fun <reified T> observeUserCollection(
        userId: String,
        collectionName: String,
        crossinline sorter: (List<T>) -> List<T>
    ): Flow<List<T>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/$collectionName"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        T::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    sorter(items)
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

    fun observeWallets(userId: String): Flow<List<WalletAccount>> =
        observeUserCollection<WalletAccount>(userId, "wallets") { list ->
            list.sortedBy { it.name.lowercase() }
        }

    fun observeSavingsGoals(userId: String): Flow<List<SavingsGoal>> =
        observeUserCollection<SavingsGoal>(userId, "savings_goals") { list ->
            list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeCustomCategories(userId: String): Flow<List<CustomCategory>> =
        observeUserCollection<CustomCategory>(userId, "custom_categories") { list ->
            list.sortedBy { it.name.lowercase() }
        }

    fun observeDebts(userId: String): Flow<List<DebtRecord>> =
        observeUserCollection<DebtRecord>(userId, "debts") { list ->
            list.sortedWith(
                compareBy<DebtRecord> { it.settled }
                    .thenBy { it.dueDateKey?.ifBlank { "9999-12-31" } ?: "9999-12-31" }
                    .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
            )
        }

    fun observeFavorites(userId: String): Flow<List<FavoriteTemplate>> =
        observeUserCollection<FavoriteTemplate>(userId, "favorite_templates") { list ->
            list.sortedBy { it.title.lowercase() }
        }

    suspend fun saveWallet(
        userId: String,
        walletId: String?,
        name: String,
        walletKind: WalletKind,
        initialBalance: Long
    ): Result<Unit> {
        var path = "users/$userId/wallets"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            require(cleanName.length in 1..40) { "Nama dompet harus 1–40 karakter." }
            require(initialBalance in 0L..10_000_000_000L) { "Saldo awal tidak valid." }

            val col = db.collection("users").document(uid).collection("wallets")
            if (walletId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "walletKind" to walletKind.name,
                        "initialBalance" to initialBalance,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = col.document(walletId)
                path = docRef.path
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(
                        mapOf(
                            "name" to cleanName,
                            "walletKind" to walletKind.name,
                            "initialBalance" to initialBalance,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "name" to cleanName,
                            "walletKind" to walletKind.name,
                            "initialBalance" to initialBalance,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWallet(userId: String, walletId: String): Result<Unit> {
        val path = "users/$userId/wallets/$walletId"
        return try {
            val uid = requireUserId(userId)
            require(walletId.isNotBlank()) { "ID dompet tidak valid." }
            db.collection("users").document(uid).collection("wallets").document(walletId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSavingsGoal(
        userId: String,
        goalId: String?,
        title: String,
        targetAmount: Long,
        savedAmount: Long,
        iconKey: GoalIconKey,
        targetDateKey: String?,
        note: String?
    ): Result<Unit> {
        var path = "users/$userId/savings_goals"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            val cleanDate = targetDateKey?.trim()?.takeIf { DATE_REGEX.matches(it) }
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(160)
            require(cleanTitle.length in 1..80) { "Nama target tabungan 1–80 karakter." }
            require(targetAmount in 1L..10_000_000_000L) { "Target nominal minimal Rp 1." }
            require(savedAmount in 0L..10_000_000_000L) { "Saldo terkumpul tidak valid." }

            val col = db.collection("users").document(uid).collection("savings_goals")
            if (goalId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "targetAmount" to targetAmount,
                    "savedAmount" to savedAmount,
                    "iconKey" to iconKey.name,
                    "targetDateKey" to cleanDate,
                    "note" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = col.document(goalId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "targetAmount" to targetAmount,
                        "savedAmount" to savedAmount,
                        "iconKey" to iconKey.name,
                        "targetDateKey" to (cleanDate ?: ""),
                        "note" to (cleanNote ?: ""),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun depositToSavingsGoal(
        userId: String,
        goal: SavingsGoal,
        depositAmount: Long
    ): Result<Unit> {
        val path = "users/$userId/savings_goals/${goal.id}"
        return try {
            val uid = requireUserId(userId)
            require(goal.id.isNotBlank()) { "ID target tabungan tidak valid." }
            require(depositAmount in 1L..1_000_000_000L) { "Nominal setoran minimal Rp 1." }
            val nextSaved = (goal.savedAmount + depositAmount).coerceAtMost(10_000_000_000L)
            db.collection("users").document(uid).collection("savings_goals").document(goal.id)
                .update(
                    mapOf(
                        "savedAmount" to nextSaved,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavingsGoal(userId: String, goalId: String): Result<Unit> {
        val path = "users/$userId/savings_goals/$goalId"
        return try {
            val uid = requireUserId(userId)
            require(goalId.isNotBlank()) { "ID target tabungan tidak valid." }
            db.collection("users").document(uid).collection("savings_goals").document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCustomCategory(
        userId: String,
        categoryId: String?,
        name: String,
        iconKey: CustomCategoryIcon,
        colorHex: Long,
        applyType: CategoryApplyType
    ): Result<Unit> {
        var path = "users/$userId/custom_categories"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            require(cleanName.length in 1..30) { "Nama kategori harus 1–30 karakter." }
            val col = db.collection("users").document(uid).collection("custom_categories")
            if (categoryId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "iconKey" to iconKey.name,
                        "colorHex" to colorHex,
                        "categoryType" to applyType.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = col.document(categoryId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "iconKey" to iconKey.name,
                        "colorHex" to colorHex,
                        "categoryType" to applyType.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomCategory(userId: String, categoryId: String): Result<Unit> {
        val path = "users/$userId/custom_categories/$categoryId"
        return try {
            val uid = requireUserId(userId)
            require(categoryId.isNotBlank()) { "ID kategori tidak valid." }
            db.collection("users").document(uid).collection("custom_categories").document(categoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDebtRecord(
        userId: String,
        debtId: String?,
        personName: String,
        title: String,
        amount: Long,
        debtType: DebtType,
        dueDateKey: String?,
        settled: Boolean,
        note: String?
    ): Result<Unit> {
        var path = "users/$userId/debts"
        return try {
            val uid = requireUserId(userId)
            val cleanPerson = personName.trim()
            val cleanTitle = title.trim()
            val cleanDue = dueDateKey?.trim()?.takeIf { DATE_REGEX.matches(it) }
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(160)
            require(cleanPerson.length in 1..60) { "Nama orang harus 1–60 karakter." }
            require(cleanTitle.length in 1..80) { "Judul catatan harus 1–80 karakter." }
            require(amount in 1L..1_000_000_000L) { "Nominal harus Rp 1 – Rp 1.000.000.000." }

            val col = db.collection("users").document(uid).collection("debts")
            if (debtId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "personName" to cleanPerson,
                    "title" to cleanTitle,
                    "amount" to amount,
                    "debtType" to debtType.name,
                    "dueDateKey" to cleanDue,
                    "settled" to settled,
                    "note" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = col.document(debtId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "personName" to cleanPerson,
                        "title" to cleanTitle,
                        "amount" to amount,
                        "debtType" to debtType.name,
                        "dueDateKey" to (cleanDue ?: ""),
                        "settled" to settled,
                        "note" to (cleanNote ?: ""),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSplitBillReceivables(
        userId: String,
        title: String,
        perPersonAmount: Long,
        friendNames: List<String>,
        dueDateKey: String?
    ): Result<Unit> {
        val path = "users/$userId/debts"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            val cleanFriends = friendNames.map { it.trim() }.filter { it.isNotEmpty() }.take(15)
            val cleanDue = dueDateKey?.trim()?.takeIf { DATE_REGEX.matches(it) }
            require(cleanTitle.length in 1..80) { "Judul patungan harus 1–80 karakter." }
            require(cleanFriends.isNotEmpty()) { "Masukkan minimal 1 nama teman." }
            require(perPersonAmount in 1L..1_000_000_000L) { "Nominal patungan harus lebih dari Rp 0." }

            val col = db.collection("users").document(uid).collection("debts")
            db.runBatch { batch ->
                cleanFriends.forEach { friend ->
                    val ref = col.document()
                    val payload = mutableMapOf<String, Any?>(
                        "userId" to uid,
                        "personName" to friend.take(60),
                        "title" to cleanTitle,
                        "amount" to perPersonAmount,
                        "debtType" to DebtType.RECEIVABLE.name,
                        "dueDateKey" to cleanDue,
                        "settled" to false,
                        "note" to "Patungan (Split Bill)",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(ref, payload)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleDebtSettled(userId: String, debtId: String, settled: Boolean): Result<Unit> {
        val path = "users/$userId/debts/$debtId"
        return try {
            val uid = requireUserId(userId)
            require(debtId.isNotBlank()) { "ID catatan tidak valid." }
            db.collection("users").document(uid).collection("debts").document(debtId)
                .update(
                    mapOf(
                        "settled" to settled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDebtRecord(userId: String, debtId: String): Result<Unit> {
        val path = "users/$userId/debts/$debtId"
        return try {
            val uid = requireUserId(userId)
            require(debtId.isNotBlank()) { "ID catatan tidak valid." }
            db.collection("users").document(uid).collection("debts").document(debtId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveFavoriteTemplate(
        userId: String,
        templateId: String?,
        title: String,
        amount: Long,
        categoryName: String,
        customCategoryId: String?,
        type: TransactionType,
        walletId: String,
        note: String?
    ): Result<Unit> {
        var path = "users/$userId/favorite_templates"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(160)
            val cleanWalletId = walletId.trim().ifBlank { DefaultWalletIds.CASH }.take(64)
            val cleanCustomId = customCategoryId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
            val safeCategory = if (type == TransactionType.INCOME) {
                IncomeCategory.fromRaw(categoryName).name
            } else {
                ExpenseCategory.fromRaw(categoryName).name
            }
            require(cleanTitle.length in 1..80) { "Nama favorit harus 1–80 karakter." }
            require(amount in 1L..1_000_000_000L) { "Nominal favorit harus Rp 1 – Rp 1.000.000.000." }

            val col = db.collection("users").document(uid).collection("favorite_templates")
            if (templateId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "amount" to amount,
                    "category" to safeCategory,
                    "customCategoryId" to cleanCustomId,
                    "type" to type.name,
                    "walletId" to cleanWalletId,
                    "note" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val docRef = col.document(templateId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "amount" to amount,
                        "category" to safeCategory,
                        "customCategoryId" to (cleanCustomId ?: ""),
                        "type" to type.name,
                        "walletId" to cleanWalletId,
                        "note" to (cleanNote ?: ""),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFavoriteTemplate(userId: String, templateId: String): Result<Unit> {
        val path = "users/$userId/favorite_templates/$templateId"
        return try {
            val uid = requireUserId(userId)
            require(templateId.isNotBlank()) { "ID favorit tidak valid." }
            db.collection("users").document(uid).collection("favorite_templates").document(templateId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private companion object {
        val DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    }
}
