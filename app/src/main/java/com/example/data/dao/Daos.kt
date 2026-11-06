package com.example.data.dao

import androidx.room.*
import com.example.data.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserProfileEntity)

    @Query("SELECT * FROM user_profiles WHERE mobile = :mobile LIMIT 1")
    suspend fun getUserByMobile(mobile: String): UserProfileEntity?

    @Query("UPDATE user_profiles SET pinHash = :newPinHash WHERE mobile = :mobile")
    suspend fun updatePin(mobile: String, newPinHash: String)

    @Update
    suspend fun updateUser(user: UserProfileEntity)

    @Query("DELETE FROM user_profiles WHERE mobile = :mobile")
    suspend fun deleteUserByMobile(mobile: String)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE userMobile = :userMobile ORDER BY date DESC, createdAt DESC")
    fun getAllTransactionsFlow(userMobile: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE userMobile = :userMobile ORDER BY date DESC, createdAt DESC")
    suspend fun getAllTransactions(userMobile: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE userMobile = :userMobile AND date >= :startTimestamp AND date <= :endTimestamp ORDER BY date DESC")
    fun getTransactionsBetween(userMobile: String, startTimestamp: Long, endTimestamp: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE userMobile = :userMobile AND date >= :startTimestamp AND date <= :endTimestamp")
    suspend fun getTransactionsBetweenList(userMobile: String, startTimestamp: Long, endTimestamp: Long): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id AND userMobile = :userMobile")
    suspend fun deleteById(id: String, userMobile: String)

    @Query("SELECT * FROM transactions WHERE isSynced = 0 AND userMobile = :userMobile")
    suspend fun getUnsynced(userMobile: String): List<TransactionEntity>

    @Query("UPDATE transactions SET isSynced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)

    @Query("DELETE FROM transactions WHERE userMobile = :userMobile")
    suspend fun deleteAllByUser(userMobile: String)
}

@Dao
interface DenaPaonaDao {
    @Query("SELECT * FROM dena_paona WHERE userMobile = :userMobile ORDER BY isSettled ASC, updatedAt DESC")
    fun getAllDenaPaonaFlow(userMobile: String): Flow<List<DenaPaonaEntity>>

    @Query("SELECT * FROM dena_paona WHERE userMobile = :userMobile ORDER BY isSettled ASC, updatedAt DESC")
    suspend fun getAllDenaPaona(userMobile: String): List<DenaPaonaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDenaPaona(item: DenaPaonaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<DenaPaonaEntity>)

    @Update
    suspend fun updateDenaPaona(item: DenaPaonaEntity)

    @Delete
    suspend fun deleteDenaPaona(item: DenaPaonaEntity)

    @Query("DELETE FROM dena_paona WHERE id = :id AND userMobile = :userMobile")
    suspend fun deleteById(id: String, userMobile: String)

    @Query("SELECT * FROM dena_paona WHERE isSynced = 0 AND userMobile = :userMobile")
    suspend fun getUnsynced(userMobile: String): List<DenaPaonaEntity>

    @Query("UPDATE dena_paona SET isSynced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)

    @Query("DELETE FROM dena_paona WHERE userMobile = :userMobile")
    suspend fun deleteAllByUser(userMobile: String)
}

@Dao
interface SavingsDao {
    @Query("SELECT * FROM savings WHERE userMobile = :userMobile ORDER BY updatedAt DESC")
    fun getAllSavingsFlow(userMobile: String): Flow<List<SavingsEntity>>

    @Query("SELECT * FROM savings WHERE userMobile = :userMobile ORDER BY updatedAt DESC")
    suspend fun getAllSavings(userMobile: String): List<SavingsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavings(savings: SavingsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SavingsEntity>)

    @Update
    suspend fun updateSavings(savings: SavingsEntity)

    @Delete
    suspend fun deleteSavings(savings: SavingsEntity)

    @Query("DELETE FROM savings WHERE id = :id AND userMobile = :userMobile")
    suspend fun deleteById(id: String, userMobile: String)

    @Query("SELECT * FROM savings WHERE isSynced = 0 AND userMobile = :userMobile")
    suspend fun getUnsynced(userMobile: String): List<SavingsEntity>

    @Query("UPDATE savings SET isSynced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)

    @Query("DELETE FROM savings WHERE userMobile = :userMobile")
    suspend fun deleteAllByUser(userMobile: String)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE userMobile = :userMobile AND monthYear = :monthYear")
    fun getBudgetsForMonthFlow(userMobile: String, monthYear: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE userMobile = :userMobile AND monthYear = :monthYear")
    suspend fun getBudgetsForMonth(userMobile: String, monthYear: String): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(budgets: List<BudgetEntity>)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM budgets WHERE isSynced = 0 AND userMobile = :userMobile")
    suspend fun getUnsynced(userMobile: String): List<BudgetEntity>

    @Query("UPDATE budgets SET isSynced = 1 WHERE id = :id")
    suspend fun markSynced(id: String)

    @Query("DELETE FROM budgets WHERE userMobile = :userMobile")
    suspend fun deleteAllByUser(userMobile: String)
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE userMobile = :userMobile ORDER BY name ASC")
    fun getWalletsFlow(userMobile: String): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets WHERE userMobile = :userMobile ORDER BY name ASC")
    suspend fun getWallets(userMobile: String): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE id = :id LIMIT 1")
    suspend fun getWalletById(id: String): WalletEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWallet(wallet: WalletEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(wallets: List<WalletEntity>)

    @Update
    suspend fun updateWallet(wallet: WalletEntity)

    @Query("UPDATE wallets SET balance = balance + :amount WHERE userMobile = :userMobile AND (name = :nameOrType OR id = :nameOrType)")
    suspend fun adjustBalance(userMobile: String, nameOrType: String, amount: Double)

    @Delete
    suspend fun deleteWallet(wallet: WalletEntity)

    @Query("DELETE FROM wallets WHERE userMobile = :userMobile")
    suspend fun deleteAllByUser(userMobile: String)
}

@Dao
interface RecurringTransactionDao {
    @Query("SELECT * FROM recurring_transactions WHERE userMobile = :userMobile ORDER BY dayOfMonth ASC")
    fun getRecurringFlow(userMobile: String): Flow<List<RecurringTransactionEntity>>

    @Query("SELECT * FROM recurring_transactions WHERE userMobile = :userMobile ORDER BY dayOfMonth ASC")
    suspend fun getRecurringList(userMobile: String): List<RecurringTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RecurringTransactionEntity)

    @Update
    suspend fun update(item: RecurringTransactionEntity)

    @Delete
    suspend fun delete(item: RecurringTransactionEntity)

    @Query("DELETE FROM recurring_transactions WHERE userMobile = :userMobile")
    suspend fun deleteAllByUser(userMobile: String)
}
