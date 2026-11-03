package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sync.SyncState
import com.example.ui.theme.*
import com.example.util.AppStrings
import com.example.util.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: String = "Money Manager BD",
    syncState: SyncState = SyncState.Idle,
    isDarkTheme: Boolean = false,
    currentLanguage: String = "en",
    onSyncClick: () -> Unit = {},
    onLanguageToggle: () -> Unit = {},
    onCalculatorClick: () -> Unit = {},
    onThemeToggle: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {}
) {
    val strings = LocalAppStrings.current

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        ),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.linearGradient(listOf(IndigoPrimaryLight, EmeraldSecondaryLight))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.currencySymbol,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    )
                    Text(
                        text = strings.appSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        },
        actions = {
            // Language Switcher Badge (EN <-> বাং)
            Surface(
                onClick = onLanguageToggle,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier
                    .testTag("topbar_language_button")
                    .padding(end = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = strings.languageToggle,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (currentLanguage == "bn") "বাং" else "EN",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            // In-app Calculator Button
            IconButton(
                onClick = onCalculatorClick,
                modifier = Modifier.testTag("topbar_calculator_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Calculate,
                    contentDescription = strings.calculator,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            // Dark / Light Theme Toggle
            IconButton(
                onClick = onThemeToggle,
                modifier = Modifier.testTag("theme_toggle_button")
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = strings.themeToggle,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Profile / Settings quick button
            IconButton(
                onClick = onProfileClick,
                modifier = Modifier.testTag("profile_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = strings.profile,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

enum class BottomNavTab(val defaultLabel: String, val icon: ImageVector, val tag: String) {
    DASHBOARD("ড্যাশবোর্ড", Icons.Default.Dashboard, "tab_dashboard"),
    TRANSACTIONS("লেনদেন", Icons.Default.ReceiptLong, "tab_transactions"),
    DENA_PAONA("দেনা-পাওনা", Icons.Default.Handshake, "tab_dena_paona"),
    SAVINGS("সঞ্চয়", Icons.Default.Savings, "tab_savings"),
    BUDGET_SETTINGS("বাজেট ও সেটিংস", Icons.Default.Tune, "tab_budget_settings");

    fun getLabel(strings: AppStrings): String {
        return when (this) {
            DASHBOARD -> strings.navDashboard
            TRANSACTIONS -> strings.navTransactions
            DENA_PAONA -> strings.navDenaPaona
            SAVINGS -> strings.navSavings
            BUDGET_SETTINGS -> strings.navSettings
        }
    }
}

@Composable
fun AppBottomBar(
    currentTab: BottomNavTab,
    onTabSelected: (BottomNavTab) -> Unit
) {
    val strings = LocalAppStrings.current

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        modifier = Modifier.navigationBarsPadding()
    ) {
        BottomNavTab.entries.forEach { tab ->
            val isSelected = currentTab == tab
            val labelText = tab.getLabel(strings)
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = labelText
                    )
                },
                label = {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 11.sp
                        )
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag(tab.tag)
            )
        }
    }
}
