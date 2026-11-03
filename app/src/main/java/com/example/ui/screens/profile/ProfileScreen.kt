package com.example.ui.screens.profile

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import android.app.DatePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.export.CsvImportResult
import com.example.export.PdfStatementData
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    authViewModel: AuthViewModel,
    moneyManagerViewModel: MoneyManagerViewModel,
    currentUser: UserProfileEntity?,
    currentLanguage: String = "en",
    onLanguageChange: (String) -> Unit = {},
    onLogout: () -> Unit
) {
    val strings = com.example.util.LocalAppStrings.current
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

    var showPdfDialog by remember { mutableStateOf(false) }
    var autoSyncEnabled by remember { mutableStateOf(prefs.isAutoSyncEnabled) }

    var pendingPdfDataForSave by remember { mutableStateOf<PdfStatementData?>(null) }
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null && pendingPdfDataForSave != null) {
            val d = pendingPdfDataForSave!!
            val success = ExportHelper.writePdfToUri(
                context,
                uri,
                currentUser,
                allTransactions,
                d.startDateMillis,
                d.endDateMillis
            )
            if (success) {
                Toast.makeText(context, "পিডিএফ ফাইল ডিভাইসে সংরক্ষিত হয়েছে!", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "পিডিএফ সেভ করতে ত্রুটি হয়েছে", Toast.LENGTH_SHORT).show()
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
                            contentDescription = strings.editProfile,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Language Selection Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = strings.languageSelectionTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = strings.languageSelectionSubtitle,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // English option
                        FilterChip(
                            selected = currentLanguage == "en",
                            onClick = { onLanguageChange("en") },
                            label = {
                                Text(
                                    text = "🇬🇧 English",
                                    fontWeight = if (currentLanguage == "en") FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )

                        // Bangla option
                        FilterChip(
                            selected = currentLanguage == "bn",
                            onClick = { onLanguageChange("bn") },
                            label = {
                                Text(
                                    text = "🇧🇩 বাংলা",
                                    fontWeight = if (currentLanguage == "bn") FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.weight(1f)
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
                        text = strings.dataExportTitle,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                    Text(
                        text = strings.dataExportSubtitle,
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
                                        "Money Manager BD — Excel Report"
                                    )
                                } else {
                                    Toast.makeText(context, "Export error", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.excelBackup, fontSize = 12.sp)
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
                            Text(strings.restoreBackup, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Native PDF Statement Export with Date Range
                    Button(
                        onClick = { showPdfDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.downloadPdfStatement, fontSize = 12.sp)
                    }
                }
            }
        }

        // Online Backup & Sync Section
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
                                text = strings.cloudBackupTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            val lastSyncStr = if (prefs.lastSyncTimestamp > 0)
                                dateFormat.format(Date(prefs.lastSyncTimestamp))
                            else strings.autoBackupEnabled
                            Text(
                                text = "${strings.lastBackupText}: $lastSyncStr",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            )
                        }

                        FilledTonalButton(
                            onClick = { moneyManagerViewModel.syncWithCloud() },
                            enabled = syncState !is SyncState.Syncing,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (syncState is SyncState.Syncing) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.backupNowBtn, fontSize = 11.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Auto-sync Indicator Banner
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (autoSyncEnabled) IncomeGreen.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (autoSyncEnabled) Icons.Default.CheckCircle else Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = if (autoSyncEnabled) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (autoSyncEnabled) strings.autoBackupEnabled else strings.autoBackupDisabled,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (autoSyncEnabled) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                    Text(
                                        text = strings.autoBackupDesc,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                    )
                                }
                            }

                            Switch(
                                checked = autoSyncEnabled,
                                onCheckedChange = { checked ->
                                    autoSyncEnabled = checked
                                    prefs.isAutoSyncEnabled = checked
                                    if (checked) {
                                        moneyManagerViewModel.triggerAutoSync()
                                    }
                                },
                                modifier = Modifier.height(24.dp)
                            )
                        }
                    }

                    if (syncState is SyncState.Success) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = (syncState as SyncState.Success).message,
                            color = IncomeGreen,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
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

    // Native PDF Date Range Statement Dialog
    if (showPdfDialog) {
        PdfDateRangeDialog(
            allTransactions = allTransactions,
            currentUser = currentUser,
            onDismiss = { showPdfDialog = false },
            onSharePdf = { data ->
                val file = ExportHelper.exportToPdfReport(
                    context = context,
                    profile = currentUser,
                    allTransactions = allTransactions,
                    startDateMillis = data.startDateMillis,
                    endDateMillis = data.endDateMillis
                )
                if (file != null) {
                    ExportHelper.shareFile(
                        context = context,
                        file = file,
                        mimeType = "application/pdf",
                        title = "Money Manager BD — স্টেটমেন্ট.pdf"
                    )
                } else {
                    Toast.makeText(context, "পিডিএফ তৈরি করতে সমস্যা হয়েছে", Toast.LENGTH_SHORT).show()
                }
            },
            onSavePdf = { data ->
                pendingPdfDataForSave = data
                val fileName = "MoneyManagerBD_Statement_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.pdf"
                savePdfLauncher.launch(fileName)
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

@Composable
fun PdfDateRangeDialog(
    allTransactions: List<com.example.data.entity.TransactionEntity>,
    currentUser: UserProfileEntity?,
    onDismiss: () -> Unit,
    onSharePdf: (PdfStatementData) -> Unit,
    onSavePdf: (PdfStatementData) -> Unit
) {
    val context = LocalContext.current
    val displayFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    val monthStartCal = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val monthEndCal = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }

    var startDateMillis by remember { mutableStateOf(monthStartCal.timeInMillis) }
    var endDateMillis by remember { mutableStateOf(monthEndCal.timeInMillis) }
    var selectedPreset by remember { mutableStateOf("THIS_MONTH") }

    val statementData = remember(startDateMillis, endDateMillis, allTransactions) {
        ExportHelper.calculateStatementData(allTransactions, startDateMillis, endDateMillis)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "পিডিএফ স্টেটমেন্ট প্রস্তুতকারক",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "বিবরণীর সময়কাল ও ফিল্টার নির্বাচন করুন:",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )

                // Quick Presets Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedPreset == "THIS_MONTH",
                        onClick = {
                            selectedPreset = "THIS_MONTH"
                            val c1 = Calendar.getInstance().apply {
                                set(Calendar.DAY_OF_MONTH, 1)
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            val c2 = Calendar.getInstance().apply {
                                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                                set(Calendar.HOUR_OF_DAY, 23)
                                set(Calendar.MINUTE, 59)
                                set(Calendar.SECOND, 59)
                                set(Calendar.MILLISECOND, 999)
                            }
                            startDateMillis = c1.timeInMillis
                            endDateMillis = c2.timeInMillis
                        },
                        label = { Text("এই মাস", fontSize = 11.sp) }
                    )

                    FilterChip(
                        selected = selectedPreset == "LAST_MONTH",
                        onClick = {
                            selectedPreset = "LAST_MONTH"
                            val c1 = Calendar.getInstance().apply {
                                add(Calendar.MONTH, -1)
                                set(Calendar.DAY_OF_MONTH, 1)
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            val c2 = Calendar.getInstance().apply {
                                add(Calendar.MONTH, -1)
                                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                                set(Calendar.HOUR_OF_DAY, 23)
                                set(Calendar.MINUTE, 59)
                                set(Calendar.SECOND, 59)
                                set(Calendar.MILLISECOND, 999)
                            }
                            startDateMillis = c1.timeInMillis
                            endDateMillis = c2.timeInMillis
                        },
                        label = { Text("গত মাস", fontSize = 11.sp) }
                    )

                    FilterChip(
                        selected = selectedPreset == "LAST_30_DAYS",
                        onClick = {
                            selectedPreset = "LAST_30_DAYS"
                            val c1 = Calendar.getInstance().apply {
                                add(Calendar.DAY_OF_YEAR, -30)
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            startDateMillis = c1.timeInMillis
                            endDateMillis = System.currentTimeMillis()
                        },
                        label = { Text("৩০ দিন", fontSize = 11.sp) }
                    )

                    FilterChip(
                        selected = selectedPreset == "ALL_TIME",
                        onClick = {
                            selectedPreset = "ALL_TIME"
                            val earliest = allTransactions.minOfOrNull { it.date } ?: (System.currentTimeMillis() - 365L * 86400000L)
                            startDateMillis = earliest
                            endDateMillis = System.currentTimeMillis()
                        },
                        label = { Text("সব হিসাব", fontSize = 11.sp) }
                    )
                }

                // Date Picker Pickers Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val c = Calendar.getInstance().apply { timeInMillis = startDateMillis }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val sel = Calendar.getInstance().apply {
                                        set(y, m, d, 0, 0, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    startDateMillis = sel.timeInMillis
                                    selectedPreset = "CUSTOM"
                                },
                                c.get(Calendar.YEAR),
                                c.get(Calendar.MONTH),
                                c.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text("হতে (শুরু)", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(displayFormat.format(Date(startDateMillis)), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val c = Calendar.getInstance().apply { timeInMillis = endDateMillis }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val sel = Calendar.getInstance().apply {
                                        set(y, m, d, 23, 59, 59)
                                        set(Calendar.MILLISECOND, 999)
                                    }
                                    endDateMillis = sel.timeInMillis
                                    selectedPreset = "CUSTOM"
                                },
                                c.get(Calendar.YEAR),
                                c.get(Calendar.MONTH),
                                c.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text("পর্যন্ত (শেষ)", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(displayFormat.format(Date(endDateMillis)), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Balance Calculation Preview Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "আর্থিক বিবরণী প্রিভিউ:",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        )

                        // 1. Opening Balance
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "প্রারম্ভিক ব্যালেন্স (তারিখের আগের):",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "৳ ${statementData.openingBalance.toInt()}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // 2. Period Transactions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "নির্বাচিত সময়ের মোট আয়:",
                                fontSize = 11.sp,
                                color = IncomeGreen
                            )
                            Text(
                                "+৳ ${statementData.periodIncome.toInt()}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = IncomeGreen
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "নির্বাচিত সময়ের মোট ব্যয়:",
                                fontSize = 11.sp,
                                color = ExpenseRed
                            )
                            Text(
                                "-৳ ${statementData.periodExpense.toInt()}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = ExpenseRed
                            )
                        }

                        Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // 3. Closing Balance
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "সমাপনী শেষ ব্যালেন্স (তারিখের পরের):",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "৳ ${statementData.closingBalance.toInt()}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Text(
                            text = "মোট লেনদেন অন্তর্ভুক্ত: ${statementData.periodTransactions.size} টি",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSavePdf(statementData)
                    onDismiss()
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("পিডিএফ সেভ")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    onSharePdf(statementData)
                    onDismiss()
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("শেয়ার")
            }
        }
    )
}

