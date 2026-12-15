package com.pennywiseai.tracker.data.ledger

import org.junit.Assert.assertEquals
import org.junit.Test

class PaymentMethodsTest {
    @Test
    fun `bank names shorten for a one-line row`() {
        assertEquals("HDFC", shortBankName("HDFC Bank"))
        assertEquals("ICICI", shortBankName("ICICI Bank"))
        assertEquals("SBI", shortBankName("State Bank of India"))
        assertEquals("PNB", shortBankName("Punjab National Bank"))
        assertEquals("Paytm", shortBankName("Paytm"))
    }
}
