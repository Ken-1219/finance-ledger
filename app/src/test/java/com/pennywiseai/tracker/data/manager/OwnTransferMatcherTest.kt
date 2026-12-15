package com.pennywiseai.tracker.data.manager

import com.pennywiseai.tracker.data.database.entity.TransactionEntity
import com.pennywiseai.tracker.data.database.entity.TransactionType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDateTime

/** Synthetic accounts and amounts only. */
class OwnTransferMatcherTest {
    private val t0 = LocalDateTime.of(2026, 12, 5, 10, 0)

    private fun row(
        id: Long,
        type: TransactionType,
        bank: String,
        last4: String,
        body: String,
        amount: String = "10000",
        at: LocalDateTime = t0,
    ) = TransactionEntity(
        id = id, amount = BigDecimal(amount), merchantName = "x", category = "Others", transactionType = type,
        dateTime = at, smsBody = body, bankName = bank, accountNumber = last4, transactionHash = "h$id",
    )

    private val sbiDebit = row(1, TransactionType.EXPENSE, "State Bank of India", "1111",
        "Rs.10000 debited from A/c XX1111 on 05Dec26 transferred to A/c XX2222 by IMPS. Ref 600000000001")
    private val hdfcCredit = row(2, TransactionType.INCOME, "HDFC Bank", "2222",
        "Rs.10000.00 credited to HDFC Bank A/c XX2222 on 05-12-26 by IMPS from SENDER. Ref 600000000001")

    @Test
    fun `a debit naming the account that received it is an own transfer`() {
        assertTrue(OwnTransferMatcher.isOwnTransfer(sbiDebit, hdfcCredit))
        assertTrue(OwnTransferMatcher.isOwnTransfer(hdfcCredit, sbiDebit))
    }

    @Test
    fun `a credit naming the paying account is an own transfer`() {
        val debit = sbiDebit.copy(smsBody = "Rs.10000 debited from A/c XX1111 by IMPS to BENEFICIARY")
        val credit = hdfcCredit.copy(smsBody = "Rs.10000 credited to A/c XX2222 from A/c ending 1111 via NEFT")
        assertTrue(OwnTransferMatcher.isOwnTransfer(debit, credit))
    }

    @Test
    fun `the same amount at the same time without naming the other account stays apart`() {
        val debit = sbiDebit.copy(smsBody = "Rs.10000 debited from A/c XX1111 to VPA shop@upi")
        val credit = hdfcCredit.copy(smsBody = "Rs.10000 credited to A/c XX2222 by NEFT from EMPLOYER")
        assertFalse(OwnTransferMatcher.isOwnTransfer(debit, credit))
    }

    @Test
    fun `last digits that are only a year or an amount don't count`() {
        val credit = hdfcCredit.copy(accountNumber = "2026")
        val debit = sbiDebit.copy(smsBody = "Rs.10000 debited from A/c XX1111 on 05-12-2026 to BENEFICIARY ref 2026")
        assertFalse(OwnTransferMatcher.isOwnTransfer(debit, credit))
    }

    @Test
    fun `different amounts, currencies, accounts or times are not a pair`() {
        assertFalse(OwnTransferMatcher.isOwnTransfer(sbiDebit, hdfcCredit.copy(amount = BigDecimal("9999"))))
        assertFalse(OwnTransferMatcher.isOwnTransfer(sbiDebit, hdfcCredit.copy(currency = "USD")))
        assertFalse(OwnTransferMatcher.isOwnTransfer(sbiDebit, hdfcCredit.copy(dateTime = t0.plusHours(3))))
        assertFalse(OwnTransferMatcher.isOwnTransfer(sbiDebit, hdfcCredit.copy(transactionType = TransactionType.EXPENSE)))
        assertFalse(OwnTransferMatcher.isOwnTransfer(sbiDebit, hdfcCredit.copy(bankName = "State Bank of India", accountNumber = "1111")))
        assertFalse(OwnTransferMatcher.isOwnTransfer(sbiDebit, hdfcCredit.copy(transferPairId = "already")))
        assertFalse(OwnTransferMatcher.isOwnTransfer(sbiDebit, hdfcCredit.copy(accountNumber = null)))
    }
}
