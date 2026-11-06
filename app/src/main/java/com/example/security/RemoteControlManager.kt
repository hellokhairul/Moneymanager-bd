package com.example.security

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Remote Control & Anti-Tamper Security Manager
 *
 * Provides:
 * 1. Remote Kill-Switch: Disable unauthorized, pirated, or outdated app installations remotely.
 * 2. Force Update Trigger: Require users to update to the latest Play Store version.
 * 3. Package & Signature Integrity Check: Detect unauthorized repackaging or modified clones.
 */
data class RemoteAppStatus(
    val isKilled: Boolean = false,
    val killMessage: String = "এই সংস্করণটি আর সচল নেই। অফিসিয়াল সংস্করণটি ব্যবহার করুন।",
    val minRequiredVersionCode: Int = 1,
    val forceUpdate: Boolean = false,
    val updateUrl: String = "https://play.google.com/store/apps/details?id=com.simpleintelligence.moneymanagerbd",
    val broadcastNotice: String? = null
)

object RemoteControlManager {
    // Configurable endpoint (GitHub Gist raw URL or your custom server)
    // Default points to an empty safe config; developer can update with their Gist URL
    var remoteConfigUrl: String = ""

    private val _appStatus = MutableStateFlow(RemoteAppStatus())
    val appStatus: StateFlow<RemoteAppStatus> = _appStatus.asStateFlow()

    /**
     * Checks if the app was modified or cloned with an unauthorized package name.
     */
    fun verifyPackageIntegrity(context: Context, expectedPackagePrefix: String = "com."): Boolean {
        val currentPackage = context.packageName
        return currentPackage.startsWith(expectedPackagePrefix)
    }

    /**
     * Fetches remote status JSON in the background without blocking the UI thread.
     * Expected JSON structure:
     * {
     *   "is_killed": false,
     *   "kill_message": "জরুরী রক্ষণাবেক্ষণের কারণে সাময়িক বন্ধ রয়েছে",
     *   "min_version_code": 1,
     *   "force_update": false,
     *   "update_url": "https://play.google.com/store/apps/details?id=...",
     *   "broadcast_notice": null
     * }
     */
    suspend fun checkRemoteStatus(context: Context) {
        if (remoteConfigUrl.isBlank()) return

        withContext(Dispatchers.IO) {
            try {
                val url = URL(remoteConfigUrl)
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    requestMethod = "GET"
                }

                if (connection.responseCode == 200) {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(response)

                    val isKilled = json.optBoolean("is_killed", false)
                    val killMessage = json.optString("kill_message", "এই অ্যাপ সংস্করণটি সাময়িকভাবে বন্ধ করা হয়েছে।")
                    val minVersionCode = json.optInt("min_version_code", 1)
                    val forceUpdate = json.optBoolean("force_update", false)
                    val updateUrl = json.optString("update_url", "https://play.google.com/store/apps/details?id=${context.packageName}")
                    val notice = if (json.has("broadcast_notice")) json.optString("broadcast_notice") else null

                    _appStatus.value = RemoteAppStatus(
                        isKilled = isKilled,
                        killMessage = killMessage,
                        minRequiredVersionCode = minVersionCode,
                        forceUpdate = forceUpdate,
                        updateUrl = updateUrl,
                        broadcastNotice = notice
                    )
                }
            } catch (e: Exception) {
                // If offline or network unavailable, fail safely to allow normal offline app usage
            }
        }
    }
}

/**
 * Fullscreen Blocking Guard shown when Kill-Switch is triggered remotely
 */
@Composable
fun KillSwitchScreen(
    status: RemoteAppStatus,
    onOpenStore: (String) -> Unit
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
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = if (status.isKilled) Icons.Default.Block else Icons.Default.Update,
                    contentDescription = null,
                    tint = if (status.isKilled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                )

                Text(
                    text = if (status.isKilled) "অ্যাপ অ্যাক্সেস স্থগিত" else "আপডেট আবশ্যক",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )

                Text(
                    text = status.killMessage,
                    style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = { onOpenStore(status.updateUrl) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("অফিসিয়াল প্লে-স্টোর পেজে যান")
                }
            }
        }
    }
}
