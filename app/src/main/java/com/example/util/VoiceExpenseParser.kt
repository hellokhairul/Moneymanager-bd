package com.example.util

data class ParsedVoiceExpense(
    val amount: Double = 0.0,
    val type: String = "EXPENSE", // "INCOME" or "EXPENSE"
    val category: String = "অন্যান্য",
    val paymentMethod: String = "ক্যাশ",
    val note: String = ""
)

object VoiceExpenseParser {

    private val bengaliDigits = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    private val bengaliNumberWords = mapOf(
        "এক" to 1, "দুই" to 2, "তিন" to 3, "চার" to 4, "পাঁচ" to 5,
        "ছয়" to 6, "সাত" to 7, "আট" to 8, "নয়" to 9, "দশ" to 10,
        "কুড়ি" to 20, "বিশ" to 20, "ত্রিশ" to 30, "চল্লিশ" to 40, "পঞ্চাশ" to 50,
        "একশ" to 100, "একশো" to 100, "দুইশ" to 200, "দুইশো" to 200,
        "তিনশ" to 300, "তিনশো" to 300, "চারশ" to 400, "চারশো" to 400,
        "পাঁচশ" to 500, "পাঁচশো" to 500, "ছয়শ" to 600, "ছয়শো" to 600,
        "সাতশ" to 700, "সাতশো" to 700, "আটশ" to 800, "আটশো" to 800,
        "নয়শ" to 900, "নয়শো" to 900, "হাজার" to 1000, "দেড় হাজার" to 1500,
        "আড়াই হাজার" to 2500, "লাখ" to 100000
    )

    fun parse(text: String): ParsedVoiceExpense {
        val cleanText = text.trim()
        val lower = cleanText.lowercase()

        // 1. Determine Type
        val isIncome = lower.contains("আয়") || lower.contains("আয়") ||
                lower.contains("বেতন") || lower.contains("পেলাম") ||
                lower.contains("পেয়েছি") || lower.contains("জমা") ||
                lower.contains("লাভ") || lower.contains("পাওনা")
        val type = if (isIncome && !lower.contains("খরচ") && !lower.contains("ব্যয়") && !lower.contains("ব্যয়")) "INCOME" else "EXPENSE"

        // 2. Determine Payment Method
        val paymentMethod = when {
            lower.contains("বিকাশ") || lower.contains("bkash") -> "বিকাশ"
            lower.contains("নগদ") || lower.contains("nagad") -> "নগদ"
            lower.contains("রকেট") || lower.contains("rocket") -> "রকেট"
            lower.contains("ব্যাংক") || lower.contains("bank") || lower.contains("কার্ড") -> "ব্যাংক"
            else -> "ক্যাশ"
        }

        // 3. Determine Category
        val category = when {
            lower.contains("বাজার") || lower.contains("খাবার") || lower.contains("চা") ||
                    lower.contains("নাস্তা") || lower.contains("হোটেল") || lower.contains("রেস্টুরেন্ট") ||
                    lower.contains("চাল") || lower.contains("ডাল") || lower.contains("মাছ") || lower.contains("মাংস") -> "খাবার ও বাজার"

            lower.contains("বেতন") || lower.contains("বোনাস") || lower.contains("salary") -> "বেতন"

            lower.contains("রিকশা") || lower.contains("বাস ") || lower.contains("উবার") ||
                    lower.contains("পাঠাও") || lower.contains("সিএনজি") || lower.contains("গাড়ি") ||
                    lower.contains("গাড়ি") || lower.contains("তেল") || lower.contains("অকটেন") ||
                    lower.contains("মেট্রোরেল") || lower.contains("যাতায়াত") || lower.contains("ভ্রমণ") -> "পরিবহন"

            lower.contains("বাসা") || lower.contains("বাড়ি ভাড়া") || lower.contains("বাড়ি") ||
                    lower.contains("ঘর ভাড়া") || lower.contains("rent") -> "বাসা ভাড়া"

            lower.contains("ডাক্তার") || lower.contains("ওষুধ") || lower.contains("ঔষধ") ||
                    lower.contains("চিকিৎসা") || lower.contains("হাসপাতাল") || lower.contains("টেস্ট") -> "চিকিৎসা"

            lower.contains("শার্ট") || lower.contains("প্যান্ট") || lower.contains("জুতা") ||
                    lower.contains("শপিং") || lower.contains("কেনাকাটা") || lower.contains("পোশাক") -> "কেনাকাটা"

            lower.contains("ওয়াইফাই") || lower.contains("কারেন্ট") || lower.contains("বিদ্যুৎ") ||
                    lower.contains("গ্যাস") || lower.contains("পানি") || lower.contains("বিল") -> "ইউটিলিটি বিল"

            lower.contains("বই") || lower.contains("খাতা") || lower.contains("টিউশন") ||
                    lower.contains("স্কুল") || lower.contains("কলেজ") || lower.contains("ফি") -> "শিক্ষা"

            lower.contains("উপহার") || lower.contains("দান") || lower.contains("সদকা") -> "উপহার"

            lower.contains("সিনেমা") || lower.contains("বিনোদন") || lower.contains("ঘুরতে") -> "বিনোদন"

            lower.contains("ব্যবসা") || lower.contains("বিক্রি") -> "ব্যবসা"

            else -> "অন্যান্য"
        }

        // 4. Extract Amount
        var amount = 0.0

        // Check for digit sequences (Bengali or English digits)
        val digitPattern = Regex("[০-৯0-9]+(?:\\.[০-৯0-9]+)?")
        val matches = digitPattern.findAll(cleanText).toList()

        if (matches.isNotEmpty()) {
            val rawNum = matches.first().value
            // Convert Bengali digits to English
            val converted = rawNum.map { bengaliDigits[it] ?: it }.joinToString("")
            amount = converted.toDoubleOrNull() ?: 0.0

            // Check if followed by "হাজার" (e.g., "5 হাজার")
            if (lower.contains("হাজার") && amount < 1000) {
                amount *= 1000
            } else if (lower.contains("লাখ") && amount < 100000) {
                amount *= 100000
            }
        } else {
            // Check for Bengali spoken words like "পাঁচশ", "এক হাজার", "দেড় হাজার"
            for ((word, value) in bengaliNumberWords) {
                if (lower.contains(word)) {
                    amount = value.toDouble()
                    break
                }
            }
        }

        return ParsedVoiceExpense(
            amount = amount,
            type = type,
            category = category,
            paymentMethod = paymentMethod,
            note = cleanText
        )
    }
}
