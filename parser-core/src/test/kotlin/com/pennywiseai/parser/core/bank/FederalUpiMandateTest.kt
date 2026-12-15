package com.pennywiseai.parser.core.bank

import com.pennywiseai.parser.core.TransactionType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.math.BigDecimal

/** Synthetic copy of Federal Bank's UPI mandate debit (account and reference made up). */
class FederalUpiMandateTest {
    private val parser = FederalBankParser()

    @Test
    fun `a UPI mandate debit names what it went towards, not the account`() {
        val sms = "Debited Rs 1000.00 from a/c X1234 for UPI mandate towards MUTUAL FUNDS on 01-01-2026 09:00:00. " +
            "Ref: 100000000001. Not you? Call 18004201199 - Federal Bank"
        val parsed = parser.parse(sms, "JK-FEDBNK-T", 0L)
        assertNotNull(parsed)
        assertEquals(BigDecimal("1000.00"), parsed!!.amount)
        assertEquals("MUTUAL FUNDS", parsed.merchant)
        assertEquals("1234", parsed.accountLast4)
        assertEquals(TransactionType.INVESTMENT, parsed.type)
    }

    @Test
    fun `an ordinary UPI debit still names the payee`() {
        val sms = "Debited Rs 100.00 from a/c X1234 on 01Jan26 09:00 via UPI to Ravi Kumar. Ref 600000000001." +
            "Bal Rs 1000.00. Not you?Call 18004251199 -Federal Bank"
        val parsed = parser.parse(sms, "JX-FEDBNK-S", 0L)
        assertEquals("Ravi Kumar", parsed!!.merchant)
        assertEquals(TransactionType.EXPENSE, parsed.type)
    }
}
