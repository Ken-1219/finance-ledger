package com.pennywiseai.parser.core

/**
 * How money moved, read from the bank's SMS. Derived on demand rather than stored, so a
 * better rule reclassifies old rows too. Independent of the app that started a UPI payment:
 * PhonePe, Google Pay and Paytm payments all reach the bank as UPI.
 */
enum class PaymentMethod(val label: String) {
    UPI("UPI"),
    CREDIT_CARD("Credit card"),
    DEBIT_CARD("Debit card"),
    IMPS("IMPS"),
    NEFT("NEFT"),
    RTGS("RTGS"),
    NETBANKING("Net banking"),
    ATM("ATM withdrawal"),
    CHEQUE("Cheque"),
    WALLET("Wallet"),
    CASH("Cash"),
    /** An SMS that names no method ("debited from A/c"). */
    OTHER("Bank account"),
    /** No SMS: entered by hand. */
    UNKNOWN("Manual");

    companion object {
        private val ATM_RX = Regex("""\batm\b.{0,40}\b(withdraw|wdl|cash)|\b(withdraw\w*|wdl)\b.{0,40}\batm\b|cash withdrawal|\bwithdrawn\b""")
        private val CASH_RX = Regex("""deposited in cash|cash deposit|\bcdm\b|cash acceptor|\bcash\b.{0,20}\bdeposited\b""")
        private val UPI_RX = Regex(
            """\bupi\b|\bvpa\b|@(ok\w+|ybl|ibl|axl|paytm|upi|apl|yapl|sbi|hdfcbank|icici|kotak|axisbank|freecharge|jupiteraxis)\b|google ?pay|\bgpay\b|phonepe|\bbhim\b"""
        )
        private val IMPS_RX = Regex("""\bimps""")
        private val NEFT_RX = Regex("""\bneft""")
        private val RTGS_RX = Regex("""\brtgs""")
        private val NETBANKING_RX = Regex("""net ?banking|internet banking""")
        private val CHEQUE_RX = Regex("""\b(cheque|chq|clg)\b""")
        private val CREDIT_CARD_SPEND = Regex("""credit ?card.{0,60}\b(spent|purchase|used|txn|transaction)\b|\b(spent|purchase)\b.{0,60}credit ?card""")
        private val DEBIT_CARD_RX = Regex("""debit ?card|\bpos\b|\becom\b|\bdc\b \d|\b(via|thru|through|using) (your )?card\b|\bcard (no\.? ?)?[x*]+\d""")
        private val WALLET_RX = Regex("""\bwallet\b""")

        fun detect(smsBody: String?, type: TransactionType): PaymentMethod {
            val body = smsBody?.lowercase() ?: return UNKNOWN
            return when {
                type == TransactionType.CREDIT -> CREDIT_CARD
                ATM_RX.containsMatchIn(body) -> ATM
                CASH_RX.containsMatchIn(body) -> CASH
                UPI_RX.containsMatchIn(body) -> UPI
                IMPS_RX.containsMatchIn(body) -> IMPS
                NEFT_RX.containsMatchIn(body) -> NEFT
                RTGS_RX.containsMatchIn(body) -> RTGS
                CREDIT_CARD_SPEND.containsMatchIn(body) -> CREDIT_CARD
                DEBIT_CARD_RX.containsMatchIn(body) -> DEBIT_CARD
                NETBANKING_RX.containsMatchIn(body) -> NETBANKING
                CHEQUE_RX.containsMatchIn(body) -> CHEQUE
                WALLET_RX.containsMatchIn(body) -> WALLET
                else -> OTHER
            }
        }
    }
}
