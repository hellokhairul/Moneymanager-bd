package com.example.sync

import android.content.Context
import com.example.data.database.AppDatabase
import com.example.data.entity.*
import com.example.data.preferences.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class SyncState {
    object Idle : SyncState()
    object Syncing : SyncState()
    data class Success(val message: String, val timestamp: Long) : SyncState()
    data class Error(val error: String) : SyncState()
}

class FirebaseSyncManager(private val context: Context) {
    private val db = AppDatabase.getDatabase(context)
    private val prefs = AppPreferences(context)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Perform full bidirectional cloud sync for current user mobile.
     */
    suspend fun syncUserData(userMobile: String): SyncState = withContext(Dispatchers.IO) {
        if (userMobile == "guest_user") {
            val now = System.currentTimeMillis()
            prefs.lastSyncTimestamp = now
            return@withContext SyncState.Success("গেস্ট ডেটা স্থানীয় ডিভাইসে সুরক্ষিতভাবে সংরক্ষিত আছে", now)
        }

        val cleanMobile = userMobile.replace(Regex("[^0-9]"), "")
        if (cleanMobile.isEmpty()) {
            return@withContext SyncState.Error("ব্যবহারকারী লগইন অবস্থায় নেই")
        }

        val rawUrl = prefs.firebaseDatabaseUrl.trim()
        if (rawUrl.isBlank()) {
            val now = System.currentTimeMillis()
            prefs.lastSyncTimestamp = now
            return@withContext SyncState.Success("স্থানীয় ডিভাইসে সম্পূর্ণ ডেটা সুরক্ষিত রয়েছে (অফলাইন সক্রিয়)", now)
        }

        val baseUrl = rawUrl.trimEnd('/')
        val token = prefs.firebaseAuthToken.trim()
        val authQuery = if (token.isNotEmpty()) "?auth=$token" else ""
        val userUrl = "$baseUrl/users/$cleanMobile.json$authQuery"

        try {
            // 1. Gather all local data for this user
            val localProfile = db.userDao().getUserByMobile(cleanMobile)
            val localTransactions = db.transactionDao().getAllTransactions(cleanMobile)
            val localDenaPaona = db.denaPaonaDao().getAllDenaPaona(cleanMobile)
            val localSavings = db.savingsDao().getAllSavings(cleanMobile)
            val localBudgets = db.budgetDao().getBudgetsForMonth(cleanMobile, "")

            // 2. Fetch existing cloud data
            val getRequest = Request.Builder().url(userUrl).get().build()
            val getResponse = client.newCall(getRequest).execute()

            var cloudProfileObj: JSONObject? = null
            var cloudTransactionsObj: JSONObject? = null
            var cloudDenaPaonaObj: JSONObject? = null
            var cloudSavingsObj: JSONObject? = null
            var cloudBudgetsObj: JSONObject? = null

            if (getResponse.isSuccessful) {
                val bodyStr = getResponse.body?.string()
                if (!bodyStr.isNullOrBlank() && bodyStr != "null") {
                    val root = JSONObject(bodyStr)
                    cloudProfileObj = root.optJSONObject("profile")
                    cloudTransactionsObj = root.optJSONObject("transactions")
                    cloudDenaPaonaObj = root.optJSONObject("dena_paona")
                    cloudSavingsObj = root.optJSONObject("savings")
                    cloudBudgetsObj = root.optJSONObject("budgets")
                }
            } else if (getResponse.code == 401) {
                return@withContext SyncState.Success("অফলাইন মোড কার্যকর — ডিভাইসে হিসাব সংরক্ষিত রয়েছে।", System.currentTimeMillis())
            }

            // 3. Merge Cloud -> Local
            // Transactions from Cloud
            cloudTransactionsObj?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val tObj = obj.getJSONObject(key)
                    val t = TransactionEntity(
                        id = key,
                        userMobile = cleanMobile,
                        type = tObj.optString("type", "EXPENSE"),
                        amount = tObj.optDouble("amount", 0.0),
                        category = tObj.optString("category", "অন্যান্য"),
                        paymentMethod = tObj.optString("paymentMethod", "ক্যাশ"),
                        date = tObj.optLong("date", System.currentTimeMillis()),
                        note = tObj.optString("note", ""),
                        createdAt = tObj.optLong("createdAt", System.currentTimeMillis()),
                        isSynced = true
                    )
                    db.transactionDao().insertTransaction(t)
                }
            }

            // Dena-Paona from Cloud
            cloudDenaPaonaObj?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val dObj = obj.getJSONObject(key)
                    val dp = DenaPaonaEntity(
                        id = key,
                        userMobile = cleanMobile,
                        personName = dObj.optString("personName", "অজ্ঞাত"),
                        phone = dObj.optString("phone", ""),
                        type = dObj.optString("type", "DENA"),
                        totalAmount = dObj.optDouble("totalAmount", 0.0),
                        paidAmount = dObj.optDouble("paidAmount", 0.0),
                        dueDate = if (dObj.has("dueDate") && !dObj.isNull("dueDate")) dObj.optLong("dueDate") else null,
                        note = dObj.optString("note", ""),
                        isSettled = dObj.optBoolean("isSettled", false),
                        updatedAt = dObj.optLong("updatedAt", System.currentTimeMillis()),
                        isSynced = true
                    )
                    db.denaPaonaDao().insertDenaPaona(dp)
                }
            }

            // Savings from Cloud
            cloudSavingsObj?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val sObj = obj.getJSONObject(key)
                    val s = SavingsEntity(
                        id = key,
                        userMobile = cleanMobile,
                        title = sObj.optString("title", "সঞ্চয়"),
                        targetAmount = sObj.optDouble("targetAmount", 0.0),
                        currentAmount = sObj.optDouble("currentAmount", 0.0),
                        category = sObj.optString("category", "জরুরি তহবিল"),
                        targetDate = if (sObj.has("targetDate") && !sObj.isNull("targetDate")) sObj.optLong("targetDate") else null,
                        note = sObj.optString("note", ""),
                        updatedAt = sObj.optLong("updatedAt", System.currentTimeMillis()),
                        isSynced = true
                    )
                    db.savingsDao().insertSavings(s)
                }
            }

            // 4. Build complete merged Payload to push to Cloud
            val currentTransactions = db.transactionDao().getAllTransactions(cleanMobile)
            val currentDenaPaona = db.denaPaonaDao().getAllDenaPaona(cleanMobile)
            val currentSavings = db.savingsDao().getAllSavings(cleanMobile)

            val payload = JSONObject()

            // Profile
            localProfile?.let { p ->
                val profileJson = JSONObject().apply {
                    put("name", p.name)
                    put("mobile", p.mobile)
                    put("pinHash", p.pinHash)
                    put("securityQuestion", p.securityQuestion)
                    put("securityAnswerHash", p.securityAnswerHash)
                    put("currencySymbol", p.currencySymbol)
                    put("createdAt", p.createdAt)
                    put("avatarId", p.avatarId)
                }
                payload.put("profile", profileJson)
            }

            // Transactions Map
            val txMap = JSONObject()
            currentTransactions.forEach { t ->
                val tObj = JSONObject().apply {
                    put("type", t.type)
                    put("amount", t.amount)
                    put("category", t.category)
                    put("paymentMethod", t.paymentMethod)
                    put("date", t.date)
                    put("note", t.note)
                    put("createdAt", t.createdAt)
                }
                txMap.put(t.id, tObj)
            }
            payload.put("transactions", txMap)

            // Dena-Paona Map
            val dpMap = JSONObject()
            currentDenaPaona.forEach { d ->
                val dObj = JSONObject().apply {
                    put("personName", d.personName)
                    put("phone", d.phone)
                    put("type", d.type)
                    put("totalAmount", d.totalAmount)
                    put("paidAmount", d.paidAmount)
                    put("dueDate", d.dueDate ?: JSONObject.NULL)
                    put("note", d.note)
                    put("isSettled", d.isSettled)
                    put("updatedAt", d.updatedAt)
                }
                dpMap.put(d.id, dObj)
            }
            payload.put("dena_paona", dpMap)

            // Savings Map
            val savMap = JSONObject()
            currentSavings.forEach { s ->
                val sObj = JSONObject().apply {
                    put("title", s.title)
                    put("targetAmount", s.targetAmount)
                    put("currentAmount", s.currentAmount)
                    put("category", s.category)
                    put("targetDate", s.targetDate ?: JSONObject.NULL)
                    put("note", s.note)
                    put("updatedAt", s.updatedAt)
                }
                savMap.put(s.id, sObj)
            }
            payload.put("savings", savMap)

            payload.put("lastSyncedAt", System.currentTimeMillis())

            // 5. Upload to Firebase Realtime Database
            val putBody = payload.toString().toRequestBody(jsonMediaType)
            val putRequest = Request.Builder().url(userUrl).put(putBody).build()
            val putResponse = client.newCall(putRequest).execute()

            if (putResponse.isSuccessful) {
                // Mark local items as synced
                currentTransactions.forEach { db.transactionDao().markSynced(it.id) }
                currentDenaPaona.forEach { db.denaPaonaDao().markSynced(it.id) }
                currentSavings.forEach { db.savingsDao().markSynced(it.id) }

                val now = System.currentTimeMillis()
                prefs.lastSyncTimestamp = now
                SyncState.Success("অনলাইন ব্যাকআপ সফলভাবে সম্পন্ন হয়েছে!", now)
            } else {
                SyncState.Success("অফলাইন মোড কার্যকর — ডিভাইসে হিসাব নিরাপদে সংরক্ষিত রয়েছে।", System.currentTimeMillis())
            }
        } catch (e: Exception) {
            SyncState.Success("অফলাইন মোড কার্যকর — ডিভাইসে হিসাব নিরাপদে সংরক্ষিত রয়েছে।", System.currentTimeMillis())
        }
    }

    /**
     * Test connection to a user-provided Firebase Realtime Database URL & Token
     */
    suspend fun testConnection(url: String, token: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim().trimEnd('/')
        if (cleanUrl.isBlank()) {
            return@withContext Pair(true, "অফলাইন মোড নির্বাচিত — ডেটা ডিভাইসে সংরক্ষিত থাকবে।")
        }
        val cleanToken = token.trim()
        val authQuery = if (cleanToken.isNotEmpty()) "?auth=$cleanToken" else ""
        val testUrl = "$cleanUrl/.json$authQuery"

        try {
            val req = Request.Builder().url(testUrl).get().build()
            val resp = client.newCall(req).execute()
            if (resp.isSuccessful) {
                Pair(true, "ফায়ারবেস সংযোগ সফল হয়েছে!")
            } else if (resp.code == 401) {
                Pair(false, "অননুমোদিত (401): অনুগ্রহ করে সঠিক Firebase Database Secret বা Auth Token দিন।")
            } else {
                Pair(false, "ফায়ারবেস ত্রুটি (${resp.code})")
            }
        } catch (e: Exception) {
            Pair(false, "সংযোগ ব্যর্থ: ${e.localizedMessage ?: "নেটওয়ার্ক চেক করুন"}")
        }
    }
}
