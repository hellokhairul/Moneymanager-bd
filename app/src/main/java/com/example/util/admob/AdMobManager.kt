package com.example.util.admob

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * AdMob Management Architecture for future monetization.
 *
 * Recommended Ad Placements for Personal Finance Apps:
 * 1. Adaptive Banner: Positioned at the bottom of the Transactions screen or above the BottomBar.
 *    Non-intrusive, never covers FAB or numeric input fields.
 * 2. Interstitial Ad: Triggered after completing a PDF report generation or monthly statement export.
 *    Natural user pause point where users do not feel annoyed.
 * 3. Rewarded Video: Optional bonus feature (e.g., unlock custom PDF report branding or extra cloud storage).
 */
object AdMobManager {
    // Flag to enable/disable ads globally from remote config or app settings
    var isAdsEnabled: Boolean = false

    // Official Google AdMob Test Ad Unit IDs for safe testing during development
    const val TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
    const val TEST_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    // When ready to monetize, place real Production Ad Unit IDs here
    var productionBannerId: String = ""
    var productionInterstitialId: String = ""

    fun initialize(context: Context) {
        // When play-services-ads is added, initialize MobileAds.initialize(context)
    }

    fun showInterstitial(context: Context, onDismiss: () -> Unit = {}) {
        // Will show interstitial ad if loaded, then execute callback
        onDismiss()
    }
}

/**
 * Clean UI container for the Banner Ad slot.
 * Only renders when ads are enabled, preventing layout glitches.
 */
@Composable
fun AdBannerSlot(
    modifier: Modifier = Modifier,
    isAdEnabled: Boolean = AdMobManager.isAdsEnabled
) {
    if (!isAdEnabled) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Ad Space (AdMob Placeholder)",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        )
    }
}
