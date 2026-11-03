package com.example.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entity.TransactionEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.MoneyManagerViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarViewScreen(
    viewModel: MoneyManagerViewModel,
    transactions: List<TransactionEntity>,
    onAddTransactionForDate: (Long) -> Unit,
    onBack: () -> Unit
) {
    val selectedMonth by viewModel.selectedMonth.collectAsState()
    val monthFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
    val monthDisplayFormat = SimpleDateFormat("MMMM yyyy", Locale("bn", "BD"))
    val itemTimeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())

    val cal = remember(selectedMonth) {
        Calendar.getInstance().apply {
            try { time = monthFormat.parse(selectedMonth) ?: Date() } catch (_: Exception) {}
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }

    var selectedDayOfMonth by remember(selectedMonth) { mutableStateOf(Calendar.getInstance().get(Calendar.DAY_OF_MONTH)) }

    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    // Sunday = 1, Saturday = 7
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 for Sunday, 6 for Saturday

    // Group transactions by day of month
    val txByDay = remember(transactions, selectedMonth) {
        val map = mutableMapOf<Int, MutableList<TransactionEntity>>()
        val dayCal = Calendar.getInstance()
        transactions.forEach { t ->
            dayCal.timeInMillis = t.date
            val tMonth = monthFormat.format(dayCal.time)
            if (tMonth == selectedMonth) {
                val day = dayCal.get(Calendar.DAY_OF_MONTH)
                map.getOrPut(day) { mutableListOf() }.add(t)
            }
        }
        map
    }

    val selectedDayTransactions = txByDay[selectedDayOfMonth] ?: emptyList()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ক্যালেন্ডার ভিউ", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "ফিরে যান")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("calendar_screen")
        ) {
            // Month Switcher
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val c = Calendar.getInstance()
                            try { c.time = monthFormat.parse(selectedMonth) ?: Date() } catch (_: Exception) {}
                            c.add(Calendar.MONTH, -1)
                            viewModel.setSelectedMonth(monthFormat.format(c.time))
                        }
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "আগের মাস")
                    }

                    val displayMonthName = remember(selectedMonth) {
                        try {
                            val d = monthFormat.parse(selectedMonth) ?: Date()
                            monthDisplayFormat.format(d)
                        } catch (_: Exception) {
                            selectedMonth
                        }
                    }

                    Text(
                        text = displayMonthName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )

                    IconButton(
                        onClick = {
                            val c = Calendar.getInstance()
                            try { c.time = monthFormat.parse(selectedMonth) ?: Date() } catch (_: Exception) {}
                            c.add(Calendar.MONTH, 1)
                            viewModel.setSelectedMonth(monthFormat.format(c.time))
                        }
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "পরের মাস")
                    }
                }
            }

            // Calendar Grid Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    // Weekday headers (রবি, সোম, মঙ্গল, বুধ, বৃহস্পতি, শুক্র, শনি)
                    val weekdays = listOf("রবি", "সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র", "শনি")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        weekdays.forEach { dayName ->
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (dayName == "শুক্র") ExpenseRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                ),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Days grid
                    val totalSlots = firstDayOfWeek + daysInMonth
                    val rows = (totalSlots + 6) / 7

                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            for (c in 0 until 7) {
                                val slotIndex = r * 7 + c
                                val dayNum = slotIndex - firstDayOfWeek + 1
                                if (dayNum in 1..daysInMonth) {
                                    val isSelected = dayNum == selectedDayOfMonth
                                    val dayTxs = txByDay[dayNum] ?: emptyList()
                                    val hasIncome = dayTxs.any { it.type == "INCOME" }
                                    val hasExpense = dayTxs.any { it.type == "EXPENSE" }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                                else Color.Transparent
                                            )
                                            .border(
                                                width = if (isSelected) 1.5.dp else 0.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { selectedDayOfMonth = dayNum },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                    fontSize = 12.sp
                                                )
                                            )

                                            // Dots for Income & Expense
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier.padding(top = 2.dp)
                                            ) {
                                                if (hasIncome) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(IncomeGreen)
                                                    )
                                                }
                                                if (hasExpense) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(ExpenseRed)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Selected Day Header & Add button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$selectedDayOfMonth তারিখের হিসাব (${selectedDayTransactions.size} টি)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                TextButton(
                    onClick = {
                        val selectedCal = Calendar.getInstance().apply {
                            try { time = monthFormat.parse(selectedMonth) ?: Date() } catch (_: Exception) {}
                            set(Calendar.DAY_OF_MONTH, selectedDayOfMonth)
                        }
                        onAddTransactionForDate(selectedCal.timeInMillis)
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("এই তারিখে যোগ করুন", fontSize = 12.sp)
                }
            }

            // Transactions on Selected Day
            if (selectedDayTransactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "এই তারিখে কোনো আয় বা ব্যয়ের এন্ট্রি নেই",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(selectedDayTransactions, key = { it.id }) { t ->
                        val isIncome = t.type == "INCOME"
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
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
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = t.category,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "${itemTimeFormat.format(Date(t.date))} • ${t.paymentMethod}" + if (t.note.isNotBlank()) " • ${t.note}" else "",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp
                                        ),
                                        maxLines = 1
                                    )
                                }

                                val sign = if (isIncome) "+" else "-"
                                Text(
                                    text = "$sign৳${t.amount.toInt()}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (isIncome) IncomeGreen else ExpenseRed
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
