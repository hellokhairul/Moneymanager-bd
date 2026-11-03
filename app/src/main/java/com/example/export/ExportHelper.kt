package com.example.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.entity.DenaPaonaEntity
import com.example.data.entity.SavingsEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.UserProfileEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportHelper {

    private val dateFormat = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault())
    private val fileDateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())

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
            val fileName = "MoneyManagerBD_Report_${fileDateFormat.format(Date())}.csv"
            val file = File(exportDir, fileName)

            FileOutputStream(file).use { fos ->
                // Write UTF-8 BOM so Microsoft Excel correctly renders Bengali unicode characters
                fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))

                val writer = fos.bufferedWriter(Charsets.UTF_8)
                // CSV Header
                writer.write("তারিখ,প্রকার,ক্যাটাগরি,পরিমাণ (৳),পেমেন্ট মাধ্যম,নোট\n")

                transactions.forEach { t ->
                    val typeBn = if (t.type == "INCOME") "আয়" else "ব্যয়"
                    val formattedDate = dateFormat.format(Date(t.date))
                    val cleanNote = t.note.replace(",", " ").replace("\n", " ")
                    writer.write("\"$formattedDate\",\"$typeBn\",\"${t.category}\",${t.amount},\"${t.paymentMethod}\",\"$cleanNote\"\n")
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
                            <p style="font-size: 12px;">তারিখ: ${dateFormat.format(Date())}</p>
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
                    val formattedDate = dateFormat.format(Date(t.date))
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
