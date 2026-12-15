package com.pennywiseai.parser.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import java.math.BigDecimal

/** Synthetic messages only: no real account numbers, names or amounts. */
class CardBillPaymentTest {

    private fun parsed(type: TransactionType, body: String, last4: String? = "1234") = ParsedTransaction(
        amount = BigDecimal("15000"),
        type = type,
        merchant = null,
        reference = null,
        accountLast4 = last4,
        balance = null,
        smsBody = body,
        sender = "AD-TESTBK-S",
        timestamp = 0L,
        bankName = "Test Bank",
    )

    @Test
    fun `a bank debit paying a credit card bill is a transfer out of the bank account, not an expense`() {
        listOf(
            "Rs.15000.00 debited from A/c XX1234 towards Credit Card payment on 05-12-26. Avl Bal Rs.40000.00",
            "INR 15,000 paid from your a/c XX1234 for credit card bill XX9876 via NetBanking",
            "Payment of Rs 15000 made to your Test Bank Credit Card XX9876 from A/c XX1234",
        ).forEach { body ->
            val out = CardBillPayment.settle(parsed(TransactionType.EXPENSE, body))
            assertEquals(TransactionType.TRANSFER, out.type, body)
            assertEquals("1234", out.fromAccount, body)
        }
    }

    @Test
    fun `a card-side payment receipt is a transfer into the card, not income`() {
        listOf(
            "Your payment of Rs.15,000.00 has been credited to your Test Bank Credit Card ending with 1234.",
            "Thank you Rs.15000/- has been received as payment towards your Test Bank credit card XX1234.",
            "Payment of INR 15000.0 received for Test Bank CreditCard 1234 on 05-11-2026. Avl limit: INR 50000.0",
        ).forEach { body ->
            val out = CardBillPayment.settle(parsed(TransactionType.INCOME, body))
            assertEquals(TransactionType.TRANSFER, out.type, body)
            assertEquals("1234", out.toAccount, body)
        }
    }

    @Test
    fun `refunds, reversals and cashback on a card stay as they were`() {
        listOf(
            "Refund of Rs.499 credited to your Test Bank Credit Card XX1234 for your order",
            "Reversal of Rs.15000 credited to your Test Bank Credit Card XX1234",
            "Cashback of Rs.150 has been credited to your Test Bank Credit Card XX1234 towards your payment",
        ).forEach { body ->
            val before = parsed(TransactionType.INCOME, body)
            assertSame(before, CardBillPayment.settle(before), body)
        }
    }

    @Test
    fun `card spends and unrelated debits are left alone`() {
        listOf(
            parsed(TransactionType.CREDIT, "Rs.15000 spent on Test Bank Credit Card XX1234 at SHOP on 05-12-26"),
            parsed(TransactionType.EXPENSE, "Rs.15000 spent using Test Bank Credit Card XX1234 for purchase at SHOP"),
            parsed(TransactionType.EXPENSE, "Rs.15000 debited from A/c XX1234 to VPA shop@upi. UPI Ref 123456789012"),
            parsed(TransactionType.INCOME, "Rs.15000 credited to A/c XX1234 by NEFT from EMPLOYER. Salary"),
            parsed(TransactionType.TRANSFER, "Payment of Rs.15000 has been successfully credited towards your Test Bank Credit Card."),
        ).forEach { before ->
            assertSame(before, CardBillPayment.settle(before), before.smsBody)
        }
    }

    @Test
    fun `an account already named by the parser is kept`() {
        val before = parsed(TransactionType.EXPENSE, "Rs.15000 debited from A/c XX1234 towards Credit Card payment")
            .copy(fromAccount = "5555")
        assertEquals("5555", CardBillPayment.settle(before).fromAccount)
    }
}
