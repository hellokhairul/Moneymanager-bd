package com.example.ui.screens.transactions

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entity.TransactionEntity
import com.example.export.CsvImportResult
import com.example.export.ExportHelper
import com.example.ui.components.VoiceInputDialog
import com.example.ui.theme.*
import com.example.ui.viewmodel.MoneyManagerViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

val DefaultIncomeCategories = listOf(
    "বেতন / স্যালারি",
    "ব্যবসা / মুনাফা",
    "ফ্রিল্যান্সিং / পার্ট-টাইম",
    "উপহার / রেমিট্যান্স",
    "বিনিয়োগ ও লভ্যাংশ",
    "অন্যান্য / কাস্টম..."
)

val DefaultExpenseCategories = listOf(
    "খাবার ও বাজার",
    "বাসা ভাড়া",
    "পরিবহন ও যাতায়াত",
    "চিকিৎসা ও ওষুধ",
    "কেনাকাটা ও পোশাক",
    "শিক্ষা খরচ",
    "ইউটিলিটি বিল",
    "বিনোদন ও ক্যাফে",
    "ব্যবসা খরচ",
    "অন্যান্য / কাস্টম..."
)

val DefaultCategories = listOf(
    "খাবার ও বাজার",
    "বেতন / স্যালারি",
    "ব্যবসা / মুনাফা",
    "বাসা ভাড়া",
    "পরিবহন ও যাতায়াত",
    "চিকিৎসা ও ওষুধ",
    "কেনাকাটা ও পোশাক",
    "শিক্ষা খরচ",
    "ইউটিলিটি বিল",
    "ফ্রিল্যান্সিং / পার্ট-টাইম",
    "উপহার / রেমিট্যান্স",
    "বিনোদন ও ক্যাফে",
    "অন্যান্য"
)

val DefaultPaymentMethods = listOf("ক্যাশ", "বিকাশ", "নগদ", "রকেট", "ব্যাংক", "কার্ড")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    viewModel: MoneyManagerViewModel,
    transactions: List<TransactionEntity>,
    onAddTransactionClick: () -> Unit,
    onOpenCalendar: () -> Unit = {}
) {
    val strings = com.example.util.LocalAppStrings.current
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf("ALL") } // "ALL", "INCOME", "EXPENSE"
    var selectedTimeFilter by remember { mutableStateOf("ALL") } // "ALL", "TODAY", "WEEK", "MONTH"
    var selectedPaymentFilter by remember { mutableStateOf<String?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }

    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var deletingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var showVoiceDialog by remember { mutableStateOf(false) }

    // CSV Import State
    var pendingImportResult by remember { mutableStateOf<CsvImportResult?>(null) }
    var isImporting by remember { mutableStateOf(false) }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val userMobile = viewModel.userMobileFlow.value.ifEmpty { viewModel.currentMobile }
            val result = ExportHelper.importTransactionsFromCsv(context, uri, userMobile)
            if (result.success) {
                pendingImportResult = result
            } else {
                Toast.makeText(
                    context,
                    result.errorMessage ?: "CSV ফাইল ইম্পোর্ট করতে ব্যর্থ হয়েছে",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    // Date range boundaries for time filter
    val (startOfToday, startOfWeek, startOfMonth) = remember {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val today = cal.timeInMillis

        val calWeek = Calendar.getInstance()
        calWeek.set(Calendar.DAY_OF_WEEK, calWeek.firstDayOfWeek)
        calWeek.set(Calendar.HOUR_OF_DAY, 0)
        calWeek.set(Calendar.MINUTE, 0)
        calWeek.set(Calendar.SECOND, 0)
        calWeek.set(Calendar.MILLISECOND, 0)
        val week = calWeek.timeInMillis

        val calMonth = Calendar.getInstance()
        calMonth.set(Calendar.DAY_OF_MONTH, 1)
        calMonth.set(Calendar.HOUR_OF_DAY, 0)
        calMonth.set(Calendar.MINUTE, 0)
        calMonth.set(Calendar.SECOND, 0)
        calMonth.set(Calendar.MILLISECOND, 0)
        val month = calMonth.timeInMillis

        Triple(today, week, month)
    }

    val filteredList = remember(
        transactions,
        searchQuery,
        selectedTypeFilter,
        selectedTimeFilter,
        selectedPaymentFilter,
        selectedCategoryFilter
    ) {
        val queryClean = ExportHelper.convertBengaliDigits(searchQuery.trim().lowercase())
        transactions.filter { t ->
            val matchesType = when (selectedTypeFilter) {
                "INCOME" -> t.type == "INCOME"
                "EXPENSE" -> t.type == "EXPENSE"
                else -> true
            }

            val matchesTime = when (selectedTimeFilter) {
                "TODAY" -> t.date >= startOfToday
                "WEEK" -> t.date >= startOfWeek
                "MONTH" -> t.date >= startOfMonth
                else -> true
            }

            val matchesPayment = selectedPaymentFilter == null ||
                    t.paymentMethod.equals(selectedPaymentFilter, ignoreCase = true)

            val matchesCat = selectedCategoryFilter == null || t.category == selectedCategoryFilter

            val matchesSearch = queryClean.isBlank() || run {
                val catMatches = t.category.lowercase().contains(queryClean)
                val noteMatches = t.note.lowercase().contains(queryClean)
                val methodMatches = t.paymentMethod.lowercase().contains(queryClean)
                val amountMatches = t.amount.toString().contains(queryClean) ||
                        t.amount.toInt().toString().contains(queryClean)
                val dateMatches = dateFormat.format(Date(t.date)).lowercase().contains(queryClean)
                catMatches || noteMatches || methodMatches || amountMatches || dateMatches
            }

            matchesType && matchesTime && matchesPayment && matchesCat && matchesSearch
        }
    }

    val filteredIncome = remember(filteredList) {
        filteredList.filter { it.type == "INCOME" }.sumOf { it.amount }
    }
    val filteredExpense = remember(filteredList) {
        filteredList.filter { it.type == "EXPENSE" }.sumOf { it.amount }
    }

    val isAnyFilterActive = searchQuery.isNotBlank() ||
            selectedTypeFilter != "ALL" ||
            selectedTimeFilter != "ALL" ||
            selectedPaymentFilter != null ||
            selectedCategoryFilter != null

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddTransactionClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier
                    .padding(bottom = 70.dp)
                    .testTag("fab_add_transaction")
            ) {
                Icon(Icons.Default.Add, contentDescription = "নতুন লেনদেন যোগ করুন")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("transactions_screen")
        ) {
            // Search Bar & Calendar Button & Voice Input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchTransactionsPlaceholder) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = strings.search) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = strings.close)
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_transactions_input")
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = onOpenCalendar,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .testTag("btn_open_calendar")
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = strings.calendarTitle,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // CSV Export & Import Quick Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Export CSV Button
                FilledTonalButton(
                    onClick = {
                        if (filteredList.isEmpty()) {
                            Toast.makeText(context, "No transactions to export", Toast.LENGTH_SHORT).show()
                            return@FilledTonalButton
                        }
                        val file = ExportHelper.exportToExcelCsv(
                            context = context,
                            userMobile = viewModel.userMobileFlow.value,
                            transactions = filteredList
                        )
                        if (file != null) {
                            ExportHelper.shareFile(
                                context = context,
                                file = file,
                                mimeType = "text/csv",
                                title = "Money Manager BD — CSV Report"
                            )
                        } else {
                            Toast.makeText(context, "Export error", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_export_csv")
                ) {
                    Icon(
                        imageVector = Icons.Default.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.excelBackup, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }

                // Import CSV Button
                OutlinedButton(
                    onClick = {
                        csvPickerLauncher.launch("text/*")
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_import_csv")
                ) {
                    Icon(
                        imageVector = Icons.Default.FileUpload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.restoreBackup, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }

            // Type Filter Chips (All, Income, Expense)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTypeFilter == "ALL",
                    onClick = { selectedTypeFilter = "ALL" },
                    label = { Text("${strings.filterAll} (${transactions.size})") }
                )
                FilterChip(
                    selected = selectedTypeFilter == "INCOME",
                    onClick = { selectedTypeFilter = "INCOME" },
                    label = { Text(strings.filterIncome) },
                    leadingIcon = {
                        Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = IncomeGreen)
                    }
                )
                FilterChip(
                    selected = selectedTypeFilter == "EXPENSE",
                    onClick = { selectedTypeFilter = "EXPENSE" },
                    label = { Text(strings.filterExpense) },
                    leadingIcon = {
                        Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = ExpenseRed)
                    }
                )
            }

            // Time Period & Payment Method Filter Horizontal Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Time filters
                FilterChip(
                    selected = selectedTimeFilter == "ALL",
                    onClick = { selectedTimeFilter = "ALL" },
                    label = { Text("সব সময়") }
                )
                FilterChip(
                    selected = selectedTimeFilter == "TODAY",
                    onClick = { selectedTimeFilter = if (selectedTimeFilter == "TODAY") "ALL" else "TODAY" },
                    label = { Text("আজ") }
                )
                FilterChip(
                    selected = selectedTimeFilter == "WEEK",
                    onClick = { selectedTimeFilter = if (selectedTimeFilter == "WEEK") "ALL" else "WEEK" },
                    label = { Text("এই সপ্তাহ") }
                )
                FilterChip(
                    selected = selectedTimeFilter == "MONTH",
                    onClick = { selectedTimeFilter = if (selectedTimeFilter == "MONTH") "ALL" else "MONTH" },
                    label = { Text("এই মাস") }
                )

                // Divider dot
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                        .align(Alignment.CenterVertically)
                )

                // Payment Method filters
                DefaultPaymentMethods.forEach { method ->
                    val isSel = selectedPaymentFilter == method
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedPaymentFilter = if (isSel) null else method },
                        label = { Text(method) }
                    )
                }
            }

            // Category horizontal scroll chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SuggestionChip(
                    onClick = { selectedCategoryFilter = null },
                    label = { Text("সব ক্যাটাগরি") },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = if (selectedCategoryFilter == null)
                            MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    )
                )
                DefaultCategories.forEach { cat ->
                    val isSel = selectedCategoryFilter == cat
                    SuggestionChip(
                        onClick = { selectedCategoryFilter = if (isSel) null else cat },
                        label = { Text(cat) },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = if (isSel) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface
                        )
                    )
                }
            }

            // Active Search & Filter Summary Banner
            if (isAnyFilterActive) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ফলাফল: ${filteredList.size} টি লেনদেন পাওয়া গেছে",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "মোট আয়: ৳${filteredIncome.toInt()} | মোট ব্যয়: ৳${filteredExpense.toInt()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                        TextButton(
                            onClick = {
                                searchQuery = ""
                                selectedTypeFilter = "ALL"
                                selectedTimeFilter = "ALL"
                                selectedPaymentFilter = null
                                selectedCategoryFilter = null
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("রিসেট", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Transactions List
            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (isAnyFilterActive) "অনুসন্ধানের শর্ত অনুযায়ী কোনো লেনদেন মেলেনি" else "কোনো লেনদেন পাওয়া যায়নি",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        if (isAnyFilterActive) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = {
                                searchQuery = ""
                                selectedTypeFilter = "ALL"
                                selectedTimeFilter = "ALL"
                                selectedPaymentFilter = null
                                selectedCategoryFilter = null
                            }) {
                                Text("সব ফিল্টার সাফ করুন")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 90.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredList, key = { it.id }) { t ->
                        val isIncome = t.type == "INCOME"
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingTransaction = t }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isIncome) IncomeGreen.copy(alpha = 0.15f)
                                            else ExpenseRed.copy(alpha = 0.15f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isIncome) Icons.Default.NorthEast else Icons.Default.SouthWest,
                                        contentDescription = null,
                                        tint = if (isIncome) IncomeGreen else ExpenseRed,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = t.category,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    if (t.note.isNotBlank()) {
                                        Text(
                                            text = t.note,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = dateFormat.format(Date(t.date)),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 11.sp
                                            )
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = t.paymentMethod,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontSize = 10.sp
                                                ),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    val sign = if (isIncome) "+" else "-"
                                    Text(
                                        text = "$sign৳${String.format(Locale.US, "%,d", t.amount.toInt())}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = if (isIncome) IncomeGreen else ExpenseRed
                                        )
                                    )
                                    IconButton(
                                        onClick = { deletingTransaction = t },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "মুছুন",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // CSV Import Confirmation Dialog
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
                    text = "CSV থেকে লেনদেন ইম্পোর্ট",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "ফাইল থেকে সফলভাবে ${result.count}টি লেনদেন পাওয়া গেছে।",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "আপনি কি এই লেনদেনগুলো আপনার বর্তমান অ্যাকাউন্টে সংরক্ষণ করতে চান?",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "প্রথম কয়েকটি নমুনা:",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    result.transactions.take(3).forEach { t ->
                        val isInc = t.type == "INCOME"
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${t.category} (${t.paymentMethod})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
                                    )
                                    if (t.note.isNotBlank()) {
                                        Text(
                                            text = t.note,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Text(
                                    text = "${if (isInc) "+" else "-"}৳${t.amount.toInt()}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (isInc) IncomeGreen else ExpenseRed
                                    )
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isImporting = true
                        viewModel.importTransactions(result.transactions) { count ->
                            isImporting = false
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

    // Voice Input Dialog in Transactions Screen
    if (showVoiceDialog) {
        VoiceInputDialog(
            onDismiss = { showVoiceDialog = false },
            onResult = { parsed ->
                showVoiceDialog = false
                val amt = parsed.amount ?: 0.0
                editingTransaction = TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userMobile = "",
                    type = parsed.type,
                    amount = amt,
                    category = if (parsed.category.isNotBlank()) parsed.category else DefaultCategories[0],
                    paymentMethod = if (parsed.paymentMethod.isNotBlank()) parsed.paymentMethod else DefaultPaymentMethods[0],
                    date = System.currentTimeMillis(),
                    note = parsed.note
                )
            }
        )
    }

    // Edit / Pre-fill Transaction Dialog
    editingTransaction?.let { tx ->
        AddEditTransactionDialog(
            initialTransaction = tx,
            onDismiss = { editingTransaction = null },
            onConfirm = { updated ->
                val exists = transactions.any { it.id == updated.id }
                if (exists) {
                    viewModel.updateTransaction(updated)
                } else {
                    viewModel.addTransaction(
                        type = updated.type,
                        amount = updated.amount,
                        category = updated.category,
                        paymentMethod = updated.paymentMethod,
                        date = updated.date,
                        note = updated.note
                    )
                }
                editingTransaction = null
            }
        )
    }

    // Delete confirmation dialog
    deletingTransaction?.let { tx ->
        AlertDialog(
            onDismissRequest = { deletingTransaction = null },
            title = { Text("লেনদেন মুছে ফেলতে চান?") },
            text = { Text("আপনি কি নিশ্চিত যে '${tx.category}' খাতের ৳${tx.amount.toInt()} লেনদেনটি মুছে ফেলতে চান?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTransaction(tx)
                        deletingTransaction = null
                    }
                ) {
                    Text("মুছে ফেলুন", color = ExpenseRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTransaction = null }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
fun AddEditTransactionDialog(
    initialTransaction: TransactionEntity? = null,
    defaultType: String = "EXPENSE",
    onDismiss: () -> Unit,
    onConfirm: (TransactionEntity) -> Unit
) {
    var type by remember { mutableStateOf(initialTransaction?.type ?: defaultType) }
    var amountText by remember {
        mutableStateOf(
            initialTransaction?.amount?.let {
                if (it % 1 == 0.0) it.toInt().toString() else it.toString()
            } ?: ""
        )
    }

    val activeCategories = if (type == "INCOME") DefaultIncomeCategories else DefaultExpenseCategories

    var isCustom by remember {
        mutableStateOf(
            initialTransaction?.let { tx ->
                !activeCategories.contains(tx.category)
            } ?: false
        )
    }
    var customCategory by remember {
        mutableStateOf(
            if (isCustom) initialTransaction?.category ?: "" else ""
        )
    }
    var category by remember {
        mutableStateOf(
            if (isCustom) "অন্যান্য / কাস্টম..."
            else initialTransaction?.category ?: activeCategories[0]
        )
    }
    var categoryExpanded by remember { mutableStateOf(false) }

    var paymentMethod by remember { mutableStateOf(initialTransaction?.paymentMethod ?: DefaultPaymentMethods[0]) }
    var paymentExpanded by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(initialTransaction?.note ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialTransaction != null && initialTransaction.amount > 0)
                    "লেনদেন সম্পাদনা" else "নতুন লেনদেন যোগ",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Type Switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            type = "EXPENSE"
                            if (!DefaultExpenseCategories.contains(category) && !isCustom) {
                                category = DefaultExpenseCategories[0]
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "EXPENSE") ExpenseRed else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (type == "EXPENSE") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("ব্যয় (খরচ)")
                    }
                    Button(
                        onClick = {
                            type = "INCOME"
                            if (!DefaultIncomeCategories.contains(category) && !isCustom) {
                                category = DefaultIncomeCategories[0]
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (type == "INCOME") IncomeGreen else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (type == "INCOME") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("আয় (উপার্জন)")
                    }
                }

                // Amount
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text("টাকার পরিমাণ (৳)") },
                    placeholder = { Text("০.০০") },
                    leadingIcon = { Text("৳", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = { errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_amount_input")
                )

                // Category Dropdown with Full-Area Clickability
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = if (isCustom && customCategory.isNotBlank()) "কাস্টম: $customCategory" else category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (type == "INCOME") "আয়ের খাত / উৎস" else "ব্যয়ের খাত / ক্যাটাগরি") },
                        trailingIcon = {
                            IconButton(onClick = { categoryExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { categoryExpanded = true }
                    )
                    DropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        val currentList = if (type == "INCOME") DefaultIncomeCategories else DefaultExpenseCategories
                        currentList.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    isCustom = (cat == "অন্যান্য / কাস্টম...")
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                // Custom category field when 'অন্যান্য / কাস্টম...' is selected
                if (isCustom) {
                    OutlinedTextField(
                        value = customCategory,
                        onValueChange = { customCategory = it },
                        label = { Text("কাস্টম খাতের নাম লিখুন") },
                        placeholder = {
                            Text(if (type == "INCOME") "যেমন: বোনাস, টিউশনি, কমিশন" else "যেমন: গাড়ি মেরামত, উপহার, দান")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Payment Method Dropdown with Full-Area Clickability
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = paymentMethod,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("পেমেন্ট মাধ্যম / অ্যাকাউন্ট") },
                        trailingIcon = {
                            IconButton(onClick = { paymentExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { paymentExpanded = true }
                    )
                    DropdownMenu(
                        expanded = paymentExpanded,
                        onDismissRequest = { paymentExpanded = false }
                    ) {
                        DefaultPaymentMethods.forEach { method ->
                            DropdownMenuItem(
                                text = { Text(method) },
                                onClick = {
                                    paymentMethod = method
                                    paymentExpanded = false
                                }
                            )
                        }
                    }
                }

                // Note
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("বিবরণ / নোট (ঐচ্ছিক)") },
                    placeholder = {
                        Text(if (type == "INCOME") "যেমন: নভেম্বর মাসের বেতন" else "যেমন: সুপারশপ বাজার বা ঔষধ")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amountClean = ExportHelper.convertBengaliDigits(amountText)
                    val amount = amountClean.toDoubleOrNull()
                    if (amount == null || amount <= 0) {
                        errorMessage = "সঠিক টাকার পরিমাণ দিন"
                        return@Button
                    }
                    val finalCategory = if (isCustom) {
                        customCategory.trim().ifEmpty { if (type == "INCOME") "অন্যান্য আয়" else "অন্যান্য খরচ" }
                    } else {
                        category
                    }
                    val result = initialTransaction?.copy(
                        type = type,
                        amount = amount,
                        category = finalCategory,
                        paymentMethod = paymentMethod,
                        note = note
                    ) ?: TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        userMobile = "",
                        type = type,
                        amount = amount,
                        category = finalCategory,
                        paymentMethod = paymentMethod,
                        date = System.currentTimeMillis(),
                        note = note
                    )
                    onConfirm(result)
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("dialog_save_button")
            ) {
                Text("সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}
