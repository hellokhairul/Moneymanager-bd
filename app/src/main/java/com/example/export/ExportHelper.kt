package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.entity.DenaPaonaEntity
import com.example.data.entity.SavingsEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.UserProfileEntity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

data class CsvImportResult(
    val success: Boolean,
    val count: Int = 0,
    val transactions: List<TransactionEntity> = emptyList(),
    val errorMessage: String? = null
)

data class PdfStatementData(
    val openingBalance: Double,
    val periodTransactions: List<TransactionEntity>,
    val periodIncome: Double,
    val periodExpense: Double,
    val closingBalance: Double,
    val startDateMillis: Long,
    val endDateMillis: Long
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

    fun calculateStatementData(
        allTransactions: List<TransactionEntity>,
        startDateMillis: Long,
        endDateMillis: Long
    ): PdfStatementData {
        val startCal = Calendar.getInstance().apply {
            timeInMillis = startDateMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            timeInMillis = endDateMillis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val startDay = startCal.timeInMillis
        val endDay = endCal.timeInMillis

        var priorIncome = 0.0
        var priorExpense = 0.0
        val periodTxs = mutableListOf<TransactionEntity>()

        allTransactions.forEach { t ->
            if (t.date < startDay) {
                if (t.type == "INCOME") priorIncome += t.amount
                else priorExpense += t.amount
            } else if (t.date in startDay..endDay) {
                periodTxs.add(t)
            }
        }

        periodTxs.sortBy { it.date }

        val periodIncome = periodTxs.filter { it.type == "INCOME" }.sumOf { it.amount }
        val periodExpense = periodTxs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val openingBalance = priorIncome - priorExpense
        val closingBalance = openingBalance + periodIncome - periodExpense

        return PdfStatementData(
            openingBalance = openingBalance,
            periodTransactions = periodTxs,
            periodIncome = periodIncome,
            periodExpense = periodExpense,
            closingBalance = closingBalance,
            startDateMillis = startDay,
            endDateMillis = endDay
        )
    }

    private fun drawTruncatedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        paint: Paint,
        alignRight: Boolean = false
    ) {
        var measuredText = text.replace("\n", " ").trim()
        if (paint.measureText(measuredText) > maxWidth) {
            while (measuredText.length > 2 && paint.measureText("$measuredText...") > maxWidth) {
                measuredText = measuredText.dropLast(1)
            }
            measuredText = "$measuredText..."
        }
        val drawX = if (alignRight) x + maxWidth - paint.measureText(measuredText) else x
        canvas.drawText(measuredText, drawX, y, paint)
    }

    private fun createPdfDocument(
        profile: UserProfileEntity?,
        statement: PdfStatementData
    ): PdfDocument {
        val document = PdfDocument()
        val displayDateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val periodStr = "${displayDateFormat.format(Date(statement.startDateMillis))} হতে ${displayDateFormat.format(Date(statement.endDateMillis))}"

        val paint = Paint().apply { isAntiAlias = true }
        val rectF = RectF()

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
        var page = document.startPage(pageInfo)
        var canvas = page.canvas

        fun drawFooter(c: Canvas, num: Int) {
            paint.color = Color.rgb(148, 163, 184) // Slate 400
            paint.textSize = 8f
            paint.typeface = Typeface.DEFAULT
            c.drawText("পৃষ্ঠা $num | Money Manager BD কর্তৃক স্বয়ংক্রিয়ভাবে প্রস্তুতকৃত", 36f, 815f, paint)

            val genText = "প্রস্তুতকাল: ${primaryDateFormat.format(Date())}"
            val genWidth = paint.measureText(genText)
            c.drawText(genText, 559f - genWidth, 815f, paint)

            paint.color = Color.rgb(226, 232, 240)
            paint.strokeWidth = 0.5f
            c.drawLine(36f, 804f, 559f, 804f, paint)
        }

        fun drawTableHeader(c: Canvas, startY: Float): Float {
            rectF.set(36f, startY, 559f, startY + 20f)
            paint.color = Color.rgb(241, 245, 249) // #f1f5f9
            paint.style = Paint.Style.FILL
            c.drawRect(rectF, paint)

            paint.color = Color.rgb(203, 213, 225)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.5f
            c.drawRect(rectF, paint)

            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(51, 65, 85)
            paint.textSize = 8f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

            val hY = startY + 13f
            drawTruncatedText(c, "নং", 40f, hY, 18f, paint)
            drawTruncatedText(c, "তারিখ ও সময়", 62f, hY, 78f, paint)
            drawTruncatedText(c, "প্রকার", 144f, hY, 32f, paint)
            drawTruncatedText(c, "ক্যাটাগরি", 180f, hY, 78f, paint)
            drawTruncatedText(c, "মাধ্যম/ওয়ালেট", 262f, hY, 62f, paint)
            drawTruncatedText(c, "বিবরণ / নোট", 328f, hY, 132f, paint)
            drawTruncatedText(c, "পরিমাণ (৳)", 465f, hY, 90f, paint, alignRight = true)

            return startY + 20f
        }

        // --- PAGE 1: HEADER & KPI CARDS ---
        paint.color = Color.rgb(79, 70, 229) // Indigo #4F46E5
        paint.textSize = 18f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("৳ Money Manager BD", 36f, 52f, paint)

        paint.color = Color.rgb(100, 116, 139) // Slate 500
        paint.textSize = 9.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("আর্থিক হিসাব বিবরণী ও আয়-ব্যয় স্টেটমেন্ট", 36f, 68f, paint)

        paint.color = Color.rgb(15, 23, 42) // Slate 900
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val customerName = "গ্রাহক: ${profile?.name ?: "ইউজার"}"
        val custWidth = paint.measureText(customerName)
        canvas.drawText(customerName, 559f - custWidth, 52f, paint)

        paint.color = Color.rgb(100, 116, 139)
        paint.textSize = 9f
        paint.typeface = Typeface.DEFAULT
        val mobileText = "মোবাইল: ${profile?.mobile ?: ""}"
        val mobWidth = paint.measureText(mobileText)
        canvas.drawText(mobileText, 559f - mobWidth, 68f, paint)

        paint.color = Color.rgb(226, 232, 240)
        paint.strokeWidth = 1f
        canvas.drawLine(36f, 80f, 559f, 80f, paint)

        // Period Box
        rectF.set(36f, 88f, 559f, 112f)
        paint.color = Color.rgb(238, 242, 255) // Indigo 50
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(rectF, 4f, 4f, paint)

        paint.color = Color.rgb(199, 210, 254) // Indigo 200
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.5f
        canvas.drawRoundRect(rectF, 4f, 4f, paint)

        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(67, 56, 202) // Indigo 700
        paint.textSize = 9f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("হিসাব বিবরণীর সময়কাল: $periodStr", 46f, 103f, paint)

        // 4 KPI Summary Cards
        val cardWidth = 124f
        val cardHeight = 52f
        val cardY = 120f
        val gap = 9f

        // Card 1: Opening Balance
        val c1X = 36f
        rectF.set(c1X, cardY, c1X + cardWidth, cardY + cardHeight)
        paint.color = Color.rgb(248, 250, 252)
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(rectF, 6f, 6f, paint)
        paint.color = Color.rgb(226, 232, 240)
        paint.style = Paint.Style.STROKE
        canvas.drawRoundRect(rectF, 6f, 6f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(100, 116, 139)
        paint.textSize = 7.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("প্রারম্ভিক ব্যালেন্স (পূর্বের)", c1X + 8f, cardY + 16f, paint)
        paint.color = Color.rgb(15, 23, 42)
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("৳ ${statement.openingBalance.toInt()}", c1X + 8f, cardY + 33f, paint)
        paint.color = Color.rgb(148, 163, 184)
        paint.textSize = 6.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("তারিখের আগের স্থিতি", c1X + 8f, cardY + 45f, paint)

        // Card 2: Period Income
        val c2X = c1X + cardWidth + gap
        rectF.set(c2X, cardY, c2X + cardWidth, cardY + cardHeight)
        paint.color = Color.rgb(240, 253, 244)
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(rectF, 6f, 6f, paint)
        paint.color = Color.rgb(187, 247, 208)
        paint.style = Paint.Style.STROKE
        canvas.drawRoundRect(rectF, 6f, 6f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(22, 101, 52)
        paint.textSize = 7.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("নির্বাচিত সময়ের আয় (+)", c2X + 8f, cardY + 16f, paint)
        paint.color = Color.rgb(22, 101, 52)
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("+৳ ${statement.periodIncome.toInt()}", c2X + 8f, cardY + 33f, paint)
        paint.color = Color.rgb(110, 231, 183)
        paint.textSize = 6.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("${statement.periodTransactions.count { it.type == "INCOME" }} টি আয়", c2X + 8f, cardY + 45f, paint)

        // Card 3: Period Expense
        val c3X = c2X + cardWidth + gap
        rectF.set(c3X, cardY, c3X + cardWidth, cardY + cardHeight)
        paint.color = Color.rgb(254, 242, 242)
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(rectF, 6f, 6f, paint)
        paint.color = Color.rgb(254, 202, 202)
        paint.style = Paint.Style.STROKE
        canvas.drawRoundRect(rectF, 6f, 6f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(153, 27, 27)
        paint.textSize = 7.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("নির্বাচিত সময়ের ব্যয় (-)", c3X + 8f, cardY + 16f, paint)
        paint.color = Color.rgb(153, 27, 27)
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("-৳ ${statement.periodExpense.toInt()}", c3X + 8f, cardY + 33f, paint)
        paint.color = Color.rgb(252, 165, 165)
        paint.textSize = 6.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("${statement.periodTransactions.count { it.type != "INCOME" }} টি ব্যয়", c3X + 8f, cardY + 45f, paint)

        // Card 4: Closing Balance
        val c4X = c3X + cardWidth + gap
        rectF.set(c4X, cardY, c4X + cardWidth, cardY + cardHeight)
        paint.color = Color.rgb(238, 242, 255)
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(rectF, 6f, 6f, paint)
        paint.color = Color.rgb(199, 210, 254)
        paint.style = Paint.Style.STROKE
        canvas.drawRoundRect(rectF, 6f, 6f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(67, 56, 202)
        paint.textSize = 7.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("সমাপনী শেষ ব্যালেন্স (=)", c4X + 8f, cardY + 16f, paint)
        paint.color = Color.rgb(67, 56, 202)
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("৳ ${statement.closingBalance.toInt()}", c4X + 8f, cardY + 33f, paint)
        paint.color = Color.rgb(165, 180, 252)
        paint.textSize = 6.5f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("তারিখ শেষকালীন স্থিতি", c4X + 8f, cardY + 45f, paint)

        // Table Section Title
        var curY = 188f
        paint.color = Color.rgb(15, 23, 42)
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("বিস্তারিত লেনদেন বিবরণী (${statement.periodTransactions.size} টি)", 36f, curY, paint)

        curY += 8f
        curY = drawTableHeader(canvas, curY)

        val rowHeight = 18f
        var sl = 1

        statement.periodTransactions.forEach { tx ->
            if (curY + rowHeight > 780f) {
                drawFooter(canvas, pageNumber)
                document.finishPage(page)

                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas

                // Small continuation header
                paint.color = Color.rgb(79, 70, 229)
                paint.textSize = 10f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("Money Manager BD — হিসাব বিবরণী ($periodStr)", 36f, 40f, paint)

                paint.color = Color.rgb(226, 232, 240)
                paint.strokeWidth = 0.5f
                canvas.drawLine(36f, 48f, 559f, 48f, paint)

                curY = 56f
                curY = drawTableHeader(canvas, curY)
            }

            // Alternating Row Background
            if (sl % 2 == 0) {
                rectF.set(36f, curY, 559f, curY + rowHeight)
                paint.color = Color.rgb(248, 250, 252)
                paint.style = Paint.Style.FILL
                canvas.drawRect(rectF, paint)
            }

            // Bottom row divider line
            paint.color = Color.rgb(241, 245, 249)
            paint.strokeWidth = 0.5f
            canvas.drawLine(36f, curY + rowHeight, 559f, curY + rowHeight, paint)

            paint.style = Paint.Style.FILL
            paint.textSize = 7.5f
            paint.typeface = Typeface.DEFAULT

            val rowBaseline = curY + 12f

            // Sl
            paint.color = Color.rgb(100, 116, 139)
            drawTruncatedText(canvas, sl.toString(), 40f, rowBaseline, 18f, paint)

            // Date & Time
            paint.color = Color.rgb(71, 85, 105)
            val dtStr = primaryDateFormat.format(Date(tx.date))
            drawTruncatedText(canvas, dtStr, 62f, rowBaseline, 78f, paint)

            // Type
            val isInc = tx.type == "INCOME"
            paint.color = if (isInc) Color.rgb(22, 101, 52) else Color.rgb(185, 28, 28)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            drawTruncatedText(canvas, if (isInc) "আয়" else "ব্যয়", 144f, rowBaseline, 32f, paint)
            paint.typeface = Typeface.DEFAULT

            // Category
            paint.color = Color.rgb(15, 23, 42)
            drawTruncatedText(canvas, tx.category, 180f, rowBaseline, 78f, paint)

            // Method
            paint.color = Color.rgb(71, 85, 105)
            drawTruncatedText(canvas, tx.paymentMethod, 262f, rowBaseline, 62f, paint)

            // Note
            paint.color = Color.rgb(100, 116, 139)
            drawTruncatedText(canvas, tx.note.ifBlank { "—" }, 328f, rowBaseline, 132f, paint)

            // Amount
            paint.color = if (isInc) Color.rgb(22, 101, 52) else Color.rgb(185, 28, 28)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val sign = if (isInc) "+" else "-"
            drawTruncatedText(canvas, "$sign৳ ${tx.amount.toInt()}", 465f, rowBaseline, 90f, paint, alignRight = true)
            paint.typeface = Typeface.DEFAULT

            curY += rowHeight
            sl++
        }

        // Summary Equation Box at bottom
        if (curY + 45f > 780f) {
            drawFooter(canvas, pageNumber)
            document.finishPage(page)

            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
            page = document.startPage(pageInfo)
            canvas = page.canvas
            curY = 50f
        }

        curY += 8f
        rectF.set(36f, curY, 559f, curY + 34f)
        paint.color = Color.rgb(241, 245, 249)
        paint.style = Paint.Style.FILL
        canvas.drawRoundRect(rectF, 4f, 4f, paint)

        paint.color = Color.rgb(203, 213, 225)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.5f
        canvas.drawRoundRect(rectF, 4f, 4f, paint)

        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(30, 41, 59)
        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("হিসাব সমীকরণ ও প্রতিপাদন:", 44f, curY + 14f, paint)

        paint.typeface = Typeface.DEFAULT
        paint.color = Color.rgb(71, 85, 105)
        val equationStr = "পূর্ববর্তী স্থিতি (৳${statement.openingBalance.toInt()}) + মোট আয় (+৳${statement.periodIncome.toInt()}) - মোট ব্যয় (-৳${statement.periodExpense.toInt()}) = সমাপনী ব্যালেন্স (৳${statement.closingBalance.toInt()})"
        canvas.drawText(equationStr, 44f, curY + 26f, paint)

        // Draw last page footer
        drawFooter(canvas, pageNumber)
        document.finishPage(page)

        return document
    }

    /**
     * Export Statement directly to a native PDF file in cacheDir
     */
    fun exportToPdfReport(
        context: Context,
        profile: UserProfileEntity?,
        allTransactions: List<TransactionEntity>,
        startDateMillis: Long,
        endDateMillis: Long
    ): File? {
        return try {
            val statementData = calculateStatementData(allTransactions, startDateMillis, endDateMillis)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = "MoneyManagerBD_Statement_${fileDateFormat.format(Date())}.pdf"
            val file = File(exportDir, fileName)

            val document = createPdfDocument(profile, statementData)
            FileOutputStream(file).use { fos ->
                document.writeTo(fos)
            }
            document.close()
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Write statement directly to a selected SAF PDF Uri (Save to Downloads)
     */
    fun writePdfToUri(
        context: Context,
        uri: Uri,
        profile: UserProfileEntity?,
        allTransactions: List<TransactionEntity>,
        startDateMillis: Long,
        endDateMillis: Long
    ): Boolean {
        return try {
            val statementData = calculateStatementData(allTransactions, startDateMillis, endDateMillis)
            val document = createPdfDocument(profile, statementData)
            context.contentResolver.openOutputStream(uri)?.use { os ->
                document.writeTo(os)
            }
            document.close()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
