package com.example

import com.example.security.SecurityHelper
import com.example.util.VoiceExpenseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun sha256_hash_security_test() {
        val pin = "1234"
        val hash1 = SecurityHelper.sha256Hex(pin)
        val hash2 = SecurityHelper.sha256Hex(pin)
        assertEquals(hash1, hash2)
        assertEquals(64, hash1.length) // 256 bits = 64 hex characters

        val wrongPinHash = SecurityHelper.sha256Hex("1235")
        assertNotEquals(hash1, wrongPinHash)
    }

    @Test
    fun voice_expense_parser_market_expense_test() {
        val parsed = VoiceExpenseParser.parse("বাজারে ৫০০ টাকা খরচ")
        assertEquals(500.0, parsed.amount ?: 0.0, 0.01)
        assertEquals("EXPENSE", parsed.type)
        assertEquals("খাবার ও বাজার", parsed.category)
    }

    @Test
    fun voice_expense_parser_salary_income_bkash_test() {
        val parsed = VoiceExpenseParser.parse("বেতন পেলাম ২৫০০০ টাকা বিকাশ")
        assertEquals(25000.0, parsed.amount ?: 0.0, 0.01)
        assertEquals("INCOME", parsed.type)
        assertEquals("বেতন", parsed.category)
        assertEquals("বিকাশ", parsed.paymentMethod)
    }

    @Test
    fun voice_expense_parser_transport_cash_test() {
        val parsed = VoiceExpenseParser.parse("রিকশা ভাড়া ৬০ টাকা ক্যাশ")
        assertEquals(60.0, parsed.amount ?: 0.0, 0.01)
        assertEquals("EXPENSE", parsed.type)
        assertEquals("পরিবহন", parsed.category)
        assertEquals("ক্যাশ", parsed.paymentMethod)
    }
}
