package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey
    val mobile: String,
    val name: String,
    val pinHash: String,
    val securityQuestion: String,
    val securityAnswerHash: String,
    val currencySymbol: String = "৳",
    val createdAt: Long = System.currentTimeMillis(),
    val avatarId: Int = 1
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey
    val id: String,
    val userMobile: String,
    val type: String, // "INCOME" or "EXPENSE"
    val amount: Double,
    val category: String, // e.g. খাবার, বেতন, বাসা ভাড়া, চিকিৎসা, পরিবহন, ব্যবসা, অন্যান্য
    val paymentMethod: String, // ক্যাশ, বিকাশ, নগদ, রকেট, ব্যাংক, কার্ড
    val date: Long, // timestamp
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false
)

@Entity(tableName = "dena_paona")
data class DenaPaonaEntity(
    @PrimaryKey
    val id: String,
    val userMobile: String,
    val personName: String,
    val phone: String = "",
    val type: String, // "DENA" (দেওয়া লাগবে/Payable) or "PAONA" (পাওয়া যাবে/Receivable)
    val totalAmount: Double,
    val paidAmount: Double = 0.0,
    val dueDate: Long? = null,
    val note: String = "",
    val isSettled: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false
)

@Entity(tableName = "savings")
data class SavingsEntity(
    @PrimaryKey
    val id: String,
    val userMobile: String,
    val title: String,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val category: String, // জরুরি তহবিল, ডিপিএস, ব্যাংক সঞ্চয়, স্বর্ণ/সম্পদ, স্বপ্ন পূরণ
    val targetDate: Long? = null,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey
    val id: String, // "${userMobile}_${monthYear}_${category}"
    val userMobile: String,
    val monthYear: String, // "YYYY-MM", e.g. "2026-11"
    val category: String, // "TOTAL" or specific category name
    val amount: Double,
    val isSynced: Boolean = false
)

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey
    val id: String, // e.g. "${userMobile}_CASH", "${userMobile}_BKASH"
    val userMobile: String,
    val name: String, // ক্যাশ, বিকাশ, নগদ, ব্যাংক অ্যাকাউন্ট, রকেট
    val balance: Double = 0.0,
    val iconType: String = "CASH", // CASH, BKASH, NAGAD, BANK, ROCKET, OTHER
    val colorHex: Long = 0xFF4F46E5,
    val isSynced: Boolean = false
)

@Entity(tableName = "recurring_transactions")
data class RecurringTransactionEntity(
    @PrimaryKey
    val id: String,
    val userMobile: String,
    val title: String, // যেমন: বাসা ভাড়া, ওয়াইফাই বিল, বেতন, জিম
    val type: String, // "EXPENSE" or "INCOME"
    val amount: Double,
    val category: String,
    val paymentMethod: String,
    val frequency: String = "MONTHLY", // "MONTHLY", "WEEKLY", "YEARLY"
    val dayOfMonth: Int = 1, // 1..31
    val lastAppliedDate: Long = 0L,
    val isActive: Boolean = true,
    val note: String = "",
    val isSynced: Boolean = false
)
