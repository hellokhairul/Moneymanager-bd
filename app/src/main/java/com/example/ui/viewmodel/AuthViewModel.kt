package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.entity.UserProfileEntity
import com.example.data.preferences.AppPreferences
import com.example.security.SecurityHelper
import com.example.sync.FirebaseSyncManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val currentUser: UserProfileEntity? = null,
    val isAuthenticated: Boolean = false,
    val isAppLocked: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val prefs = AppPreferences(application)
    private val syncManager = FirebaseSyncManager(application)

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        checkCurrentSession()
    }

    fun checkCurrentSession() {
        val savedMobile = prefs.currentUserMobile
        if (savedMobile.isNullOrBlank()) {
            _uiState.value = AuthUiState(isAuthenticated = false, isAppLocked = false)
        } else {
            viewModelScope.launch {
                val user = db.userDao().getUserByMobile(savedMobile)
                val needsLock = prefs.isBiometricEnabled || prefs.isPinLockEnabled
                _uiState.value = AuthUiState(
                    currentUser = user,
                    isAuthenticated = true,
                    isAppLocked = needsLock
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, successMessage = null)
    }

    fun login(mobile: String, pin: String) {
        val cleanMobile = mobile.replace(Regex("[^0-9]"), "")
        if (cleanMobile.length < 10) {
            _uiState.value = _uiState.value.copy(errorMessage = "সঠিক মোবাইল নম্বর লিখুন (১০-১৫ ডিজিট)")
            return
        }
        if (pin.length < 4) {
            _uiState.value = _uiState.value.copy(errorMessage = "PIN বা পাসওয়ার্ড কমপক্ষে ৪ সংখ্যার হতে হবে")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val pinHash = SecurityHelper.sha256Hex(pin)
            val user = db.userDao().getUserByMobile(cleanMobile)

            if (user == null) {
                // If not found locally, try pulling profile from Firebase Cloud first
                try {
                    syncManager.syncUserData(cleanMobile)
                } catch (_: Exception) {}

                val cloudUser = db.userDao().getUserByMobile(cleanMobile)
                if (cloudUser != null && cloudUser.pinHash == pinHash) {
                    prefs.currentUserMobile = cleanMobile
                    _uiState.value = AuthUiState(
                        currentUser = cloudUser,
                        isAuthenticated = true,
                        isAppLocked = false,
                        isLoading = false,
                        successMessage = "লগইন সফল হয়েছে!"
                    )
                } else if (cloudUser != null) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "ভুল PIN দিয়েছেন! আবার চেষ্টা করুন।"
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "এই নম্বরে কোনো একাউন্ট নেই। অনুগ্রহ করে 'নতুন একাউন্ট খুলুন' চাপুন।"
                    )
                }
            } else if (user.pinHash == pinHash) {
                prefs.currentUserMobile = cleanMobile
                _uiState.value = AuthUiState(
                    currentUser = user,
                    isAuthenticated = true,
                    isAppLocked = false,
                    isLoading = false,
                    successMessage = "স্বাগতম, ${user.name}!"
                )
                // Trigger background cloud sync
                viewModelScope.launch { syncManager.syncUserData(cleanMobile) }
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "ভুল PIN দিয়েছেন! অনুগ্রহ করে সঠিক PIN দিন।"
                )
            }
        }
    }

    fun signUp(
        name: String,
        mobile: String,
        pin: String,
        securityQuestion: String,
        securityAnswer: String
    ) {
        val cleanName = name.trim()
        val cleanMobile = mobile.replace(Regex("[^0-9]"), "")
        val cleanAnswer = securityAnswer.trim().lowercase()

        if (cleanName.isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "আপনার নাম লিখুন")
            return
        }
        if (cleanMobile.length < 10) {
            _uiState.value = _uiState.value.copy(errorMessage = "সঠিক মোবাইল নম্বর লিখুন (১০-১৫ সংখ্যা)")
            return
        }
        if (pin.length < 4) {
            _uiState.value = _uiState.value.copy(errorMessage = "PIN বা পাসওয়ার্ড কমপক্ষে ৪ সংখ্যার হতে হবে")
            return
        }
        if (cleanAnswer.isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "পাসওয়ার্ড পুনরুদ্ধারের জন্য উত্তর দিন")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val existing = db.userDao().getUserByMobile(cleanMobile)
            if (existing != null) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "এই মোবাইল নম্বরে ইতোমধ্যে একাউন্ট রয়েছে। লগইন করুন।"
                )
                return@launch
            }

            val newUser = UserProfileEntity(
                mobile = cleanMobile,
                name = cleanName,
                pinHash = SecurityHelper.sha256Hex(pin),
                securityQuestion = securityQuestion,
                securityAnswerHash = SecurityHelper.sha256Hex(cleanAnswer),
                currencySymbol = "৳",
                createdAt = System.currentTimeMillis()
            )

            db.userDao().insertUser(newUser)
            prefs.currentUserMobile = cleanMobile

            _uiState.value = AuthUiState(
                currentUser = newUser,
                isAuthenticated = true,
                isAppLocked = false,
                isLoading = false,
                successMessage = "একাউন্ট সফলভাবে তৈরি হয়েছে!"
            )

            // Sync new profile to Firebase
            viewModelScope.launch { syncManager.syncUserData(cleanMobile) }
        }
    }

    fun resetPin(mobile: String, securityAnswer: String, newPin: String) {
        val cleanMobile = mobile.replace(Regex("[^0-9]"), "")
        val cleanAnswer = securityAnswer.trim().lowercase()

        if (cleanMobile.length < 10) {
            _uiState.value = _uiState.value.copy(errorMessage = "সঠিক মোবাইল নম্বর দিন")
            return
        }
        if (cleanAnswer.isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "নিরাপত্তা প্রশ্নের উত্তর দিন")
            return
        }
        if (newPin.length < 4) {
            _uiState.value = _uiState.value.copy(errorMessage = "নতুন PIN কমপক্ষে ৪ সংখ্যার হতে হবে")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val user = db.userDao().getUserByMobile(cleanMobile)
            if (user == null) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "এই নম্বরে কোনো ইউজার পাওয়া যায়নি"
                )
                return@launch
            }

            val answerHash = SecurityHelper.sha256Hex(cleanAnswer)
            if (user.securityAnswerHash != answerHash) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "নিরাপত্তা প্রশ্নের উত্তর মেলেনি! সঠিক উত্তর দিন।"
                )
                return@launch
            }

            val newPinHash = SecurityHelper.sha256Hex(newPin)
            db.userDao().updatePin(cleanMobile, newPinHash)
            val updatedUser = db.userDao().getUserByMobile(cleanMobile)

            _uiState.value = _uiState.value.copy(
                currentUser = updatedUser,
                isLoading = false,
                successMessage = "PIN সফলভাবে পরিবর্তন হয়েছে! নতুন PIN দিয়ে লগইন করুন।"
            )

            viewModelScope.launch { syncManager.syncUserData(cleanMobile) }
        }
    }

    fun unlockWithPin(enteredPin: String) {
        val user = _uiState.value.currentUser
        if (user == null) {
            _uiState.value = _uiState.value.copy(isAppLocked = false)
            return
        }

        val hash = SecurityHelper.sha256Hex(enteredPin)
        if (user.pinHash == hash) {
            _uiState.value = _uiState.value.copy(isAppLocked = false, errorMessage = null)
        } else {
            _uiState.value = _uiState.value.copy(errorMessage = "ভুল PIN দিয়েছেন! আবার চেষ্টা করুন।")
        }
    }

    fun unlockWithBiometrics() {
        _uiState.value = _uiState.value.copy(isAppLocked = false, errorMessage = null)
    }

    fun updateProfile(name: String, currencySymbol: String, avatarId: Int) {
        val currentUser = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val updated = currentUser.copy(
                name = name.trim().ifEmpty { currentUser.name },
                currencySymbol = currencySymbol.ifEmpty { "৳" },
                avatarId = avatarId
            )
            db.userDao().updateUser(updated)
            _uiState.value = _uiState.value.copy(
                currentUser = updated,
                successMessage = "প্রোফাইল তথ্য আপডেট হয়েছে"
            )
            viewModelScope.launch { syncManager.syncUserData(updated.mobile) }
        }
    }

    fun changePin(oldPin: String, newPin: String) {
        val user = _uiState.value.currentUser ?: return
        if (newPin.length < 4) {
            _uiState.value = _uiState.value.copy(errorMessage = "নতুন PIN কমপক্ষে ৪ সংখ্যার হতে হবে")
            return
        }
        val oldHash = SecurityHelper.sha256Hex(oldPin)
        if (user.pinHash != oldHash) {
            _uiState.value = _uiState.value.copy(errorMessage = "বর্তমান PIN সঠিক নয়")
            return
        }

        viewModelScope.launch {
            val newHash = SecurityHelper.sha256Hex(newPin)
            db.userDao().updatePin(user.mobile, newHash)
            val updated = db.userDao().getUserByMobile(user.mobile)
            _uiState.value = _uiState.value.copy(
                currentUser = updated,
                successMessage = "PIN সফলভাবে পরিবর্তন করা হয়েছে!"
            )
            viewModelScope.launch { syncManager.syncUserData(user.mobile) }
        }
    }

    fun continueAsGuest() {
        val guestMobile = "guest_user"
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            var guestUser = db.userDao().getUserByMobile(guestMobile)
            if (guestUser == null) {
                guestUser = UserProfileEntity(
                    mobile = guestMobile,
                    name = "গেস্ট ব্যবহারকারী",
                    pinHash = "",
                    securityQuestion = "",
                    securityAnswerHash = "",
                    currencySymbol = "৳",
                    createdAt = System.currentTimeMillis()
                )
                db.userDao().insertUser(guestUser)
            }
            prefs.currentUserMobile = guestMobile
            _uiState.value = AuthUiState(
                currentUser = guestUser,
                isAuthenticated = true,
                isAppLocked = false,
                isLoading = false,
                successMessage = "গেস্ট হিসেবে অ্যাপে স্বাগতম!"
            )
        }
    }

    fun logout() {
        prefs.logout()
        _uiState.value = AuthUiState(isAuthenticated = false, isAppLocked = false)
    }

    fun deleteAccountAndAllData(onComplete: () -> Unit) {
        val user = _uiState.value.currentUser
        viewModelScope.launch {
            if (user != null) {
                db.transactionDao().deleteAllByUser(user.mobile)
                db.denaPaonaDao().deleteAllByUser(user.mobile)
                db.savingsDao().deleteAllByUser(user.mobile)
                db.budgetDao().deleteAllByUser(user.mobile)
                db.walletDao().deleteAllByUser(user.mobile)
                db.recurringTransactionDao().deleteAllByUser(user.mobile)
                db.userDao().deleteUserByMobile(user.mobile)
            }
            prefs.logout()
            prefs.isPinLockEnabled = false
            prefs.isBiometricEnabled = false
            _uiState.value = AuthUiState(isAuthenticated = false, isAppLocked = false)
            onComplete()
        }
    }
}
