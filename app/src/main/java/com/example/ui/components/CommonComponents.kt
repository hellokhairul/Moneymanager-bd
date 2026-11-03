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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: String = "Money Manager BD",
    syncState: SyncState = SyncState.Idle,
    isDarkTheme: Boolean = false,
    onSyncClick: () -> Unit = {},
    onCalculatorClick: () -> Unit = {},
    onThemeToggle: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {}
) {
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
                        text = "৳",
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
                        text = "হিসাব খাতা",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        },
        actions = {
            // Cloud Sync Button with rotating animation when syncing
            val isSyncing = syncState is SyncState.Syncing
            val rotation by animateFloatAsState(
                targetValue = if (isSyncing) 360f else 0f,
                animationSpec = if (isSyncing) infiniteRepeatable(
                    animation = tween(1000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ) else tween(300),
                label = "sync_rotation"
            )

            IconButton(
                onClick = onSyncClick,
                modifier = Modifier.testTag("sync_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Sync,
                    contentDescription = "ক্লাউড সিঙ্ক করুন",
                    tint = if (isSyncing) IndigoPrimaryLight else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.rotate(rotation)
                )
            }

            // In-app Calculator Button
            IconButton(
                onClick = onCalculatorClick,
                modifier = Modifier.testTag("topbar_calculator_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Calculate,
                    contentDescription = "ক্যালকুলেটর",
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
                    contentDescription = "থিম পরিবর্তন করুন",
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
                    contentDescription = "প্রোফাইল",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

enum class BottomNavTab(val label: String, val icon: ImageVector, val tag: String) {
    DASHBOARD("ড্যাশবোর্ড", Icons.Default.Dashboard, "tab_dashboard"),
    TRANSACTIONS("লেনদেন", Icons.Default.ReceiptLong, "tab_transactions"),
    DENA_PAONA("দেনা-পাওনা", Icons.Default.Handshake, "tab_dena_paona"),
    SAVINGS("সঞ্চয়", Icons.Default.Savings, "tab_savings"),
    BUDGET_SETTINGS("বাজেট ও সেটিংস", Icons.Default.Tune, "tab_budget_settings")
}

@Composable
fun AppBottomBar(
    currentTab: BottomNavTab,
    onTabSelected: (BottomNavTab) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        modifier = Modifier.navigationBarsPadding()
    ) {
        BottomNavTab.entries.forEach { tab ->
            val isSelected = currentTab == tab
            NavigationBarItem(
                selected = isSelected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label
                    )
                },
                label = {
                    Text(
                        text = tab.label,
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
