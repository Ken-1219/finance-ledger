package com.pennywiseai.tracker.data.manager

import com.pennywiseai.tracker.data.database.entity.TransactionEntity
import com.pennywiseai.tracker.data.database.entity.TransactionType
import com.pennywiseai.tracker.data.repository.TransactionRepository
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns a debit on one of the user's accounts and the credit it caused on another into one
 * transfer, so moving money between own accounts never counts as spending or income.
 *
 * Only on evidence: same currency and amount, within [WINDOW_MINUTES], two different known
 * accounts, and one SMS names the other account by its last digits after an account marker
 * (`XX2222`, `A/c 2222`, `ending 2222`). Amount and time alone stay a suggestion the user
 * confirms in the list (#385); this never merges on matching amounts by themselves.
 */
@Singleton
class OwnTransferMatcher @Inject constructor(
    private val transactions: TransactionRepository,
) {
    /** Pairs each of [rowIds] with its counterpart, when there is evidence. Returns how many pairs were made. */
    suspend fun matchAround(rowIds: Collection<Long>): Int {
        var paired = 0
        for (id in rowIds) {
            val row = transactions.getTransactionById(id) ?: continue
            if (row.isDeleted || row.transferPairId != null) continue
            if (row.transactionType != TransactionType.EXPENSE && row.transactionType != TransactionType.INCOME) continue
            val nearby = transactions.getTransactionsBetweenDatesList(
                row.dateTime.minusMinutes(WINDOW_MINUTES), row.dateTime.plusMinutes(WINDOW_MINUTES)
            )
            val other = nearby.firstOrNull { isOwnTransfer(row, it) } ?: continue
            val (expense, income) = if (row.transactionType == TransactionType.EXPENSE) row to other else other to row
            if (transactions.markAsTransferPair(expense, income)) paired++
        }
        return paired
    }

    companion object {
        const val WINDOW_MINUTES = 60L

        internal fun isOwnTransfer(a: TransactionEntity, b: TransactionEntity): Boolean {
            if (a.id == b.id || a.isDeleted || b.isDeleted) return false
            if (a.transferPairId != null || b.transferPairId != null) return false
            val (expense, income) = when {
                a.transactionType == TransactionType.EXPENSE && b.transactionType == TransactionType.INCOME -> a to b
                a.transactionType == TransactionType.INCOME && b.transactionType == TransactionType.EXPENSE -> b to a
                else -> return false
            }
            if (expense.currency != income.currency || expense.amount.compareTo(income.amount) != 0) return false
            if (Duration.between(expense.dateTime, income.dateTime).abs().toMinutes() > WINDOW_MINUTES) return false
            val from = last4(expense.accountNumber) ?: return false
            val to = last4(income.accountNumber) ?: return false
            if (from == to && expense.bankName == income.bankName) return false
            return names(expense.smsBody, to) || names(income.smsBody, from)
        }

        private fun last4(account: String?): String? = account?.filter(Char::isDigit)?.takeLast(4)?.takeIf { it.length == 4 }

        /** [body] names an account ending [last4]: after a marker, so a year or an amount doesn't count. */
        private fun names(body: String?, last4: String): Boolean = body != null && Regex(
            """(?i)(?:[x*]{1,}|a/c\s*(?:no\.?)?\s*|acct?\.?\s*(?:no\.?)?\s*|account\s*(?:no\.?)?\s*|ending\s*(?:with\s*)?)[x*]*$last4(?!\d)"""
        ).containsMatchIn(body)
    }
}
