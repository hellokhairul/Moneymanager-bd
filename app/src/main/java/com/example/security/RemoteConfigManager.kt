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
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
 * the remote settings (is_killed, kill_message, force_update, min_version_code).
 *
 * It checks these values against the currently installed version code on startup
 * and provides state to block the UI if is_killed is true or a force update is required.
 */
class RemoteConfigManager(private val context: Context) {

    private val _configState = MutableStateFlow(
        SecurityConfig(
            updateUrl = "https://play.google.com/store/apps/details?id=${context.packageName}"
        )
    )
    val configState: StateFlow<SecurityConfig> = _configState.asStateFlow()

    companion object {
        private const val TAG = "RemoteConfigManager"

        // Firebase Remote Config Keys
        const val KEY_APP_SECURITY_JSON = "app_security_config"
        const val KEY_IS_KILLED = "is_killed"
        const val KEY_KILL_MESSAGE = "kill_message"
        const val KEY_FORCE_UPDATE = "force_update"
        const val KEY_MIN_VERSION_CODE = "min_version_code"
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
     * Initializes Firebase Remote Config, fetches the latest values,
     * and parses both JSON payload and individual keys.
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
                val configSettings = FirebaseRemoteConfigSettings.Builder()
                    .setMinimumFetchIntervalInSeconds(3600) // 1 hour fetch interval for production
                    .build()
                remoteConfig.setConfigSettingsAsync(configSettings).await()

                // Default fallback values
                val defaultMap = HashMap<String, Any>().apply {
                    put(KEY_IS_KILLED, false)
                    put(KEY_KILL_MESSAGE, "এই অ্যাপ সংস্করণটি সাময়িকভাবে বন্ধ রয়েছে।")
                    put(KEY_FORCE_UPDATE, false)
                    put(KEY_MIN_VERSION_CODE, 1)
                    put(KEY_UPDATE_URL, "https://play.google.com/store/apps/details?id=${context.packageName}")
                }
                remoteConfig.setDefaultsAsync(defaultMap).await()

                // Fetch and activate latest configuration
                remoteConfig.fetchAndActivate().await()

                // 1. Try parsing JSON block first if defined in 'app_security_config'
                val jsonString = remoteConfig.getString(KEY_APP_SECURITY_JSON)
                if (jsonString.isNotBlank()) {
                    try {
                        val json = JSONObject(jsonString)
                        val isKilled = json.optBoolean("is_killed", false)
                        val killMsg = json.optString("kill_message", "এই অ্যাপ সংস্করণটি সাময়িকভাবে বন্ধ রয়েছে।")
                        val forceUp = json.optBoolean("force_update", false)
                        val minVersion = json.optInt("min_version_code", 1)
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
                        Log.i(TAG, "RemoteConfig successfully parsed from JSON: isKilled=$isKilled, minVersion=$minVersion")
                        return@withContext
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed parsing app_security_config JSON string, falling back to individual keys", e)
                    }
                }

                // 2. Read individual keys
                val isKilled = remoteConfig.getBoolean(KEY_IS_KILLED)
                val killMsg = remoteConfig.getString(KEY_KILL_MESSAGE).ifBlank {
                    "এই অ্যাপ সংস্করণটি সাময়িকভাবে বন্ধ রয়েছে।"
                }
                val forceUp = remoteConfig.getBoolean(KEY_FORCE_UPDATE)
                val minVersion = remoteConfig.getLong(KEY_MIN_VERSION_CODE).toInt().coerceAtLeast(1)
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
                Log.i(TAG, "RemoteConfig fetched: isKilled=$isKilled, forceUpdate=$forceUp, minVersion=$minVersion")

            } catch (e: Exception) {
                Log.e(TAG, "Error fetching Firebase Remote Config: ${e.message}")
            }
        }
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
                    text = if (isForceUpdateOnly) "নতুন সংস্করণ আবশ্যক" else "অ্যাপ অ্যাক্সেস স্থগিত",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (isForceUpdateOnly)
                        "আপনার অ্যাপটির সংস্করণ পুরানো হয়ে গেছে। নতুন নিরাপত্তা ফিচার পেতে এখনই প্লে-স্টোর থেকে আপডেট করুন।"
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (isForceUpdateOnly) "প্লে-স্টোর থেকে আপডেট করুন" else "অফিসিয়াল অ্যাপ পেজে যান")
                }
            }
        }
    }
}
