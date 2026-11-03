package com.example.ui.screens.wallets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.entity.WalletEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.MoneyManagerViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletsScreen(
    viewModel: MoneyManagerViewModel,
    wallets: List<WalletEntity>,
    onBack: () -> Unit
) {
    var showTransferDialog by remember { mutableStateOf(false) }
    var editingWallet by remember { mutableStateOf<WalletEntity?>(null) }

    val totalWalletBalance = wallets.sumOf { it.balance }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ওয়ালেট ও অ্যাকাউন্ট", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "ফিরে যান")
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { showTransferDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ট্রান্সফার", fontSize = 12.sp)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("wallets_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Total Wallet Net Worth
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "সকল ওয়ালেটের মোট ব্যালেন্স",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "৳${String.format(Locale.US, "%,d", totalWalletBalance.toInt())}",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "ক্যাশ, বিকাশ, নগদ ও ব্যাংকের মোট পুঞ্জীভূত হিসাব",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }

            item {
                Text(
                    text = "ব্যক্তিগত অ্যাকাউন্ট সমূহ (${wallets.size} টি)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )
            }

            // Wallet Items
            items(wallets, key = { it.id }) { wallet ->
                val icon = when (wallet.iconType) {
                    "BKASH" -> Icons.Default.PhoneIphone
                    "NAGAD" -> Icons.Default.SendToMobile
                    "BANK" -> Icons.Default.AccountBalance
                    "ROCKET" -> Icons.Default.FlashOn
                    else -> Icons.Default.Payments
                }
                val iconColor = Color(wallet.colorHex)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingWallet = wallet }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(iconColor.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = wallet.name,
                                tint = iconColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = wallet.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "ক্লিক করে ব্যালেন্স আপডেট করুন",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "৳${String.format(Locale.US, "%,d", wallet.balance.toInt())}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (wallet.balance >= 0) IncomeGreen else ExpenseRed
                                )
                            )
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "এডিট",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Transfer Dialog
    if (showTransferDialog && wallets.size >= 2) {
        WalletTransferDialog(
            wallets = wallets,
            onDismiss = { showTransferDialog = false },
            onConfirm = { from, to, amount, note ->
                viewModel.transferBetweenWallets(from, to, amount, note)
                showTransferDialog = false
            }
        )
    }

    // Edit Wallet Balance Dialog
    editingWallet?.let { wallet ->
        EditWalletBalanceDialog(
            wallet = wallet,
            onDismiss = { editingWallet = null },
            onConfirm = { newBal ->
                viewModel.updateWalletBalance(wallet, newBal)
                editingWallet = null
            }
        )
    }
}

@Composable
fun WalletTransferDialog(
    wallets: List<WalletEntity>,
    onDismiss: () -> Unit,
    onConfirm: (from: WalletEntity, to: WalletEntity, amount: Double, note: String) -> Unit
) {
    var fromIndex by remember { mutableStateOf(0) }
    var toIndex by remember { mutableStateOf(if (wallets.size > 1) 1 else 0) }
    var fromExpanded by remember { mutableStateOf(false) }
    var toExpanded by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ওয়ালেট থেকে টাকা স্থানান্তর", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!errorMsg.isNullOrEmpty()) {
                    Text(text = errorMsg ?: "", color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
                }

                // From Wallet
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = "উৎস: ${wallets[fromIndex].name} (৳${wallets[fromIndex].balance.toInt()})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("যে অ্যাকাউন্ট থেকে কাটবে") },
                        trailingIcon = {
                            IconButton(onClick = { fromExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(
                        expanded = fromExpanded,
                        onDismissRequest = { fromExpanded = false }
                    ) {
                        wallets.forEachIndexed { idx, w ->
                            DropdownMenuItem(
                                text = { Text("${w.name} (ব্যালেন্স: ৳${w.balance.toInt()})") },
                                onClick = {
                                    fromIndex = idx
                                    fromExpanded = false
                                }
                            )
                        }
                    }
                }

                // To Wallet
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = "গন্তব্য: ${wallets[toIndex].name} (৳${wallets[toIndex].balance.toInt()})",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("যে অ্যাকাউন্টে জমা হবে") },
                        trailingIcon = {
                            IconButton(onClick = { toExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(
                        expanded = toExpanded,
                        onDismissRequest = { toExpanded = false }
                    ) {
                        wallets.forEachIndexed { idx, w ->
                            DropdownMenuItem(
                                text = { Text("${w.name} (ব্যালেন্স: ৳${w.balance.toInt()})") },
                                onClick = {
                                    toIndex = idx
                                    toExpanded = false
                                }
                            )
                        }
                    }
                }

                // Amount
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("স্থানান্তরের পরিমাণ") },
                    prefix = { Text("৳ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Note
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("নোট (ঐচ্ছিক)") },
                    placeholder = { Text("যেমন: ক্যাশ আউট বা জমা") },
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
                        errorMsg = "সঠিক টাকার পরিমাণ দিন"
                        return@Button
                    }
                    if (fromIndex == toIndex) {
                        errorMsg = "উৎস এবং গন্তব্য অ্যাকাউন্ট ভিন্ন হতে হবে"
                        return@Button
                    }
                    onConfirm(wallets[fromIndex], wallets[toIndex], amount, note)
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("স্থানান্তর নিশ্চিত করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
fun EditWalletBalanceDialog(
    wallet: WalletEntity,
    onDismiss: () -> Unit,
    onConfirm: (newBalance: Double) -> Unit
) {
    var balanceText by remember { mutableStateOf(wallet.balance.toInt().toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${wallet.name} ব্যালেন্স আপডেট", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "আপনার বর্তমান আসল টাকার পরিমাণের সাথে মিলিয়ে ব্যালেন্স সংশোধন করুন।",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )

                if (!errorMsg.isNullOrEmpty()) {
                    Text(text = errorMsg ?: "", color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
                }

                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text("বর্তমান আসল ব্যালেন্স") },
                    prefix = { Text("৳ ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bal = balanceText.toDoubleOrNull()
                    if (bal == null) {
                        errorMsg = "সঠিক সংখ্যা লিখুন"
                        return@Button
                    }
                    onConfirm(bal)
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("আপডেট করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
