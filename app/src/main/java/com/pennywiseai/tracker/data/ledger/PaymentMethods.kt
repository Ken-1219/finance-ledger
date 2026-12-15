package com.pennywiseai.tracker.data.ledger

import com.pennywiseai.parser.core.PaymentMethod
import com.pennywiseai.tracker.data.database.entity.TransactionEntity

/** How this row's money moved, read from its SMS; [PaymentMethod.UNKNOWN] for a row entered by hand. */
fun TransactionEntity.paymentMethod(): PaymentMethod =
    PaymentMethod.detect(smsBody, com.pennywiseai.parser.core.TransactionType.valueOf(transactionType.name))

/** "HDFC ••1234", or null when the row names no account. */
fun TransactionEntity.accountLabel(): String? {
    val last4 = accountNumber?.filter(Char::isDigit)?.takeLast(4)?.takeIf { it.isNotEmpty() } ?: return null
    val bank = bankName?.let(::shortBankName)
    return if (bank.isNullOrBlank()) "••$last4" else "$bank ••$last4"
}

/** "HDFC Bank" → "HDFC", "State Bank of India" → "SBI": short enough for a one-line row. */
internal fun shortBankName(bank: String): String {
    val words = bank.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size >= 3) {
        return words.filter { it.lowercase() !in setOf("of", "and", "&", "the") }.joinToString("") { it.first().uppercase() }
    }
    return words.filterNot { it.equals("Bank", ignoreCase = true) }.joinToString(" ").ifEmpty { bank }
}
