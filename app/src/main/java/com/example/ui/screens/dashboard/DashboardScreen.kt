package com.example.ui.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entity.TransactionEntity
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.DashboardSummary
import com.example.ui.viewmodel.MoneyManagerViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: MoneyManagerViewModel,
    summary: DashboardSummary,
    recentTransactions: List<TransactionEntity>,
    onAddIncomeClick: () -> Unit,
    onAddExpenseClick: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onNavigateToDenaPaona: () -> Unit,
    onNavigateToSavings: () -> Unit,
    onNavigateToBudget: () -> Unit,
    onNavigateToWallets: () -> Unit = {},
    onNavigateToRecurring: () -> Unit = {},
    onNavigateToCalendar: () -> Unit = {},
    onTransactionClick: (TransactionEntity) -> Unit
) {
    val strings = com.example.util.LocalAppStrings.current
    val selectedMonth by viewModel.selectedMonth.collectAsState()
    val budgetAlert by viewModel.budgetExceededAlert.collectAsState()

    val monthFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
    val monthDisplayFormat = SimpleDateFormat("MMMM yyyy", if (strings.langCode == "bn") Locale("bn", "BD") else Locale.US)
    val itemDateFormat = SimpleDateFormat("dd MMM, hh:mm a", if (strings.langCode == "bn") Locale("bn", "BD") else Locale.US)

    val displayMonthName = remember(selectedMonth, strings.langCode) {
        try {
            val date = monthFormat.parse(selectedMonth) ?: Date()
            monthDisplayFormat.format(date)
        } catch (_: Exception) {
            selectedMonth
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(bottom = 90.dp)
    ) {
        // Hero Balance Card
        item {
            HeroBalanceCard(
                balance = summary.totalBalance,
                currencySymbol = "৳",
                monthName = displayMonthName,
                onPreviousMonth = {
                    val cal = Calendar.getInstance()
                    try { cal.time = monthFormat.parse(selectedMonth) ?: Date() } catch (_: Exception) {}
                    cal.add(Calendar.MONTH, -1)
                    viewModel.setSelectedMonth(monthFormat.format(cal.time))
                },
                onNextMonth = {
                    val cal = Calendar.getInstance()
                    try { cal.time = monthFormat.parse(selectedMonth) ?: Date() } catch (_: Exception) {}
                    cal.add(Calendar.MONTH, 1)
                    viewModel.setSelectedMonth(monthFormat.format(cal.time))
                }
            )
        }

        // Live Budget Warning Banner if exceeded
        if (!budgetAlert.isNullOrEmpty()) {
            item {
                Surface(
                    color = Color(0xFFFEE2E2),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "সতর্কতা",
                            tint = ExpenseRed,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = budgetAlert ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF991B1B)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.clearBudgetAlert() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "বন্ধ করুন",
                                tint = Color(0xFF991B1B)
                            )
                        }
                    }
                }
            }
        }

        // Primary Quick Action Buttons (Row 1)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionButton(
                    title = strings.addIncomeBtn,
                    icon = Icons.Default.AddCircle,
                    color = IncomeGreen,
                    modifier = Modifier.weight(1f),
                    onClick = onAddIncomeClick,
                    tag = "btn_add_income"
                )
                QuickActionButton(
                    title = strings.addExpenseBtn,
                    icon = Icons.Default.RemoveCircle,
                    color = ExpenseRed,
                    modifier = Modifier.weight(1f),
                    onClick = onAddExpenseClick,
                    tag = "btn_add_expense"
                )
                QuickActionButton(
                    title = strings.denaPaonaBtn,
                    icon = Icons.Default.Handshake,
                    color = WarningAmber,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToDenaPaona,
                    tag = "btn_dena_paona"
                )
                QuickActionButton(
                    title = strings.savingsBtn,
                    icon = Icons.Default.Savings,
                    color = PurpleSavings,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToSavings,
                    tag = "btn_savings"
                )
            }
        }

        // Secondary Quick Action Buttons (Row 2: Wallets, Recurring, Calendar, Budget)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionButton(
                    title = strings.walletsBtn,
                    icon = Icons.Default.AccountBalanceWallet,
                    color = Color(0xFF0284C7),
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToWallets,
                    tag = "btn_wallets"
                )
                QuickActionButton(
                    title = strings.recurringBtn,
                    icon = Icons.Default.Autorenew,
                    color = Color(0xFF8B5CF6),
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToRecurring,
                    tag = "btn_recurring"
                )
                QuickActionButton(
                    title = strings.calendarBtn,
                    icon = Icons.Default.CalendarMonth,
                    color = Color(0xFF0D9488),
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToCalendar,
                    tag = "btn_calendar"
                )
                QuickActionButton(
                    title = strings.budgetBtn,
                    icon = Icons.Default.PieChart,
                    color = Color(0xFFEA580C),
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToBudget,
                    tag = "btn_budget"
                )
            }
        }

        // Stat Cards Grid
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    title = strings.monthlyIncome,
                    amount = summary.monthlyIncome,
                    icon = Icons.Default.TrendingUp,
                    iconColor = IncomeGreen,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = IncomeGreen,
                    onClick = onNavigateToTransactions
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    title = strings.monthlyExpense,
                    amount = summary.monthlyExpense,
                    icon = Icons.Default.TrendingDown,
                    iconColor = ExpenseRed,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = ExpenseRed,
                    onClick = onNavigateToTransactions
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    title = strings.monthlySavings,
                    amount = summary.monthlySavings,
                    icon = Icons.Default.Savings,
                    iconColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = if (summary.monthlySavings >= 0) IncomeGreen else ExpenseRed
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    title = strings.totalDebtPayable,
                    amount = summary.totalDena,
                    icon = Icons.Default.MoneyOff,
                    iconColor = WarningAmber,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = ExpenseRed,
                    onClick = onNavigateToDenaPaona
                )
            }
        }

        // Monthly Budget Progress
        item {
            MonthlyBudgetProgressCard(
                totalBudget = summary.totalMonthlyBudget,
                totalSpent = summary.monthlyExpense,
                currencySymbol = "৳",
                onSetBudgetClick = onNavigateToBudget
            )
        }

        // 7-day trend chart
        item {
            WeeklyExpenseTrendBarChart(
                dailyExpenses = summary.dailyExpenses,
                currencySymbol = "৳"
            )
        }

        // Category Donut Chart
        item {
            CategoryExpenseDonutChart(
                categoryExpenses = summary.categoryExpenses,
                currencySymbol = "৳"
            )
        }

        // Recent Transactions Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.recentTransactions,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                )
                TextButton(onClick = onNavigateToTransactions) {
                    Text(text = strings.viewAll, fontSize = 13.sp)
                }
            }
        }

        // Recent Transactions Items
        if (recentTransactions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.noTransactionsFound,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        } else {
            items(recentTransactions.take(6), key = { it.id }) { t ->
                val isIncome = t.type == "INCOME"
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { onTransactionClick(t) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isIncome) IncomeGreen.copy(alpha = 0.15f)
                                    else ExpenseRed.copy(alpha = 0.15f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isIncome) Icons.Default.NorthEast else Icons.Default.SouthWest,
                                contentDescription = if (isIncome) "আয়" else "ব্যয়",
                                tint = if (isIncome) IncomeGreen else ExpenseRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = t.category,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = itemDateFormat.format(Date(t.date)),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "• ${t.paymentMethod}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.primary,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }

                        val sign = if (isIncome) "+" else "-"
                        Text(
                            text = "$sign৳${String.format(Locale.US, "%,d", t.amount.toInt())}",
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

@Composable
fun QuickActionButton(
    title: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    tag: String
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = color,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp
                ),
                maxLines = 1
            )
        }
    }
}
