package com.pennywiseai.tracker.data.manager

import android.content.Context
import com.pennywiseai.parser.core.CardBillPayment
import com.pennywiseai.parser.core.bank.BankParserFactory
import com.pennywiseai.tracker.data.database.dao.TransactionDao
import com.pennywiseai.tracker.data.database.entity.TransactionEntity
import com.pennywiseai.tracker.data.mapper.AutoCategory
import com.pennywiseai.tracker.data.mapper.toEntity
import com.pennywiseai.tracker.data.repository.MerchantMappingRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Once per [VERSION] of the automatic rules, revisits SMS rows still waiting for a category
 * ("Others", or plain "Income"): reads the SMS again with the current parser (a fixed parser
 * corrects a garbled merchant or type), then the user's own merchant mapping, then
 * [AutoCategory]. Amount, date and account are never touched; rows it can't improve stay.
 */
@Singleton
class AutoRecategorizer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val transactionDao: TransactionDao,
    private val merchantMappings: MerchantMappingRepository,
) {
    suspend fun runOnce(): Int {
        val prefs = context.getSharedPreferences("auto_category", Context.MODE_PRIVATE)
        if (prefs.getInt("version", 0) >= VERSION) return 0
        var changed = 0
        val now = LocalDateTime.now()
        for (row in transactionDao.getAutoCategorizable(listOf("Others", "Income"))) {
            val reread = reparse(row)
            val merchant = reread?.merchantName ?: row.merchantName
            val type = reread?.transactionType ?: row.transactionType
            val category = merchantMappings.getCategoryForMerchant(merchant)
                ?: reread?.category?.takeIf { it != "Others" && it != "Income" }
                ?: AutoCategory.categoryFor(merchant, type, row.smsBody)
            val updated = row.copy(
                merchantName = merchant,
                transactionType = type,
                category = category.takeIf { it != "Others" && it != "Income" } ?: row.category,
                updatedAt = now,
            )
            if (updated.merchantName != row.merchantName || updated.transactionType != row.transactionType ||
                updated.category != row.category
            ) {
                transactionDao.updateTransaction(updated)
                changed++
            }
        }
        prefs.edit().putInt("version", VERSION).apply()
        return changed
    }

    /** The row's SMS read again by today's parser, or null when it can't be read the same way. */
    private fun reparse(row: TransactionEntity): TransactionEntity? {
        val body = row.smsBody ?: return null
        val sender = row.smsSender ?: return null
        val millis = row.dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val parsed = BankParserFactory.getParsers(sender)
            .firstNotNullOfOrNull { runCatching { it.parse(body, sender, millis) }.getOrNull() }
            ?.let(CardBillPayment::settle) ?: return null
        // Only a re-read of the same money: never let a parser change move an amount or account.
        if (parsed.amount.compareTo(row.amount) != 0) return null
        return parsed.toEntity()
    }

    private companion object {
        /** Bump when the parser or [AutoCategory] learns something old rows should get too. */
        const val VERSION = 2
    }
}
