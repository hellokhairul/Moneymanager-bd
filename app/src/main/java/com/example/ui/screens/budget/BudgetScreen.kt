package com.example.ui.screens.budget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entity.BudgetEntity
import com.example.ui.screens.transactions.DefaultCategories
import com.example.ui.theme.*
import com.example.ui.viewmodel.DashboardSummary
import com.example.ui.viewmodel.MoneyManagerViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    viewModel: MoneyManagerViewModel,
    budgets: List<BudgetEntity>,
    summary: DashboardSummary
) {
    val selectedMonth by viewModel.selectedMonth.collectAsState()
    var showSetDialog by remember { mutableStateOf(false) }
    var selectedCategoryForBudget by remember { mutableStateOf("TOTAL") }
    var currentBudgetVal by remember { mutableStateOf(0.0) }

    val monthFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
    val monthDisplayFormat = SimpleDateFormat("MMMM yyyy", Locale("bn", "BD"))

    val displayMonth = remember(selectedMonth) {
        try {
            val d = monthFormat.parse(selectedMonth) ?: Date()
            monthDisplayFormat.format(d)
        } catch (_: Exception) {
            selectedMonth
        }
    }

    val totalBudgetEntity = budgets.find { it.category == "TOTAL" }
    val totalBudget = totalBudgetEntity?.amount ?: 0.0
    val totalExpense = summary.monthlyExpense

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    selectedCategoryForBudget = "TOTAL"
                    currentBudgetVal = totalBudget
                    showSetDialog = true
                },
                icon = { Icon(Icons.Default.Tune, contentDescription = null) },
                text = { Text("বাজেট সেট করুন") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .padding(bottom = 70.dp)
                    .testTag("btn_set_budget")
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("budget_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 90.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Month Switcher Header
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val cal = Calendar.getInstance()
                                try { cal.time = monthFormat.parse(selectedMonth) ?: Date() } catch (_: Exception) {}
                                cal.add(Calendar.MONTH, -1)
                                viewModel.setSelectedMonth(monthFormat.format(cal.time))
                            }
                        ) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "পূর্ববর্তী মাস")
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "মাসিক বাজেট ও খরচ ট্র্যাকিং",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            Text(
                                text = displayMonth,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        IconButton(
                            onClick = {
                                val cal = Calendar.getInstance()
                                try { cal.time = monthFormat.parse(selectedMonth) ?: Date() } catch (_: Exception) {}
                                cal.add(Calendar.MONTH, 1)
                                viewModel.setSelectedMonth(monthFormat.format(cal.time))
                            }
                        ) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "পরবর্তী মাস")
                        }
                    }
                }
            }

            // Overall Monthly Budget Hero Card
            item {
                val percent = if (totalBudget > 0) ((totalExpense / totalBudget) * 100).toInt() else 0
                val isExceeded = totalBudget > 0 && totalExpense > totalBudget
                val isWarning = totalBudget > 0 && percent in 75..99

                val statusColor = when {
                    isExceeded -> ExpenseRed
                    isWarning -> WarningAmber
                    else -> IncomeGreen
                }

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isExceeded) Color(0xFFFFF1F2) else MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isExceeded) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "সতর্কতা",
                                        tint = ExpenseRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = "সর্বমোট মাসিক বাজেট",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }

                            TextButton(
                                onClick = {
                                    selectedCategoryForBudget = "TOTAL"
                                    currentBudgetVal = totalBudget
                                    showSetDialog = true
                                }
                            ) {
                                Text(if (totalBudget > 0) "এডিট" else "নির্ধারণ করুন")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (totalBudget <= 0) {
                            Text(
                                text = "এই মাসের জন্য কোনো সার্বিক বাজেট নির্ধারণ করা নেই। নিচের বোতামে চাপ দিয়ে বাজেট সেট করুন।",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "মোট খরচ: ৳${totalExpense.toInt()} ($percent%)",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor
                                    )
                                )
                                Text(
                                    text = "বাজেট: ৳${totalBudget.toInt()}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            LinearProgressIndicator(
                                progress = { (totalExpense / totalBudget).toFloat().coerceIn(0f, 1f) },
                                color = statusColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            val remaining = (totalBudget - totalExpense).toInt()
                            val statusText = when {
                                isExceeded -> "⚠️ বাজেট সীমা অতিক্রম করেছে! অতিরিক্ত খরচ হয়েছে ৳${-remaining}"
                                isWarning -> "⚡ সতর্ক সংকেত! বাজেটের ৭৫% এর বেশি খরচ হয়ে গেছে (অবশিষ্ট ৳$remaining)"
                                else -> "✅ নিরাপদ! অবশিষ্ট বাজেট আছে ৳$remaining"
                            }

                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusColor,
                                    fontSize = 12.sp
                                )
                            )
                        }
                    }
                }
            }

            // Category Budgets Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "খাত অনুযায়ী বাজেট ও খরচ",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            // Category Budget List Items
            val catBudgets = budgets.filter { it.category != "TOTAL" }
            val categoriesToShow = (catBudgets.map { it.category } + summary.categoryExpenses.keys).distinct()

            if (categoriesToShow.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "কোনো ক্যাটাগরির বাজেট বা খরচ এখনো নেই।",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            } else {
                items(categoriesToShow) { cat ->
                    val budgetItem = catBudgets.find { it.category == cat }
                    val catBudget = budgetItem?.amount ?: 0.0
                    val spent = summary.categoryExpenses[cat] ?: 0.0
                    val percent = if (catBudget > 0) ((spent / catBudget) * 100).toInt() else 0
                    val isCatExceeded = catBudget > 0 && spent > catBudget
                    val isCatWarning = catBudget > 0 && percent in 75..99

                    val barColor = when {
                        isCatExceeded -> ExpenseRed
                        isCatWarning -> WarningAmber
                        else -> IncomeGreen
                    }

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    if (isCatExceeded) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            color = ExpenseRed.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "সীমা অতিক্রম",
                                                color = ExpenseRed,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                ),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                TextButton(
                                    onClick = {
                                        selectedCategoryForBudget = cat
                                        currentBudgetVal = catBudget
                                        showSetDialog = true
                                    }
                                ) {
                                    Text(if (catBudget > 0) "৳${catBudget.toInt()} (এডিট)" else "বাজেট দিন", fontSize = 12.sp)
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "খরচ: ৳${spent.toInt()}" + if (catBudget > 0) " ($percent%)" else "",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (catBudget > 0) barColor else MaterialTheme.colorScheme.onSurface
                                    )
                                )
                                if (catBudget > 0) {
                                    Text(
                                        text = "বাজেট: ৳${catBudget.toInt()}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }

                            if (catBudget > 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (spent / catBudget).toFloat().coerceIn(0f, 1f) },
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Set Budget Dialog
    if (showSetDialog) {
        SetBudgetDialog(
            initialCategory = selectedCategoryForBudget,
            initialAmount = currentBudgetVal,
            onDismiss = { showSetDialog = false },
            onConfirm = { category, amount ->
                viewModel.setBudget(category, amount)
                showSetDialog = false
            }
        )
    }
}

@Composable
fun SetBudgetDialog(
    initialCategory: String,
    initialAmount: Double,
    onDismiss: () -> Unit,
    onConfirm: (category: String, amount: Double) -> Unit
) {
    var category by remember { mutableStateOf(initialCategory) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var amountText by remember {
        mutableStateOf(if (initialAmount > 0) initialAmount.toInt().toString() else "")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val categoryOptions = listOf("TOTAL") + DefaultCategories

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (category == "TOTAL") "সার্বিক মাসিক বাজেট নির্ধারণ" else "খাত অনুযায়ী বাজেট নির্ধারণ",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!errorMsg.isNullOrEmpty()) {
                    Text(text = errorMsg ?: "", color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
                }

                // Category selector
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = if (category == "TOTAL") "সার্বিক মাসিক বাজেট (সব মিলিয়ে)" else category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("বাজেট খাত") },
                        trailingIcon = {
                            IconButton(onClick = { categoryExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "dropdown")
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
                        categoryOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(if (opt == "TOTAL") "সার্বিক মাসিক বাজেট (সব মিলিয়ে)" else opt) },
                                onClick = {
                                    category = opt
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("বাজেটের পরিমাণ") },
                    placeholder = { Text("0") },
                    prefix = { Text("৳ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "বাজেটের ৭৫% এবং ১০০% অতিক্রম করলে স্বয়ংক্রিয় সতর্কবার্তা পাবেন।",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (amt == null || amt <= 0) {
                        errorMsg = "সঠিক বাজেটের পরিমাণ দিন"
                        return@Button
                    }
                    onConfirm(category, amt)
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("নির্ধারণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
