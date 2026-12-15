package com.pennywiseai.tracker.data.mapper

import com.pennywiseai.parser.core.PaymentMethod
import com.pennywiseai.shared.domain.mapping.SharedCategoryMapping
import com.pennywiseai.tracker.data.database.entity.TransactionType

/**
 * The category an SMS-detected row starts in, before the user's own merchant mappings and
 * rules. Merchant keywords first; when none match, a UPI/IMPS/NEFT payment to what is plainly
 * a person's name goes to "Money to people" (or "Transfers received" for money in): Ledger
 * knows it went to a person, not what for. Correcting one teaches that payee for next time.
 */
object AutoCategory {
    const val TO_PEOPLE = "Money to people"
    const val FROM_PEOPLE = "Transfers received"

    private val PERSON_RAILS = setOf(PaymentMethod.UPI, PaymentMethod.IMPS, PaymentMethod.NEFT, PaymentMethod.RTGS)

    /** Words that mark a business, not a person. */
    private val BUSINESS_WORDS = setOf(
        "pvt", "private", "ltd", "limited", "llp", "inc", "co", "corp", "corporation", "company", "and", "&",
        "store", "stores", "mart", "shop", "shoppe", "enterprises", "enterprise", "traders", "trading", "services",
        "service", "solutions", "foods", "food", "restaurant", "cafe", "hotel", "hotels", "medical", "medicals",
        "pharmacy", "chemist", "chemists", "clinic", "hospital", "motors", "auto", "petroleum", "agency", "agencies",
        "bank", "technologies", "tech", "industries", "center", "centre", "school", "college", "academy", "bakery",
        "sweets", "kitchen", "general", "kirana", "station", "collection", "fashion", "electronics", "mobiles",
        "telecom", "travels", "tours", "salon", "spa", "gym", "fitness", "dairy", "milk", "fruits", "vegetables",
        "provision", "provisions", "hardware", "paints", "jewellers", "jewellery", "textiles", "garments", "unknown",
        "merchant", "payment", "upi", "a/c", "account", "transfer", "self", "others",
    )

    fun categoryFor(merchant: String?, type: TransactionType, smsBody: String?): String {
        val name = merchant ?: return "Others"
        val byKeyword = SharedCategoryMapping.determineCategory(name, type.name)
        val unknown = byKeyword == "Others" || (type == TransactionType.INCOME && byKeyword == "Income")
        if (!unknown || type !in setOf(TransactionType.EXPENSE, TransactionType.INCOME)) return byKeyword
        val method = PaymentMethod.detect(smsBody, com.pennywiseai.parser.core.TransactionType.valueOf(type.name))
        if (method !in PERSON_RAILS || !looksLikePerson(name)) return byKeyword
        return if (type == TransactionType.INCOME) FROM_PEOPLE else TO_PEOPLE
    }

    /** Two to four alphabetic words, none of them a business word: "Asha Verma", "A K Sharma". */
    internal fun looksLikePerson(name: String): Boolean {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size !in 2..4) return false
        if (words.any { w -> !w.all { it.isLetter() || it == '.' } }) return false
        if (words.none { it.count(Char::isLetter) >= 3 }) return false
        return words.none { it.lowercase().trimEnd('.') in BUSINESS_WORDS }
    }
}
