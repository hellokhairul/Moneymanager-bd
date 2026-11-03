package com.example.ui.screens.profile

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entity.UserProfileEntity
import com.example.data.preferences.AppPreferences
import com.example.export.ExportHelper
import com.example.security.SecurityHelper
import com.example.sync.SyncState
import com.example.ui.theme.*
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.MoneyManagerViewModel
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.export.CsvImportResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    authViewModel: AuthViewModel,
    moneyManagerViewModel: MoneyManagerViewModel,
    currentUser: UserProfileEntity?,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { AppPreferences(context) }
    val syncState by moneyManagerViewModel.syncState.collectAsState()
    val allTransactions by moneyManagerViewModel.allTransactions.collectAsState()
    val denaPaonaList by moneyManagerViewModel.denaPaonaList.collectAsState()
    val savingsList by moneyManagerViewModel.savingsList.collectAsState()

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    var biometricLockEnabled by remember { mutableStateOf(prefs.isBiometricEnabled) }
    var pinLockEnabled by remember { mutableStateOf(prefs.isPinLockEnabled) }
    var dailyReminderEnabled by remember { mutableStateOf(prefs.isDailyReminderEnabled) }
    var budgetAlertEnabled by remember { mutableStateOf(prefs.isBudgetAlertEnabled) }
    var darkModePref by remember { mutableStateOf(prefs.darkMode) }

    var pendingImportResult by remember { mutableStateOf<CsvImportResult?>(null) }
    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val userMobile = currentUser?.mobile ?: ""
            val result = ExportHelper.importTransactionsFromCsv(context, uri, userMobile)
            if (result.success) {
                pendingImportResult = result
            } else {
                Toast.makeText(
                    context,
                    result.errorMessage ?: "CSV ফাইল ইম্পোর্ট করা যায়নি",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // User Profile Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(IndigoPrimaryLight, EmeraldSecondaryLight)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (currentUser?.name?.take(1) ?: "U").uppercase(),
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentUser?.name ?: "ইউজার",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = currentUser?.mobile ?: "",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "মুদ্রা: ${currentUser?.currencySymbol ?: "৳"} (টাকা)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontSize = 11.sp
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    IconButton(onClick = { showEditProfileDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "প্রোফাইল এডিট",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Data Export Section (PDF & Excel)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "ডাটা এক্সপোর্ট (রিপোর্ট ও হিসাব বিবরণী)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                    Text(
                        text = "আপনার সকল আয়-ব্যয় এক্সেল বা প্রিন্ট উপযোগী রিপোর্টে এক্সপোর্ট করুন",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Excel Export
                        FilledTonalButton(
                            onClick = {
                                val file = ExportHelper.exportToExcelCsv(
                                    context,
                                    currentUser?.mobile ?: "",
                                    allTransactions
                                )
                                if (file != null) {
                                    ExportHelper.shareFile(
                                        context,
                                        file,
                                        "text/csv",
                                        "Money Manager BD — এক্সেল রিপোর্ট"
                                    )
                                } else {
                                    Toast.makeText(context, "এক্সপোর্ট করতে সমস্যা হয়েছে", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CSV ব্যাকআপ", fontSize = 12.sp)
                        }

                        // CSV Import
                        OutlinedButton(
                            onClick = {
                                csvPickerLauncher.launch("text/*")
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CSV রিস্টোর", fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // HTML / PDF Report Export
                    FilledTonalButton(
                        onClick = {
                            val file = ExportHelper.exportToHtmlReport(
                                context,
                                currentUser,
                                allTransactions,
                                denaPaonaList,
                                savingsList
                            )
                            if (file != null) {
                                ExportHelper.shareFile(
                                    context,
                                    file,
                                    "text/html",
                                    "Money Manager BD — আর্থিক স্টেটমেন্ট"
                                )
                            } else {
                                Toast.makeText(context, "স্টেটমেন্ট তৈরি করতে সমস্যা হয়েছে", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("পিডিএফ / এইচটিএমএল স্টেটমেন্ট ডাউনলোড", fontSize = 12.sp)
                    }
                }
            }
        }

        // Cloud Backup & Sync Section
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ক্লাউড সিনক্রোনাইজেশন (Firebase)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            val lastSyncStr = if (prefs.lastSyncTimestamp > 0)
                                dateFormat.format(Date(prefs.lastSyncTimestamp))
                            else "এখনো ক্লাউডে সিঙ্ক করা হয়নি"
                            Text(
                                text = "সর্বশেষ সিঙ্ক: $lastSyncStr",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            )
                        }

                        Button(
                            onClick = { moneyManagerViewModel.syncWithCloud() },
                            enabled = syncState !is SyncState.Syncing,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (syncState is SyncState.Syncing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("সিঙ্ক করুন", fontSize = 12.sp)
                            }
                        }
                    }

                    if (syncState is SyncState.Success) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = (syncState as SyncState.Success).message,
                            color = IncomeGreen,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    } else if (syncState is SyncState.Error) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = (syncState as SyncState.Error).error,
                            color = ExpenseRed,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // Security & App Lock Settings
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "নিরাপত্তা ও অ্যাপ লক",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Biometric Lock Toggle
                    val canBio = SecurityHelper.canAuthenticateWithBiometrics(context)
                    SettingsToggleRow(
                        title = "ফিঙ্গারপ্রিন্ট / বায়োমেট্রিক লক",
                        subtitle = if (canBio) "অ্যাপ খুলতে ফিঙ্গারপ্রিন্ট স্ক্যান চাইবে" else "আপনার ডিভাইসে বায়োমেট্রিক সেন্সর সক্রিয় নেই",
                        checked = biometricLockEnabled,
                        enabled = canBio,
                        icon = Icons.Default.Fingerprint,
                        onCheckedChange = { checked ->
                            biometricLockEnabled = checked
                            prefs.isBiometricEnabled = checked
                        }
                    )

                    Divider(modifier = Modifier.padding(vertical = 4.dp))

                    // PIN Lock Toggle
                    SettingsToggleRow(
                        title = "PIN লক",
                        subtitle = "অ্যাপে প্রবেশের সময় ৪-৬ সংখ্যার PIN চাইবে",
                        checked = pinLockEnabled,
                        icon = Icons.Default.Lock,
                        onCheckedChange = { checked ->
                            pinLockEnabled = checked
                            prefs.isPinLockEnabled = checked
                        }
                    )

                    Divider(modifier = Modifier.padding(vertical = 4.dp))

                    // Change PIN action
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showChangePinDialog = true }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PIN / পাসওয়ার্ড পরিবর্তন",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                text = "বর্তমান PIN যাচাই করে নতুন PIN সেট করুন",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Notification & Preferences Settings
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "নোটিফিকেশন ও থিম",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // 10 PM daily reminder
                    SettingsToggleRow(
                        title = "দৈনিক রাত ১০:০০ রিমাইন্ডার",
                        subtitle = "আজকের হিসাব আপডেট করেছেন? রিমাইন্ডার নোটিফিকেশন",
                        checked = dailyReminderEnabled,
                        icon = Icons.Default.NotificationsActive,
                        onCheckedChange = { checked ->
                            dailyReminderEnabled = checked
                            prefs.isDailyReminderEnabled = checked
                        }
                    )

                    Divider(modifier = Modifier.padding(vertical = 4.dp))

                    // Budget Alert
                    SettingsToggleRow(
                        title = "বাজেট সীমা অতিক্রম সতর্কতা",
                        subtitle = "খরচ ১০০% অতিক্রম করলে তাৎক্ষণিক অ্যালার্ট পাঠাবে",
                        checked = budgetAlertEnabled,
                        icon = Icons.Default.WarningAmber,
                        onCheckedChange = { checked ->
                            budgetAlertEnabled = checked
                            prefs.isBudgetAlertEnabled = checked
                        }
                    )
                }
            }
        }

        // Logout
        item {
            OutlinedButton(
                onClick = { showLogoutDialog = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.ExitToApp, contentDescription = "লগআউট")
                Spacer(modifier = Modifier.width(8.dp))
                Text("লগআউট করুন")
            }
        }
    }

    // Edit Profile Dialog
    if (showEditProfileDialog) {
        EditProfileDialog(
            currentUser = currentUser,
            onDismiss = { showEditProfileDialog = false },
            onSave = { name, currency ->
                authViewModel.updateProfile(name, currency, currentUser?.avatarId ?: 1)
                showEditProfileDialog = false
            }
        )
    }

    // Change PIN Dialog
    if (showChangePinDialog) {
        ChangePinDialog(
            onDismiss = { showChangePinDialog = false },
            onConfirm = { oldPin, newPin ->
                authViewModel.changePin(oldPin, newPin)
                showChangePinDialog = false
            }
        )
    }

    // Logout Dialog
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("লগআউট নিশ্চিতকরণ") },
            text = { Text("আপনি কি নিশ্চিত যে আপনার একাউন্ট থেকে লগআউট করতে চান?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    }
                ) {
                    Text("লগআউট", color = ExpenseRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("বাতিল")
                }
            }
        )
    }

    // CSV Import Dialog
    pendingImportResult?.let { result ->
        AlertDialog(
            onDismissRequest = { pendingImportResult = null },
            icon = {
                Icon(
                    Icons.Default.FileUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "CSV থেকে লেনদেন রিস্টোর",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text("ফাইল থেকে সফলভাবে ${result.count}টি লেনদেন পাওয়া গেছে। আপনি কি এগুলো আপনার অ্যাকাউন্টে যুক্ত করতে চান?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        moneyManagerViewModel.importTransactions(result.transactions) { count ->
                            pendingImportResult = null
                            Toast.makeText(
                                context,
                                "সফলভাবে $count টি লেনদেন অ্যাকাউন্টে যোগ করা হয়েছে!",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("ইম্পোর্ট সম্পন্ন করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportResult = null }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    icon: ImageVector,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f),
                    fontSize = 11.sp
                )
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
fun EditProfileDialog(
    currentUser: UserProfileEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, currency: String) -> Unit
) {
    var name by remember { mutableStateOf(currentUser?.name ?: "") }
    var currency by remember { mutableStateOf(currentUser?.currencySymbol ?: "৳") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("প্রোফাইল তথ্য এডিট করুন", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("আপনার নাম") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = currency,
                    onValueChange = { currency = it },
                    label = { Text("মুদ্রার প্রতীক") },
                    placeholder = { Text("৳") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, currency) },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("সংরক্ষণ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
fun ChangePinDialog(
    onDismiss: () -> Unit,
    onConfirm: (oldPin: String, newPin: String) -> Unit
) {
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PIN পরিবর্তন করুন", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!errorMsg.isNullOrEmpty()) {
                    Text(text = errorMsg ?: "", color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
                }

                OutlinedTextField(
                    value = oldPin,
                    onValueChange = { if (it.length <= 6) oldPin = it },
                    label = { Text("বর্তমান PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6) newPin = it },
                    label = { Text("নতুন ৪-৬ ডিজিটের PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 6) confirmPin = it },
                    label = { Text("নতুন PIN নিশ্চিত করুন") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (oldPin.length < 4) {
                        errorMsg = "বর্তমান PIN লিখুন"
                        return@Button
                    }
                    if (newPin.length < 4) {
                        errorMsg = "নতুন PIN কমপক্ষে ৪ সংখ্যার হতে হবে"
                        return@Button
                    }
                    if (newPin != confirmPin) {
                        errorMsg = "নতুন উভয় PIN মিলছে না"
                        return@Button
                    }
                    onConfirm(oldPin, newPin)
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("পরিবর্তন নিশ্চিত করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
