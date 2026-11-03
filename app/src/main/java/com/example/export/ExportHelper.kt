package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.entity.DenaPaonaEntity
import com.example.data.entity.SavingsEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.UserProfileEntity
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class CsvImportResult(
    val success: Boolean,
    val count: Int = 0,
    val transactions: List<TransactionEntity> = emptyList(),
    val errorMessage: String? = null
)

object ExportHelper {

    private val primaryDateFormat = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault())
    private val secondaryDateFormats = listOf(
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()),
        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()),
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()),
        SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()),
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()),
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    )
    private val fileDateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())

    /**
     * Convert Bengali numerals (০-৯) to Western Arabic numerals (0-9)
     */
    fun convertBengaliDigits(input: String): String {
        val bnDigits = "০১২৩৪৫৬৭৮৯"
        val enDigits = "0123456789"
        var result = input
        for (i in bnDigits.indices) {
            result = result.replace(bnDigits[i], enDigits[i])
        }
        return result
    }

    /**
     * Export transactions to Excel compatible CSV file with UTF-8 BOM
     */
    fun exportToExcelCsv(
        context: Context,
        userMobile: String,
        transactions: List<TransactionEntity>
    ): File? {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = "MoneyManagerBD_Transactions_${fileDateFormat.format(Date())}.csv"
            val file = File(exportDir, fileName)

            FileOutputStream(file).use { fos ->
                // Write UTF-8 BOM so Microsoft Excel correctly renders Bengali unicode characters
                fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))

                val writer = OutputStreamWriter(fos, Charsets.UTF_8).buffered()
                // CSV Header (Bilingual friendly)
                writer.write("তারিখ,প্রকার,ক্যাটাগরি,পরিমাণ (৳),পেমেন্ট মাধ্যম,নোট\n")

                transactions.forEach { t ->
                    val typeBn = if (t.type == "INCOME") "আয়" else "ব্যয়"
                    val formattedDate = primaryDateFormat.format(Date(t.date))
                    val cleanCategory = escapeCsvField(t.category)
                    val cleanMethod = escapeCsvField(t.paymentMethod)
                    val cleanNote = escapeCsvField(t.note)
                    writer.write("\"$formattedDate\",\"$typeBn\",$cleanCategory,${t.amount},$cleanMethod,$cleanNote\n")
                }
                writer.flush()
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Write transactions directly to a selected SAF Document Uri
     */
    fun exportToCsvUri(
        context: Context,
        uri: Uri,
        transactions: List<TransactionEntity>
    ): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { os ->
                // Write UTF-8 BOM
                os.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                val writer = OutputStreamWriter(os, Charsets.UTF_8).buffered()
                writer.write("তারিখ,প্রকার,ক্যাটাগরি,পরিমাণ (৳),পেমেন্ট মাধ্যম,নোট\n")

                transactions.forEach { t ->
                    val typeBn = if (t.type == "INCOME") "আয়" else "ব্যয়"
                    val formattedDate = primaryDateFormat.format(Date(t.date))
                    val cleanCategory = escapeCsvField(t.category)
                    val cleanMethod = escapeCsvField(t.paymentMethod)
                    val cleanNote = escapeCsvField(t.note)
                    writer.write("\"$formattedDate\",\"$typeBn\",$cleanCategory,${t.amount},$cleanMethod,$cleanNote\n")
                }
                writer.flush()
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun escapeCsvField(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    /**
     * Parse and import transactions from a CSV Uri
     */
    fun importTransactionsFromCsv(
        context: Context,
        uri: Uri,
        userMobile: String
    ): CsvImportResult {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return CsvImportResult(false, errorMessage = "ফাইলটি ওপেন করা যায়নি")

            val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
            val lines = mutableListOf<String>()

            // Read all lines, stripping UTF-8 BOM if present on first line
            var firstLine = true
            var line: String? = reader.readLine()
            while (line != null) {
                var cleaned = line
                if (firstLine) {
                    if (cleaned.startsWith("\uFEFF")) {
                        cleaned = cleaned.substring(1)
                    }
                    firstLine = false
                }
                if (cleaned.isNotBlank()) {
                    lines.add(cleaned)
                }
                line = reader.readLine()
            }
            reader.close()

            if (lines.isEmpty()) {
                return CsvImportResult(false, errorMessage = "সিএসভি ফাইলটি খালি")
            }

            // Parse header line to determine column mappings
            val headerCells = parseCsvRow(lines.first())
            var dateIdx = -1
            var typeIdx = -1
            var categoryIdx = -1
            var amountIdx = -1
            var methodIdx = -1
            var noteIdx = -1

            headerCells.forEachIndexed { index, rawHeader ->
                val h = rawHeader.trim().lowercase()
                when {
                    h.contains("তারিখ") || h.contains("date") || h.contains("time") -> dateIdx = index
                    h.contains("প্রকার") || h.contains("type") || h.contains("ধরণ") -> typeIdx = index
                    h.contains("ক্যাটাগরি") || h.contains("category") || h.contains("খাত") -> categoryIdx = index
                    h.contains("পরিমাণ") || h.contains("amount") || h.contains("টাকা") -> amountIdx = index
                    h.contains("পেমেন্ট") || h.contains("মাধ্যম") || h.contains("payment") || h.contains("method") || h.contains("wallet") -> methodIdx = index
                    h.contains("নোট") || h.contains("note") || h.contains("বিবরণ") || h.contains("description") -> noteIdx = index
                }
            }

            // Fallback column positions if header didn't match keywords
            val startIndex = if (dateIdx != -1 || amountIdx != -1) {
                if (dateIdx == -1) dateIdx = 0
                if (typeIdx == -1) typeIdx = 1
                if (categoryIdx == -1) categoryIdx = 2
                if (amountIdx == -1) amountIdx = 3
                if (methodIdx == -1) methodIdx = 4
                if (noteIdx == -1) noteIdx = 5
                1 // Skip header row
            } else {
                dateIdx = 0
                typeIdx = 1
                categoryIdx = 2
                amountIdx = 3
                methodIdx = 4
                noteIdx = 5
                0 // First row might be data
            }

            val parsedTransactions = mutableListOf<TransactionEntity>()

            for (i in startIndex until lines.size) {
                val rowCells = parseCsvRow(lines[i])
                if (rowCells.isEmpty() || rowCells.all { it.isBlank() }) continue

                // 1. Amount
                val rawAmount = if (amountIdx in rowCells.indices) rowCells[amountIdx] else ""
                val amountClean = convertBengaliDigits(rawAmount)
                    .replace("৳", "")
                    .replace("$", "")
                    .replace(",", "")
                    .trim()
                val amount = amountClean.toDoubleOrNull() ?: continue
                if (amount <= 0.0) continue

                // 2. Type
                val rawType = if (typeIdx in rowCells.indices) rowCells[typeIdx].trim() else ""
                val type = if (rawType.contains("আয়") || rawType.equals("INCOME", ignoreCase = true) || rawType.contains("credit", ignoreCase = true)) {
                    "INCOME"
                } else {
                    "EXPENSE"
                }

                // 3. Category
                val rawCategory = if (categoryIdx in rowCells.indices) rowCells[categoryIdx].trim() else ""
                val category = if (rawCategory.isNotBlank()) rawCategory else "অন্যান্য"

                // 4. Payment Method
                val rawMethod = if (methodIdx in rowCells.indices) rowCells[methodIdx].trim() else ""
                val method = if (rawMethod.isNotBlank()) rawMethod else "ক্যাশ"

                // 5. Note
                val note = if (noteIdx in rowCells.indices) rowCells[noteIdx].trim() else ""

                // 6. Date
                val rawDate = if (dateIdx in rowCells.indices) convertBengaliDigits(rowCells[dateIdx].trim()) else ""
                val parsedTimestamp = parseDateToMillis(rawDate)

                parsedTransactions.add(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        userMobile = userMobile,
                        type = type,
                        amount = amount,
                        category = category,
                        paymentMethod = method,
                        date = parsedTimestamp,
                        note = note,
                        createdAt = System.currentTimeMillis(),
                        isSynced = false
                    )
                )
            }

            if (parsedTransactions.isEmpty()) {
                CsvImportResult(false, errorMessage = "সিএসভি ফাইল থেকে কোনো সঠিক লেনদেন পাওয়া যায়নি")
            } else {
                CsvImportResult(
                    success = true,
                    count = parsedTransactions.size,
                    transactions = parsedTransactions
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            CsvImportResult(false, errorMessage = "ফাইল পড়ার সময় ত্রুটি: ${e.localizedMessage}")
        }
    }

    private fun parseDateToMillis(rawDate: String): Long {
        if (rawDate.isBlank()) return System.currentTimeMillis()

        // Check if raw date is a timestamp
        rawDate.toLongOrNull()?.let {
            if (it > 1_000_000_000L) {
                return if (it < 100_000_000_000L) it * 1000L else it
            }
        }

        try {
            val date = primaryDateFormat.parse(rawDate)
            if (date != null) return date.time
        } catch (_: Exception) {}

        for (sdf in secondaryDateFormats) {
            try {
                val date = sdf.parse(rawDate)
                if (date != null) return date.time
            } catch (_: Exception) {}
        }

        return System.currentTimeMillis()
    }

    /**
     * Parses a single CSV row handling escaped quotes and commas inside quotation marks
     */
    private fun parseCsvRow(line: String): List<String> {
        val cells = mutableListOf<String>()
        val sb = java.lang.StringBuilder()
        var insideQuotes = false
        var i = 0

        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (insideQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        // Escaped quote: ""
                        sb.append('"')
                        i++ // Skip next quote
                    } else {
                        insideQuotes = !insideQuotes
                    }
                }
                c == ',' && !insideQuotes -> {
                    cells.add(sb.toString().trim())
                    sb.setLength(0)
                }
                else -> {
                    sb.append(c)
                }
            }
            i++
        }
        cells.add(sb.toString().trim())
        return cells
    }

    /**
     * Export transactions, dena-paona, and savings to a printable HTML report
     */
    fun exportToHtmlReport(
        context: Context,
        profile: UserProfileEntity?,
        transactions: List<TransactionEntity>,
        denaPaona: List<DenaPaonaEntity>,
        savings: List<SavingsEntity>
    ): File? {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = "MoneyManagerBD_Statement_${fileDateFormat.format(Date())}.html"
            val file = File(exportDir, fileName)

            val totalIncome = transactions.filter { it.type == "INCOME" }.sumOf { it.amount }
            val totalExpense = transactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }
            val netBalance = totalIncome - totalExpense

            val totalDena = denaPaona.filter { it.type == "DENA" && !it.isSettled }.sumOf { it.totalAmount - it.paidAmount }
            val totalPaona = denaPaona.filter { it.type == "PAONA" && !it.isSettled }.sumOf { it.totalAmount - it.paidAmount }
            val totalSavings = savings.sumOf { it.currentAmount }

            val htmlContent = buildString {
                append("""
                    <!DOCTYPE html>
                    <html lang="bn">
                    <head>
                        <meta charset="UTF-8">
                        <title>মানি ম্যানেজার বিডি — আর্থিক হিসাব বিবরণী</title>
                        <style>
                            body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; margin: 30px; color: #1e293b; background: #fff; }
                            .header { text-align: center; border-bottom: 2px solid #4f46e5; padding-bottom: 15px; margin-bottom: 20px; }
                            .header h1 { color: #4f46e5; margin: 0; font-size: 26px; }
                            .header p { color: #64748b; margin: 5px 0 0 0; }
                            .summary-grid { display: flex; gap: 15px; margin-bottom: 30px; }
                            .summary-card { flex: 1; padding: 15px; border-radius: 8px; background: #f8fafc; border: 1px solid #e2e8f0; }
                            .summary-card.income { border-left: 4px solid #10b981; }
                            .summary-card.expense { border-left: 4px solid #ef4444; }
                            .summary-card.balance { border-left: 4px solid #4f46e5; }
                            .card-label { font-size: 13px; color: #64748b; font-weight: 500; }
                            .card-val { font-size: 20px; font-weight: bold; margin-top: 5px; color: #0f172a; }
                            h2 { color: #334155; font-size: 18px; margin-top: 30px; margin-bottom: 10px; border-left: 4px solid #4f46e5; padding-left: 10px; }
                            table { width: 100%; border-collapse: collapse; margin-top: 10px; }
                            th, td { border: 1px solid #e2e8f0; padding: 10px; text-align: left; font-size: 13px; }
                            th { background: #f1f5f9; color: #475569; font-weight: 600; }
                            tr:nth-child(even) { background: #f8fafc; }
                            .badge-income { color: #10b981; font-weight: bold; }
                            .badge-expense { color: #ef4444; font-weight: bold; }
                            .footer { text-align: center; margin-top: 40px; color: #94a3b8; font-size: 12px; }
                        </style>
                    </head>
                    <body>
                        <div class="header">
                            <h1>৳ Money Manager BD</h1>
                            <p>আর্থিক হিসাব বিবরণী ও রিপোর্ট | গ্রাহক: ${profile?.name ?: "ইউজার"} (${profile?.mobile ?: ""})</p>
                            <p style="font-size: 12px;">তারিখ: ${primaryDateFormat.format(Date())}</p>
                        </div>
                        <div class="summary-grid">
                            <div class="summary-card income">
                                <div class="card-label">মোট আয়</div>
                                <div class="card-val">৳${totalIncome.toInt()}</div>
                            </div>
                            <div class="summary-card expense">
                                <div class="card-label">মোট ব্যয়</div>
                                <div class="card-val">৳${totalExpense.toInt()}</div>
                            </div>
                            <div class="summary-card balance">
                                <div class="card-label">বর্তমান মোট ব্যালেন্স</div>
                                <div class="card-val">৳${netBalance.toInt()}</div>
                            </div>
                        </div>
                        <div class="summary-grid">
                            <div class="summary-card">
                                <div class="card-label">মোট দেনা (পরিশোধ বাকি)</div>
                                <div class="card-val" style="color: #ef4444;">৳${totalDena.toInt()}</div>
                            </div>
                            <div class="summary-card">
                                <div class="card-label">মোট পাওনা (আদায় বাকি)</div>
                                <div class="card-val" style="color: #10b981;">৳${totalPaona.toInt()}</div>
                            </div>
                            <div class="summary-card">
                                <div class="card-label">মোট জমানো সঞ্চয়</div>
                                <div class="card-val" style="color: #8b5cf6;">৳${totalSavings.toInt()}</div>
                            </div>
                        </div>

                        <h2>লেনদেনের তালিকা (${transactions.size} টি)</h2>
                        <table>
                            <thead>
                                <tr>
                                    <th>তারিখ</th>
                                    <th>প্রকার</th>
                                    <th>ক্যাটাগরি</th>
                                    <th>পরিমাণ</th>
                                    <th>পেমেন্ট মাধ্যম</th>
                                    <th>নোট</th>
                                </tr>
                            </thead>
                            <tbody>
                """.trimIndent())

                transactions.forEach { t ->
                    val isIncome = t.type == "INCOME"
                    val typeLabel = if (isIncome) "আয়" else "ব্যয়"
                    val badgeClass = if (isIncome) "badge-income" else "badge-expense"
                    val formattedDate = primaryDateFormat.format(Date(t.date))
                    append("""
                        <tr>
                            <td>$formattedDate</td>
                            <td class="$badgeClass">$typeLabel</td>
                            <td>${t.category}</td>
                            <td>৳${t.amount.toInt()}</td>
                            <td>${t.paymentMethod}</td>
                            <td>${t.note}</td>
                        </tr>
                    """.trimIndent())
                }

                append("""
                            </tbody>
                        </table>

                        <div class="footer">
                            <p>তৈরি হয়েছে Money Manager BD অ্যান্ড্রয়েড অ্যাপের মাধ্যমে | হিসাব রাখুন নিরাপদে ও নির্ভুলভাবে।</p>
                        </div>
                    </body>
                    </html>
                """.trimIndent())
            }

            file.writeText(htmlContent, Charsets.UTF_8)
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Share exported file via Android Share Sheet
     */
    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
