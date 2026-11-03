package com.example.ui.screens.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entity.TransactionEntity
import com.example.ui.components.VoiceInputDialog
import com.example.ui.theme.*
import com.example.ui.viewmodel.MoneyManagerViewModel
import com.example.util.ParsedVoiceExpense
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

val DefaultCategories = listOf(
    "খাবার ও বাজার",
    "বেতন",
    "বাসা ভাড়া",
    "পরিবহন",
    "চিকিৎসা",
    "কেনাকাটা",
    "শিক্ষা",
    "ইউটিলিটি বিল",
    "ব্যবসা",
    "উপহার",
    "বিনোদন",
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
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf("ALL") } // "ALL", "INCOME", "EXPENSE"
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var deletingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var showVoiceDialog by remember { mutableStateOf(false) }

    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    val filteredList = remember(transactions, searchQuery, selectedTypeFilter, selectedCategoryFilter) {
        transactions.filter { t ->
            val matchesType = when (selectedTypeFilter) {
                "INCOME" -> t.type == "INCOME"
                "EXPENSE" -> t.type == "EXPENSE"
                else -> true
            }
            val matchesCat = selectedCategoryFilter == null || t.category == selectedCategoryFilter
            val matchesSearch = searchQuery.isBlank() ||
                    t.category.contains(searchQuery, ignoreCase = true) ||
                    t.note.contains(searchQuery, ignoreCase = true) ||
                    t.paymentMethod.contains(searchQuery, ignoreCase = true) ||
                    t.amount.toString().contains(searchQuery)
            matchesType && matchesCat && matchesSearch
        }
    }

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
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("খাত, নোট বা পেমেন্ট খুঁজুন...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "সার্চ") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "মুছুন")
                            }
                        } else {
                            IconButton(
                                onClick = { showVoiceDialog = true },
                                modifier = Modifier.testTag("btn_voice_input_search")
                            ) {
                                Icon(
                                    Icons.Default.Mic,
                                    contentDescription = "ভয়েস ইনপুট",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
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
                        contentDescription = "ক্যালেন্ডার ভিউ",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Filter Chips (All, Income, Expense)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTypeFilter == "ALL",
                    onClick = { selectedTypeFilter = "ALL" },
                    label = { Text("সকল (${transactions.size})") }
                )
                FilterChip(
                    selected = selectedTypeFilter == "INCOME",
                    onClick = { selectedTypeFilter = "INCOME" },
                    label = { Text("আয়") },
                    leadingIcon = {
                        Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = IncomeGreen)
                    }
                )
                FilterChip(
                    selected = selectedTypeFilter == "EXPENSE",
                    onClick = { selectedTypeFilter = "EXPENSE" },
                    label = { Text("ব্যয়") },
                    leadingIcon = {
                        Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = ExpenseRed)
                    }
                )
            }

            // Category horizontal scroll chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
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
                            text = "কোনো লেনদেন পাওয়া যায়নি",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 90.dp),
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
    var amountText by remember { mutableStateOf(initialTransaction?.amount?.let { if (it % 1 == 0.0) it.toInt().toString() else it.toString() } ?: "") }
    var category by remember { mutableStateOf(initialTransaction?.category ?: DefaultCategories[0]) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var paymentMethod by remember { mutableStateOf(initialTransaction?.paymentMethod ?: DefaultPaymentMethods[0]) }
    var paymentExpanded by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(initialTransaction?.note ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showVoiceInDialog by remember { mutableStateOf(false) }

    if (showVoiceInDialog) {
        VoiceInputDialog(
            onDismiss = { showVoiceInDialog = false },
            onResult = { parsed ->
                showVoiceInDialog = false
                type = parsed.type
                if (parsed.amount != null && parsed.amount > 0) {
                    amountText = if (parsed.amount % 1.0 == 0.0) parsed.amount.toInt().toString() else parsed.amount.toString()
                }
                if (parsed.category.isNotBlank()) {
                    category = parsed.category
                }
                if (parsed.paymentMethod.isNotBlank()) {
                    paymentMethod = parsed.paymentMethod
                }
                if (parsed.note.isNotBlank()) {
                    note = parsed.note
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialTransaction != null && initialTransaction.amount > 0) "লেনদেন সম্পাদনা" else "নতুন লেনদেন যোগ করুন",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { showVoiceInDialog = true },
                    modifier = Modifier.testTag("btn_voice_input_in_dialog")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "ভয়েস ইনপুট",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Type Selector: Income vs Expense
                Row(modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { type = "EXPENSE" },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (type == "EXPENSE") ExpenseRed else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (type == "EXPENSE") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("ব্যয় (Expense)")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = { type = "INCOME" },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (type == "INCOME") IncomeGreen else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (type == "INCOME") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("আয় (Income)")
                    }
                }

                if (!errorMessage.isNullOrEmpty()) {
                    Text(
                        text = errorMessage ?: "",
                        color = ExpenseRed,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Amount Input
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("টাকার পরিমাণ") },
                    placeholder = { Text("0") },
                    prefix = { Text("৳ ", fontWeight = FontWeight.Bold) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_amount_input")
                )

                // Category Dropdown
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("ক্যাটাগরি / খাত") },
                        trailingIcon = {
                            IconButton(onClick = { categoryExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "dropdown")
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        DefaultCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                // Payment Method Dropdown
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = paymentMethod,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("পেমেন্ট মাধ্যম") },
                        trailingIcon = {
                            IconButton(onClick = { paymentExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "dropdown")
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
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
                    placeholder = { Text("যেমন: সুপারশপ বাজার বা বেতন") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || amount <= 0) {
                        errorMessage = "সঠিক টাকার পরিমাণ দিন"
                        return@Button
                    }
                    val result = initialTransaction?.copy(
                        type = type,
                        amount = amount,
                        category = category,
                        paymentMethod = paymentMethod,
                        note = note
                    ) ?: TransactionEntity(
                        id = java.util.UUID.randomUUID().toString(),
                        userMobile = "",
                        type = type,
                        amount = amount,
                        category = category,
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
