package com.pennywiseai.parser.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Synthetic messages only. */
class PaymentMethodTest {
    private fun detect(body: String?, type: TransactionType = TransactionType.EXPENSE) = PaymentMethod.detect(body, type)

    @Test
    fun `UPI from any app is UPI`() {
        assertEquals(PaymentMethod.UPI, detect("Rs.250 debited from A/c XX1234 to VPA shop@ybl UPI Ref 600000000001"))
        assertEquals(PaymentMethod.UPI, detect("Sent Rs.250.00 From HDFC Bank A/C *1234 To SHOP On 05/12/26 Ref 600000000001"
            + " Not You? Call 18002586161/SMS BLOCK UPI to 7308080808"))
        assertEquals(PaymentMethod.UPI, detect("Dear UPI user A/C X1234 debited by 250.0 on date 05Dec26 trf to SHOP Refno 600000000001"))
        assertEquals(PaymentMethod.UPI, detect("Rs.500 credited to A/c XX1234 from friend@okicici via Google Pay", TransactionType.INCOME))
    }

    @Test
    fun `bank rails are named`() {
        assertEquals(PaymentMethod.IMPS, detect("Rs.10000 debited from A/c XX1234 by IMPS to BENEFICIARY Ref 600000000001"))
        assertEquals(PaymentMethod.NEFT, detect("INR 10,000.00 deposited in A/c XX1234 for NEFT Cr-TEST0000001-EMPLOYER", TransactionType.INCOME))
        assertEquals(PaymentMethod.RTGS, detect("Rs.500000 debited from A/c XX1234 via RTGS UTR TEST000000000001"))
        assertEquals(PaymentMethod.NETBANKING, detect("Rs.1200 paid from A/c XX1234 via NetBanking to UTILITY"))
        assertEquals(PaymentMethod.CHEQUE, detect("Chq no 000123 for Rs.5000 cleared from A/c XX1234"))
    }

    @Test
    fun `cards and cash withdrawals`() {
        assertEquals(PaymentMethod.CREDIT_CARD, detect("Spent Rs.572.25 On Test Bank Card 1234 At SHOP", TransactionType.CREDIT))
        assertEquals(PaymentMethod.DEBIT_CARD, detect("Rs.800 spent on Debit Card XX1234 at SHOP on 05-12-26"))
        assertEquals(PaymentMethod.DEBIT_CARD, detect("Rs.800 debited from A/c XX1234 for POS txn at SHOP"))
        assertEquals(PaymentMethod.ATM, detect("Rs.2000 withdrawn at ATM TEST0001 from A/c XX1234 on 05-12-26"))
        assertEquals(PaymentMethod.ATM, detect("Rs.2000 debited from A/c XX1234 for ATM WDL at TEST BRANCH"))
        assertEquals(PaymentMethod.ATM, detect("Rs 1500 withdrawn@ TEST BRANCH on 21JAN26 Bal Rs 7517.94"))
        assertEquals(PaymentMethod.DEBIT_CARD, detect("Rs 1500.00 debited via card XX**3456 at MERCHANT on 14-05-2025"))
        assertEquals(PaymentMethod.DEBIT_CARD, detect("A/c XX1234 debited with Rs.500.00 thru card XX9999 at SHOP"))
    }

    @Test
    fun `wallets, manual entries and unknown wording`() {
        assertEquals(PaymentMethod.WALLET, detect("Rs.100 paid from your Paytm Wallet to SHOP"))
        assertEquals(PaymentMethod.CASH, detect("Rs.10000.00 deposited in cash to A/c XX1234 on 20-11-2026", TransactionType.INCOME))
        assertEquals(PaymentMethod.CASH, detect("Rs 5000.00 deposited to your A/c XX1234 via CDM on 19JAN2026", TransactionType.INCOME))
        assertEquals(PaymentMethod.NEFT, detect("Rs 15,000.00 Credited in your Ac XX1234 By NEFTINWARD TEST000000001/EMPLOYER", TransactionType.INCOME))
        assertEquals(PaymentMethod.UNKNOWN, detect(null))
        assertEquals(PaymentMethod.OTHER, detect("Rs.500 debited from A/c XX1234 on 05-12-26. Avl Bal Rs.1000"))
    }
}
