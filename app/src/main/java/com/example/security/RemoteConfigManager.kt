package com.example.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.SecurityUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Security status model representing remote configuration.
 */
data class SecurityConfig(
    val isKilled: Boolean = false,
    val killMessage: String = "এই অ্যাপ সংস্করণটি সাময়িকভাবে বন্ধ রয়েছে। অফিসিয়াল সংস্করণ ব্যবহার করুন।",
    val forceUpdate: Boolean = false,
    val minVersionCode: Int = 1,
    val updateUrl: String = ""
)

/**
 * RemoteConfigManager class that uses Firebase Remote Config to fetch and parse
 * the remote kill-switch and force-update settings.
 *
 * It uses a 0-second fetch interval and real-time listeners so that changes published
 * in the Firebase Console take effect INSTANTLY on user devices.
 */
class RemoteConfigManager(private val context: Context) {

    private val _configState = MutableStateFlow(
        SecurityConfig(
            updateUrl = "https://play.google.com/store/apps/details?id=${context.packageName}"
        )
    )
    val configState: StateFlow<SecurityConfig> = _configState.asStateFlow()

    private var realTimeListenerRegistered = false

    companion object {
        private const val TAG = "RemoteConfigManager"

        // Firebase Remote Config Keys (Supports both naming conventions)
        const val KEY_APP_SECURITY_JSON = "app_security_config"
        const val KEY_IS_KILLED = "is_killed"
        const val KEY_IS_APP_ACTIVE = "is_app_active" // When false -> kills/blocks app
        const val KEY_KILL_MESSAGE = "kill_message"
        const val KEY_MAINTENANCE_MESSAGE_BN = "maintenance_message_bn"
        const val KEY_MAINTENANCE_MESSAGE_EN = "maintenance_message_en"
        const val KEY_FORCE_UPDATE = "force_update"
        const val KEY_MIN_VERSION_CODE = "min_version_code"
        const val KEY_MIN_REQUIRED_VERSION = "min_required_version"
        const val KEY_UPDATE_URL = "update_url"

        @Volatile
        private var INSTANCE: RemoteConfigManager? = null

        fun getInstance(context: Context): RemoteConfigManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: RemoteConfigManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    /**
     * Retrieves currently installed version code.
     */
    fun getCurrentVersionCode(): Int {
        return try {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode
            }
        } catch (e: Exception) {
            1
        }
    }

    /**
     * Asynchronously triggers fetch and activate without blocking caller.
     */
    fun fetchAndActivateConfigAsync() {
        CoroutineScope(Dispatchers.IO).launch {
            fetchAndActivateConfig()
        }
    }

    /**
     * Initializes Firebase Remote Config with 0-second cache interval for instant response,
     * registers real-time config listener, and applies the latest security status.
     */
    suspend fun fetchAndActivateConfig() {
        withContext(Dispatchers.IO) {
            try {
                // Verify FirebaseApp is initialized
                if (FirebaseApp.getApps(context).isEmpty()) {
                    Log.d(TAG, "FirebaseApp is not initialized yet. Skipping remote config fetch.")
                    return@withContext
                }

                val remoteConfig = FirebaseRemoteConfig.getInstance()

                // Set 0 seconds fetch interval for instant live response
                val configSettings = FirebaseRemoteConfigSettings.Builder()
                    .setMinimumFetchIntervalInSeconds(0)
                    .build()
                remoteConfig.setConfigSettingsAsync(configSettings).await()

                // Default fallback values
                val defaultMap = HashMap<String, Any>().apply {
                    put(KEY_IS_KILLED, false)
                    put(KEY_IS_APP_ACTIVE, true)
                    put(KEY_KILL_MESSAGE, "এই অ্যাপ সংস্করণটি সাময়িকভাবে বন্ধ রয়েছে।")
                    put(KEY_MAINTENANCE_MESSAGE_BN, "এই অ্যাপ সংস্করণটি সাময়িকভাবে রক্ষণাবেক্ষণে রয়েছে।")
                    put(KEY_MAINTENANCE_MESSAGE_EN, "This app is temporarily under maintenance.")
                    put(KEY_FORCE_UPDATE, false)
                    put(KEY_MIN_VERSION_CODE, 1)
                    put(KEY_MIN_REQUIRED_VERSION, 1)
                    put(KEY_UPDATE_URL, "https://play.google.com/store/apps/details?id=${context.packageName}")
                }
                remoteConfig.setDefaultsAsync(defaultMap).await()

                // Register Real-time update listener so changes in Firebase Console apply immediately!
                if (!realTimeListenerRegistered) {
                    try {
                        remoteConfig.addOnConfigUpdateListener(object : ConfigUpdateListener {
                            override fun onUpdate(configUpdate: ConfigUpdate) {
                                Log.i(TAG, "Firebase Real-time config update received: ${configUpdate.updatedKeys}")
                                remoteConfig.activate().addOnCompleteListener {
                                    applyConfigFromRemote(remoteConfig)
                                }
                            }

                            override fun onError(error: FirebaseRemoteConfigException) {
                                Log.e(TAG, "Real-time config update error: ${error.message}")
                            }
                        })
                        realTimeListenerRegistered = true
                        Log.i(TAG, "Real-time config update listener registered successfully.")
                    } catch (e: Exception) {
                        Log.w(TAG, "Could not register real-time update listener: ${e.message}")
                    }
                }

                // Fetch and activate latest configuration
                remoteConfig.fetchAndActivate().await()
                applyConfigFromRemote(remoteConfig)

            } catch (e: Exception) {
                Log.e(TAG, "Error fetching Firebase Remote Config: ${e.message}")
            }
        }
    }

    /**
     * Extracts values from remote config and publishes to _configState.
     */
    private fun applyConfigFromRemote(remoteConfig: FirebaseRemoteConfig) {
        // 1. Try parsing JSON block first if defined in 'app_security_config'
        val jsonString = remoteConfig.getString(KEY_APP_SECURITY_JSON)
        if (jsonString.isNotBlank()) {
            try {
                val json = JSONObject(jsonString)
                val isKilled = json.optBoolean("is_killed", false) || (json.has("is_app_active") && !json.optBoolean("is_app_active", true))
                val killMsg = json.optString("maintenance_message_bn", "").ifBlank {
                    json.optString("kill_message", "এই অ্যাপ সংস্করণটি সাময়িকভাবে বন্ধ রয়েছে।")
                }
                val forceUp = json.optBoolean("force_update", false)
                val minVersion = maxOf(json.optInt("min_version_code", 1), json.optInt("min_required_version", 1))
                val url = json.optString(
                    "update_url",
                    "https://play.google.com/store/apps/details?id=${context.packageName}"
                )

                _configState.value = SecurityConfig(
                    isKilled = isKilled,
                    killMessage = killMsg,
                    forceUpdate = forceUp,
                    minVersionCode = minVersion,
                    updateUrl = url
                )
                Log.i(TAG, "RemoteConfig applied from JSON: isKilled=$isKilled, forceUpdate=$forceUp, minVersion=$minVersion")
                return
            } catch (e: Exception) {
                Log.w(TAG, "Failed parsing app_security_config JSON, falling back to individual keys", e)
            }
        }

        // 2. Read individual keys
        val rawIsKilled = remoteConfig.getBoolean(KEY_IS_KILLED)
        val allKeys = remoteConfig.all
        val hasIsAppActive = allKeys.containsKey(KEY_IS_APP_ACTIVE)
        val isAppActive = if (hasIsAppActive) remoteConfig.getBoolean(KEY_IS_APP_ACTIVE) else true

        // If either is_killed is true OR is_app_active is explicitly false -> KILL / BLOCK APP
        val isKilled = rawIsKilled || (!isAppActive)

        // Read custom maintenance message if provided
        val msgBn = remoteConfig.getString(KEY_MAINTENANCE_MESSAGE_BN)
        val msgKill = remoteConfig.getString(KEY_KILL_MESSAGE)
        val msgEn = remoteConfig.getString(KEY_MAINTENANCE_MESSAGE_EN)
        val killMsg = when {
            msgBn.isNotBlank() -> msgBn
            msgKill.isNotBlank() -> msgKill
            msgEn.isNotBlank() -> msgEn
            else -> "এই অ্যাপ সংস্করণটি সাময়িকভাবে বন্ধ রয়েছে। অফিসিয়াল সংস্করণ ব্যবহার করুন।"
        }

        val forceUp = remoteConfig.getBoolean(KEY_FORCE_UPDATE)
        val minVersionCode = remoteConfig.getLong(KEY_MIN_VERSION_CODE)
        val minReqVersion = remoteConfig.getLong(KEY_MIN_REQUIRED_VERSION)
        val minVersion = maxOf(minVersionCode, minReqVersion).toInt().coerceAtLeast(1)

        val url = remoteConfig.getString(KEY_UPDATE_URL).ifBlank {
            "https://play.google.com/store/apps/details?id=${context.packageName}"
        }

        _configState.value = SecurityConfig(
            isKilled = isKilled,
            killMessage = killMsg,
            forceUpdate = forceUp,
            minVersionCode = minVersion,
            updateUrl = url
        )
        Log.i(TAG, "RemoteConfig applied: isKilled=$isKilled, isAppActive=$isAppActive, minVersion=$minVersion")
    }

    /**
     * Evaluates if the current app instance should be blocked.
     * Blocked if is_killed is true OR if current version is below minVersionCode and forceUpdate is true.
     */
    fun shouldBlockApp(config: SecurityConfig): Boolean {
        if (config.isKilled) return true
        val currentVer = getCurrentVersionCode()
        return config.forceUpdate && currentVer < config.minVersionCode
    }
}

/**
 * Full-screen blocking dialog when is_killed is true or version update is enforced.
 */
@Composable
fun FullScreenKillDialog(
    securityConfig: SecurityConfig,
    isForceUpdateOnly: Boolean,
    onOpenPlayStore: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isForceUpdateOnly) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isForceUpdateOnly) Icons.Default.SecurityUpdate else Icons.Default.Block,
                            contentDescription = null,
                            tint = if (isForceUpdateOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                Text(
                    text = if (isForceUpdateOnly) "নতুন সংস্করণ আবশ্যক" else "অ্যাপ অ্যাক্সেস সাময়িকভাবে স্থগিত",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (isForceUpdateOnly)
                        "আপনার অ্যাপটির সংস্করণ পুরানো হয়ে গেছে। নতুন নিরাপত্তা ও ফিচার পেতে এখনই গুগল প্লে-স্টোর থেকে আপডেট করুন।"
                    else
                        securityConfig.killMessage,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 22.sp
                    ),
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = { onOpenPlayStore(securityConfig.updateUrl) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isForceUpdateOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (isForceUpdateOnly) "গুগল প্লে থেকে আপডেট করুন" else "অফিসিয়াল অ্যাপ পেজে যান")
                }
            }
        }
    }
}
