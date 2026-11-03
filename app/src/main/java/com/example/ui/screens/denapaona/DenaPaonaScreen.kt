package com.example.ui.screens.denapaona

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.example.data.entity.DenaPaonaEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.MoneyManagerViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DenaPaonaScreen(
    viewModel: MoneyManagerViewModel,
    items: List<DenaPaonaEntity>
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, DENA, PAONA, SETTLED
    var showAddDialog by remember { mutableStateOf(false) }
    var paymentDialogItem by remember { mutableStateOf<DenaPaonaEntity?>(null) }
    var deletingItem by remember { mutableStateOf<DenaPaonaEntity?>(null) }

    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    val totalDena = items.filter { it.type == "DENA" && !it.isSettled }
        .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) }
    val totalPaona = items.filter { it.type == "PAONA" && !it.isSettled }
        .sumOf { (it.totalAmount - it.paidAmount).coerceAtLeast(0.0) }

    val filteredList = remember(items, selectedFilter) {
        when (selectedFilter) {
            "DENA" -> items.filter { it.type == "DENA" && !it.isSettled }
            "PAONA" -> items.filter { it.type == "PAONA" && !it.isSettled }
            "SETTLED" -> items.filter { it.isSettled }
            else -> items.filter { !it.isSettled }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier
                    .padding(bottom = 70.dp)
                    .testTag("fab_add_dena_paona")
            ) {
                Icon(Icons.Default.Add, contentDescription = "নতুন দেনা/পাওনা যোগ করুন")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("dena_paona_screen")
        ) {
            // Summary Cards for Dena & Paona
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ExpenseRed.copy(alpha = 0.1f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "মোট দেনা (দেওয়া লাগবে)",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "৳${String.format(Locale.US, "%,d", totalDena.toInt())}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = ExpenseRed,
                                fontSize = 17.sp
                            )
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = IncomeGreen.copy(alpha = 0.1f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "মোট পাওনা (পাওয়া যাবে)",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "৳${String.format(Locale.US, "%,d", totalPaona.toInt())}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = IncomeGreen,
                                fontSize = 17.sp
                            )
                        )
                    }
                }
            }

            // Filter Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == "ALL",
                    onClick = { selectedFilter = "ALL" },
                    label = { Text("চলতি হিসাব") }
                )
                FilterChip(
                    selected = selectedFilter == "DENA",
                    onClick = { selectedFilter = "DENA" },
                    label = { Text("দেনা") }
                )
                FilterChip(
                    selected = selectedFilter == "PAONA",
                    onClick = { selectedFilter = "PAONA" },
                    label = { Text("পাওনা") }
                )
                FilterChip(
                    selected = selectedFilter == "SETTLED",
                    onClick = { selectedFilter = "SETTLED" },
                    label = { Text("পরিশোধিত") }
                )
            }

            // List
            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Handshake,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "কোনো দেনা বা পাওনার হিসাব নেই",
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredList, key = { it.id }) { item ->
                        val isDena = item.type == "DENA"
                        val remaining = (item.totalAmount - item.paidAmount).coerceAtLeast(0.0)

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            color = if (isDena) ExpenseRed.copy(alpha = 0.15f) else IncomeGreen.copy(alpha = 0.15f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = if (isDena) "দেনা (দেওয়া লাগবে)" else "পাওনা (পাওয়া যাবে)",
                                                color = if (isDena) ExpenseRed else IncomeGreen,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp
                                                ),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }

                                        if (item.isSettled) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = IncomeGreen,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "পরিশোধিত",
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = { deletingItem = item },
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

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.personName,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        if (item.phone.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clickable {
                                                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${item.phone}"))
                                                        context.startActivity(dialIntent)
                                                    }
                                                    .padding(vertical = 2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Phone,
                                                    contentDescription = "কল",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = item.phone,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontSize = 12.sp
                                                    )
                                                )
                                            }
                                        }
                                        if (item.note.isNotBlank()) {
                                            Text(
                                                text = item.note,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            )
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "বাকি: ৳${remaining.toInt()}",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDena) ExpenseRed else IncomeGreen
                                            )
                                        )
                                        Text(
                                            text = "মোট: ৳${item.totalAmount.toInt()} | জমা: ৳${item.paidAmount.toInt()}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 10.sp
                                            )
                                        )
                                    }
                                }

                                // Due Date
                                item.dueDate?.let { due ->
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "পরিশোধের শেষ তারিখ: ${dateFormat.format(Date(due))}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp
                                        )
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Action buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    if (!item.isSettled) {
                                        OutlinedButton(
                                            onClick = { paymentDialogItem = item },
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Payment,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (isDena) "টাকা পরিশোধ" else "টাকা আদায়", fontSize = 12.sp)
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))
                                    }

                                    FilledTonalButton(
                                        onClick = { viewModel.toggleDenaPaonaSettled(item) },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (item.isSettled) "পুনরায় চালু করুন" else "নিষ্পত্তি করুন",
                                            fontSize = 12.sp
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

    // Add Dena-Paona Dialog
    if (showAddDialog) {
        AddDenaPaonaDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { person, phone, type, amount, dueDate, note ->
                viewModel.addDenaPaona(person, phone, type, amount, dueDate, note)
                showAddDialog = false
            }
        )
    }

    // Payment Dialog
    paymentDialogItem?.let { item ->
        AddPaymentDialog(
            item = item,
            onDismiss = { paymentDialogItem = null },
            onConfirm = { paymentAmount ->
                viewModel.recordDenaPaonaPayment(item.id, paymentAmount)
                paymentDialogItem = null
            }
        )
    }

    // Delete confirmation
    deletingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            title = { Text("হিসাব মুছে ফেলতে চান?") },
            text = { Text("আপনি কি নিশ্চিত যে '${item.personName}'-এর হিসাবটি মুছে ফেলতে চান?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteDenaPaona(item)
                        deletingItem = null
                    }
                ) {
                    Text("মুছে ফেলুন", color = ExpenseRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
fun AddDenaPaonaDialog(
    onDismiss: () -> Unit,
    onConfirm: (person: String, phone: String, type: String, amount: Double, dueDate: Long?, note: String) -> Unit
) {
    var type by remember { mutableStateOf("DENA") }
    var personName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন দেনা/পাওনা যোগ করুন", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Type selector
                Row(modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { type = "DENA" },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (type == "DENA") ExpenseRed else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (type == "DENA") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("দেনা (দেওয়া লাগবে)")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = { type = "PAONA" },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (type == "PAONA") IncomeGreen else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (type == "PAONA") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("পাওনা (পাওয়া যাবে)")
                    }
                }

                if (!errorMsg.isNullOrEmpty()) {
                    Text(text = errorMsg ?: "", color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
                }

                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("ব্যক্তি বা প্রতিষ্ঠানের নাম") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("মোবাইল নম্বর (ঐচ্ছিক)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("টাকার পরিমাণ") },
                    prefix = { Text("৳ ", fontWeight = FontWeight.Bold) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("বিবরণ / নোট (ঐচ্ছিক)") },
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
                    if (personName.isBlank()) {
                        errorMsg = "ব্যক্তির নাম দিন"
                        return@Button
                    }
                    if (amount == null || amount <= 0) {
                        errorMsg = "সঠিক টাকার পরিমাণ দিন"
                        return@Button
                    }
                    onConfirm(personName, phone, type, amount, null, note)
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
fun AddPaymentDialog(
    item: DenaPaonaEntity,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double) -> Unit
) {
    val remaining = (item.totalAmount - item.paidAmount).coerceAtLeast(0.0)
    var amountText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (item.type == "DENA") "দেনা পরিশোধ" else "পাওনা আদায়",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ব্যক্তি: ${item.personName}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "মোট বাকি: ৳${remaining.toInt()}",
                    style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                )

                if (!errorMsg.isNullOrEmpty()) {
                    Text(text = errorMsg ?: "", color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("পরিশোধের পরিমাণ") },
                    placeholder = { Text("যেমন: ${remaining.toInt()}") },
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
                    val amt = amountText.toDoubleOrNull()
                    if (amt == null || amt <= 0) {
                        errorMsg = "সঠিক পরিমাণ লিখুন"
                        return@Button
                    }
                    onConfirm(amt)
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("জমা দিন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
