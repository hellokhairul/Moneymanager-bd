package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.entity.*
import com.example.data.preferences.AppPreferences
import com.example.notification.NotificationHelper
import com.example.sync.FirebaseSyncManager
import com.example.sync.SyncState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

data class DashboardSummary(
    val totalBalance: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val monthlyExpense: Double = 0.0,
    val monthlySavings: Double = 0.0,
    val totalDena: Double = 0.0,
    val totalPaona: Double = 0.0,
    val totalSavingsFund: Double = 0.0,
    val categoryExpenses: Map<String, Double> = emptyMap(),
    val dailyExpenses: Map<String, Double> = emptyMap(),
    val totalMonthlyBudget: Double = 0.0
)

@OptIn(ExperimentalCoroutinesApi::class)
class MoneyManagerViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val db = AppDatabase.getDatabase(application)
    private val prefs = AppPreferences(application)
    private val syncManager = FirebaseSyncManager(application)

    private val monthFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
    private val dayFormat = SimpleDateFormat("dd MMM", Locale.getDefault())

    val userMobileFlow = MutableStateFlow(prefs.currentUserMobile ?: "")
    val selectedMonth = MutableStateFlow(monthFormat.format(Date()))
    val syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val budgetExceededAlert = MutableStateFlow<String?>(null)

    val currentMobile: String
        get() = prefs.currentUserMobile ?: ""

    init {
        // Refresh mobile on start
        userMobileFlow.value = prefs.currentUserMobile ?: ""
        triggerAutoSync()
    }

    fun refreshUser() {
        userMobileFlow.value = prefs.currentUserMobile ?: ""
        triggerAutoSync()
    }

    // Transactions Flow
    val allTransactions: StateFlow<List<TransactionEntity>> =
        userMobileFlow
            .flatMapLatest { mobile ->
                if (mobile.isEmpty()) flowOf(emptyList())
                else db.transactionDao().getAllTransactionsFlow(mobile)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Dena-Paona Flow
    val denaPaonaList: StateFlow<List<DenaPaonaEntity>> =
        userMobileFlow
            .flatMapLatest { mobile ->
                if (mobile.isEmpty()) flowOf(emptyList())
                else db.denaPaonaDao().getAllDenaPaonaFlow(mobile)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Savings Flow
    val savingsList: StateFlow<List<SavingsEntity>> =
        userMobileFlow
            .flatMapLatest { mobile ->
                if (mobile.isEmpty()) flowOf(emptyList())
                else db.savingsDao().getAllSavingsFlow(mobile)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Budgets Flow
    val monthlyBudgets: StateFlow<List<BudgetEntity>> =
        combine(userMobileFlow, selectedMonth) { mobile, month ->
            Pair(mobile, month)
        }.flatMapLatest { (mobile, month) ->
            if (mobile.isEmpty()) flowOf(emptyList())
            else db.budgetDao().getBudgetsForMonthFlow(mobile, month)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Wallets Flow
    val walletsList: StateFlow<List<WalletEntity>> =
        userMobileFlow
            .flatMapLatest { mobile ->
                if (mobile.isEmpty()) flowOf(emptyList())
                else {
                    ensureDefaultWallets(mobile)
                    db.walletDao().getWalletsFlow(mobile)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Recurring Transactions Flow
    val recurringList: StateFlow<List<RecurringTransactionEntity>> =
        userMobileFlow
            .flatMapLatest { mobile ->
                if (mobile.isEmpty()) flowOf(emptyList())
                else db.recurringTransactionDao().getRecurringFlow(mobile)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Dashboard Summary derived from flows
    val dashboardSummary: StateFlow<DashboardSummary> =
        combine(allTransactions, denaPaonaList, savingsList, monthlyBudgets, selectedMonth) { txs, dpList, savList, budgets, month ->
            var allTimeIncome = 0.0
            var allTimeExpense = 0.0

            var mIncome = 0.0
            var mExpense = 0.0

            val catExpenses = mutableMapOf<String, Double>()
            val dailyExp = mutableMapOf<String, Double>()

            // Month boundary timestamps
            val cal = Calendar.getInstance()
            try {
                cal.time = monthFormat.parse(month) ?: Date()
            } catch (_: Exception) {}
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            val monthStart = cal.timeInMillis

            cal.add(Calendar.MONTH, 1)
            val monthEnd = cal.timeInMillis

            txs.forEach { t ->
                if (t.type == "INCOME") {
                    allTimeIncome += t.amount
                    if (t.date in monthStart until monthEnd) {
                        mIncome += t.amount
                    }
                } else {
                    allTimeExpense += t.amount
                    if (t.date in monthStart until monthEnd) {
                        mExpense += t.amount
                        catExpenses[t.category] = (catExpenses[t.category] ?: 0.0) + t.amount

                        val dayLabel = dayFormat.format(Date(t.date))
                        dailyExp[dayLabel] = (dailyExp[dayLabel] ?: 0.0) + t.amount
                    }
                }
            }

            val totalBalance = allTimeIncome - allTimeExpense

            val totalDena = dpList.filter { it.type == "DENA" && !it.isSettled }
                .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) }
            val totalPaona = dpList.filter { it.type == "PAONA" && !it.isSettled }
                .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) }

            val totalSavings = savList.sumOf { it.currentAmount }

            val totalBudget = budgets.find { it.category == "TOTAL" }?.amount
                ?: budgets.sumOf { it.amount }

            DashboardSummary(
                totalBalance = totalBalance,
                monthlyIncome = mIncome,
                monthlyExpense = mExpense,
                monthlySavings = mIncome - mExpense,
                totalDena = totalDena,
                totalPaona = totalPaona,
                totalSavingsFund = totalSavings,
                categoryExpenses = catExpenses,
                dailyExpenses = dailyExp,
                totalMonthlyBudget = totalBudget
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    fun setSelectedMonth(month: String) {
        selectedMonth.value = month
    }

    fun clearBudgetAlert() {
        budgetExceededAlert.value = null
    }

    // --- Transactions ---
    fun addTransaction(
        type: String,
        amount: Double,
        category: String,
        paymentMethod: String,
        date: Long,
        note: String
    ) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        if (mobile.isEmpty() || amount <= 0.0) return
        viewModelScope.launch {
            val entity = TransactionEntity(
                id = UUID.randomUUID().toString(),
                userMobile = mobile,
                type = type,
                amount = amount,
                category = category,
                paymentMethod = paymentMethod,
                date = date,
                note = note,
                createdAt = System.currentTimeMillis(),
                isSynced = false
            )
            db.transactionDao().insertTransaction(entity)

            // Adjust wallet balance
            adjustWalletForTransaction(mobile, paymentMethod, type, amount)

            // Check budget alert if this is an expense
            if (type == "EXPENSE") {
                checkBudgetLimit(category, amount)
            }
            triggerAutoSync()
        }
    }

    fun updateTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            db.transactionDao().updateTransaction(transaction.copy(isSynced = false))
            triggerAutoSync()
        }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            db.transactionDao().deleteTransaction(transaction)
            // Reverse wallet adjustment
            val reverseType = if (transaction.type == "INCOME") "EXPENSE" else "INCOME"
            adjustWalletForTransaction(transaction.userMobile, transaction.paymentMethod, reverseType, transaction.amount)
            triggerAutoSync()
        }
    }

    fun importTransactions(
        transactions: List<TransactionEntity>,
        onComplete: (count: Int) -> Unit
    ) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        if (mobile.isEmpty() || transactions.isEmpty()) {
            onComplete(0)
            return
        }

        viewModelScope.launch {
            val readyTransactions = transactions.map { t ->
                t.copy(userMobile = mobile, isSynced = false)
            }
            db.transactionDao().insertAll(readyTransactions)

            for (t in readyTransactions) {
                adjustWalletForTransaction(mobile, t.paymentMethod, t.type, t.amount)
            }

            triggerAutoSync()
            onComplete(readyTransactions.size)
        }
    }

    private fun ensureDefaultWallets(mobile: String) {
        viewModelScope.launch {
            val existing = db.walletDao().getWallets(mobile)
            if (existing.isEmpty()) {
                val defaults = listOf(
                    WalletEntity(id = "${mobile}_CASH", userMobile = mobile, name = "ক্যাশ টাকা", balance = 0.0, iconType = "CASH", colorHex = 0xFF10B981),
                    WalletEntity(id = "${mobile}_BKASH", userMobile = mobile, name = "বিকাশ", balance = 0.0, iconType = "BKASH", colorHex = 0xFFE11D48),
                    WalletEntity(id = "${mobile}_NAGAD", userMobile = mobile, name = "নগদ", balance = 0.0, iconType = "NAGAD", colorHex = 0xFFF97316),
                    WalletEntity(id = "${mobile}_BANK", userMobile = mobile, name = "ব্যাংক অ্যাকাউন্ট", balance = 0.0, iconType = "BANK", colorHex = 0xFF3B82F6),
                    WalletEntity(id = "${mobile}_ROCKET", userMobile = mobile, name = "রকেট", balance = 0.0, iconType = "ROCKET", colorHex = 0xFF8B5CF6)
                )
                db.walletDao().insertAll(defaults)
            }
        }
    }

    private suspend fun adjustWalletForTransaction(mobile: String, paymentMethod: String, type: String, amount: Double) {
        val delta = if (type == "INCOME") amount else -amount
        val wallets = db.walletDao().getWallets(mobile)
        val matched = wallets.find { it.name.contains(paymentMethod, ignoreCase = true) || paymentMethod.contains(it.name, ignoreCase = true) }
            ?: wallets.firstOrNull()
        if (matched != null) {
            db.walletDao().updateWallet(matched.copy(balance = matched.balance + delta))
        }
    }

    fun transferBetweenWallets(fromWallet: WalletEntity, toWallet: WalletEntity, amount: Double, note: String) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        if (amount <= 0.0 || fromWallet.id == toWallet.id) return
        viewModelScope.launch {
            val updatedFrom = fromWallet.copy(balance = fromWallet.balance - amount)
            val updatedTo = toWallet.copy(balance = toWallet.balance + amount)
            db.walletDao().updateWallet(updatedFrom)
            db.walletDao().updateWallet(updatedTo)

            val transferTx = TransactionEntity(
                id = UUID.randomUUID().toString(),
                userMobile = mobile,
                type = "EXPENSE",
                amount = amount,
                category = "স্থানান্তর / ট্রান্সফার",
                paymentMethod = fromWallet.name,
                date = System.currentTimeMillis(),
                note = "${fromWallet.name} থেকে ${toWallet.name}-এ স্থানান্তর" + if (note.isNotBlank()) " ($note)" else "",
                createdAt = System.currentTimeMillis()
            )
            db.transactionDao().insertTransaction(transferTx)
        }
    }

    fun updateWalletBalance(wallet: WalletEntity, newBalance: Double) {
        viewModelScope.launch {
            db.walletDao().updateWallet(wallet.copy(balance = newBalance))
        }
    }

    fun addWallet(name: String, initialBalance: Double, iconType: String = "CASH", colorHex: Long = 0xFF4F46E5) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        if (mobile.isEmpty() || name.isBlank()) return
        viewModelScope.launch {
            val newWallet = WalletEntity(
                id = "${mobile}_${System.currentTimeMillis()}",
                userMobile = mobile,
                name = name.trim(),
                balance = initialBalance,
                iconType = iconType,
                colorHex = colorHex
            )
            db.walletDao().insertWallet(newWallet)
        }
    }

    fun updateWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            db.walletDao().updateWallet(wallet)
        }
    }

    fun deleteWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            db.walletDao().deleteWallet(wallet)
        }
    }

    // --- Recurring Transactions ---
    fun addRecurringTransaction(
        title: String,
        type: String,
        amount: Double,
        category: String,
        paymentMethod: String,
        frequency: String = "MONTHLY",
        dayOfMonth: Int = 1,
        note: String = ""
    ) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        if (mobile.isEmpty() || amount <= 0.0) return
        viewModelScope.launch {
            val entity = RecurringTransactionEntity(
                id = UUID.randomUUID().toString(),
                userMobile = mobile,
                title = title.trim(),
                type = type,
                amount = amount,
                category = category,
                paymentMethod = paymentMethod,
                frequency = frequency,
                dayOfMonth = dayOfMonth,
                lastAppliedDate = 0L,
                isActive = true,
                note = note.trim()
            )
            db.recurringTransactionDao().insert(entity)
        }
    }

    fun applyRecurringTransaction(item: RecurringTransactionEntity) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        viewModelScope.launch {
            val tx = TransactionEntity(
                id = UUID.randomUUID().toString(),
                userMobile = mobile,
                type = item.type,
                amount = item.amount,
                category = item.category,
                paymentMethod = item.paymentMethod,
                date = System.currentTimeMillis(),
                note = "পুনরাবৃত্তিমূলক: ${item.title}" + if (item.note.isNotBlank()) " (${item.note})" else "",
                createdAt = System.currentTimeMillis()
            )
            db.transactionDao().insertTransaction(tx)
            db.recurringTransactionDao().update(item.copy(lastAppliedDate = System.currentTimeMillis()))
            adjustWalletForTransaction(mobile, item.paymentMethod, item.type, item.amount)
        }
    }

    fun toggleRecurringActive(item: RecurringTransactionEntity) {
        viewModelScope.launch {
            db.recurringTransactionDao().update(item.copy(isActive = !item.isActive))
        }
    }

    fun deleteRecurringTransaction(item: RecurringTransactionEntity) {
        viewModelScope.launch {
            db.recurringTransactionDao().delete(item)
        }
    }

    private suspend fun checkBudgetLimit(category: String, newExpenseAmount: Double) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        val currentMonth = selectedMonth.value
        val budgets = db.budgetDao().getBudgetsForMonth(mobile, currentMonth)
        if (budgets.isEmpty()) return

        // Calculate this month's start/end
        val cal = Calendar.getInstance()
        try { cal.time = monthFormat.parse(currentMonth) ?: Date() } catch (_: Exception) {}
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val monthStart = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        val monthEnd = cal.timeInMillis

        val monthTxs = db.transactionDao().getTransactionsBetweenList(mobile, monthStart, monthEnd)
        val catExpense = monthTxs.filter { it.type == "EXPENSE" && it.category == category }.sumOf { it.amount }
        val totalExpense = monthTxs.filter { it.type == "EXPENSE" }.sumOf { it.amount }

        // Category budget check
        val catBudget = budgets.find { it.category == category }
        if (catBudget != null && catExpense > catBudget.amount) {
            val alertMsg = "সতর্কতা: '$category' খাতে বাজেট ছিল ৳${catBudget.amount.toInt()}, কিন্তু মোট খরচ হয়েছে ৳${catExpense.toInt()}!"
            budgetExceededAlert.value = alertMsg
            if (prefs.isBudgetAlertEnabled) {
                NotificationHelper.sendBudgetAlertNotification(
                    app,
                    category,
                    catExpense,
                    catBudget.amount
                )
            }
            return
        }

        // Total budget check
        val totalBudget = budgets.find { it.category == "TOTAL" }
        if (totalBudget != null && totalExpense > totalBudget.amount) {
            val alertMsg = "সতর্কতা: এই মাসের সার্বিক বাজেট ছিল ৳${totalBudget.amount.toInt()}, কিন্তু মোট খরচ হয়েছে ৳${totalExpense.toInt()}!"
            budgetExceededAlert.value = alertMsg
            if (prefs.isBudgetAlertEnabled) {
                NotificationHelper.sendBudgetAlertNotification(
                    app,
                    "সার্বিক বাজেট",
                    totalExpense,
                    totalBudget.amount
                )
            }
        }
    }

    // --- Dena-Paona ---
    fun addDenaPaona(
        personName: String,
        phone: String,
        type: String,
        totalAmount: Double,
        dueDate: Long?,
        note: String
    ) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        if (mobile.isEmpty() || totalAmount <= 0.0) return
        viewModelScope.launch {
            val item = DenaPaonaEntity(
                id = UUID.randomUUID().toString(),
                userMobile = mobile,
                personName = personName.trim(),
                phone = phone.trim(),
                type = type,
                totalAmount = totalAmount,
                paidAmount = 0.0,
                dueDate = dueDate,
                note = note.trim(),
                isSettled = false,
                updatedAt = System.currentTimeMillis(),
                isSynced = false
            )
            db.denaPaonaDao().insertDenaPaona(item)
        }
    }

    fun recordDenaPaonaPayment(id: String, paymentAmount: Double) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        viewModelScope.launch {
            val items = db.denaPaonaDao().getAllDenaPaona(mobile)
            val item = items.find { it.id == id } ?: return@launch
            val newPaid = (item.paidAmount + paymentAmount).coerceAtMost(item.totalAmount)
            val updated = item.copy(
                paidAmount = newPaid,
                isSettled = newPaid >= item.totalAmount,
                updatedAt = System.currentTimeMillis(),
                isSynced = false
            )
            db.denaPaonaDao().updateDenaPaona(updated)
        }
    }

    fun toggleDenaPaonaSettled(item: DenaPaonaEntity) {
        viewModelScope.launch {
            val newSettled = !item.isSettled
            val updated = item.copy(
                isSettled = newSettled,
                paidAmount = if (newSettled) item.totalAmount else item.paidAmount,
                updatedAt = System.currentTimeMillis(),
                isSynced = false
            )
            db.denaPaonaDao().updateDenaPaona(updated)
        }
    }

    fun deleteDenaPaona(item: DenaPaonaEntity) {
        viewModelScope.launch {
            db.denaPaonaDao().deleteDenaPaona(item)
        }
    }

    // --- Savings ---
    fun addSavings(
        title: String,
        targetAmount: Double,
        currentAmount: Double,
        category: String,
        targetDate: Long?,
        note: String
    ) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        if (mobile.isEmpty()) return
        viewModelScope.launch {
            val item = SavingsEntity(
                id = UUID.randomUUID().toString(),
                userMobile = mobile,
                title = title.trim(),
                targetAmount = targetAmount,
                currentAmount = currentAmount,
                category = category,
                targetDate = targetDate,
                note = note.trim(),
                updatedAt = System.currentTimeMillis(),
                isSynced = false
            )
            db.savingsDao().insertSavings(item)
        }
    }

    fun depositToSavings(id: String, amount: Double) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        viewModelScope.launch {
            val list = db.savingsDao().getAllSavings(mobile)
            val item = list.find { it.id == id } ?: return@launch
            val updated = item.copy(
                currentAmount = (item.currentAmount + amount).coerceAtLeast(0.0),
                updatedAt = System.currentTimeMillis(),
                isSynced = false
            )
            db.savingsDao().updateSavings(updated)
        }
    }

    fun withdrawFromSavings(id: String, amount: Double) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        viewModelScope.launch {
            val list = db.savingsDao().getAllSavings(mobile)
            val item = list.find { it.id == id } ?: return@launch
            val updated = item.copy(
                currentAmount = (item.currentAmount - amount).coerceAtLeast(0.0),
                updatedAt = System.currentTimeMillis(),
                isSynced = false
            )
            db.savingsDao().updateSavings(updated)
        }
    }

    fun deleteSavings(item: SavingsEntity) {
        viewModelScope.launch {
            db.savingsDao().deleteSavings(item)
        }
    }

    // --- Budgets ---
    fun setBudget(category: String, amount: Double) {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        if (mobile.isEmpty() || amount <= 0.0) return
        val monthYear = selectedMonth.value
        val id = "${mobile}_${monthYear}_$category"
        viewModelScope.launch {
            val entity = BudgetEntity(
                id = id,
                userMobile = mobile,
                monthYear = monthYear,
                category = category,
                amount = amount,
                isSynced = false
            )
            db.budgetDao().insertBudget(entity)
        }
    }

    fun deleteBudget(id: String) {
        viewModelScope.launch {
            db.budgetDao().deleteById(id)
        }
    }

    // --- Cloud Sync ---
    fun triggerAutoSync() {
        if (!prefs.isAutoSyncEnabled) return
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        if (mobile.isBlank()) return
        viewModelScope.launch {
            try {
                val result = syncManager.syncUserData(mobile)
                syncState.value = result
            } catch (_: Exception) {}
        }
    }

    fun syncWithCloud() {
        val mobile = userMobileFlow.value.ifEmpty { currentMobile }
        if (mobile.isEmpty()) return
        viewModelScope.launch {
            syncState.value = SyncState.Syncing
            val result = syncManager.syncUserData(mobile)
            syncState.value = result
        }
    }

    suspend fun testFirebaseConnection(url: String, token: String): Pair<Boolean, String> {
        return syncManager.testConnection(url, token)
    }

    fun saveFirebaseConfig(url: String, token: String, autoSync: Boolean) {
        prefs.firebaseDatabaseUrl = url.trim()
        prefs.firebaseAuthToken = token.trim()
        prefs.isAutoSyncEnabled = autoSync
        if (autoSync) {
            triggerAutoSync()
        }
    }
}
