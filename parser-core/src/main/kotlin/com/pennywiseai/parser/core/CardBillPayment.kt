package com.pennywiseai.parser.core

/**
 * A credit card bill payment moves money between two of the user's own accounts: it is
 * neither spending (the purchases on the card already were) nor income. Bank parsers
 * disagree on it: some type the bank's debit as EXPENSE, some type the card's "payment
 * received" as INCOME. [settle] turns either into a TRANSFER and names the side the SMS is
 * about, so the bank balance and the card's outstanding still move while the totals don't.
 *
 * Applied once, after any parser, so every bank gets the same rule.
 */
object CardBillPayment {
    private val CREDIT_CARD = Regex("""credit\s?card""")
    private val BILL_WORDS = Regex("""\b(payment|paid|towards|bill|dues)\b""")
    private val RECEIVED = Regex("""\b(credited|received)\b""")
    private val SPEND = Regex("""\b(spent|purchase|used (for|at)|txn at|transaction at)\b""")
    private val NOT_A_PAYMENT = Regex("""refund|revers|cashback|chargeback|reward""")

    fun settle(parsed: ParsedTransaction): ParsedTransaction {
        val body = parsed.smsBody.lowercase()
        if (!CREDIT_CARD.containsMatchIn(body) || NOT_A_PAYMENT.containsMatchIn(body)) return parsed
        return when {
            // The bank's side: money left the account to pay the card.
            parsed.type == TransactionType.EXPENSE &&
                BILL_WORDS.containsMatchIn(body) && !SPEND.containsMatchIn(body) ->
                parsed.copy(type = TransactionType.TRANSFER, fromAccount = parsed.fromAccount ?: parsed.accountLast4)
            // The card's side: the payment arrived and lowers what is owed.
            parsed.type == TransactionType.INCOME &&
                RECEIVED.containsMatchIn(body) && Regex("""\b(payment|towards)\b""").containsMatchIn(body) ->
                parsed.copy(type = TransactionType.TRANSFER, toAccount = parsed.toAccount ?: parsed.accountLast4)
            else -> parsed
        }
    }
}
