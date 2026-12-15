package com.pennywiseai.tracker.data.mapper

import com.pennywiseai.tracker.data.database.entity.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic names and messages only. */
class AutoCategoryTest {
    private val upiDebit = "Rs 100.00 debited from your A/c XX1234 via UPI to RAVI KUMAR. UPI Ref 600000000001"
    private val upiCredit = "Rs 200.00 credited to your A/c XX1234 via UPI from RAVI KUMAR. UPI Ref 600000000002"
    private val cardSpend = "INR 100.00 spent on your credit card XX0000 at HPAutoCareTestNagarX on 01-01-26"

    @Test
    fun `run-together card merchants are recognised`() {
        assertEquals("Fuel", AutoCategory.categoryFor("HPAutoCareTestNagarX", TransactionType.CREDIT, cardSpend))
        assertEquals("Fuel", AutoCategory.categoryFor("INDIANOILPETROLPUMP", TransactionType.CREDIT, cardSpend))
        assertTrue(AutoCategory.categoryFor("SWIGGYINSTAMART", TransactionType.EXPENSE, cardSpend) != "Others")
        assertEquals("Food & Dining", AutoCategory.categoryFor("ZOMATOLTD", TransactionType.EXPENSE, cardSpend))
    }

    @Test
    fun `a UPI payment to a person goes to money to people, and back the other way`() {
        assertEquals(AutoCategory.TO_PEOPLE, AutoCategory.categoryFor("Ravi Kumar", TransactionType.EXPENSE, upiDebit))
        assertEquals(AutoCategory.TO_PEOPLE, AutoCategory.categoryFor("RAVI KUMA", TransactionType.EXPENSE, upiDebit))
        assertEquals(AutoCategory.FROM_PEOPLE, AutoCategory.categoryFor("Ravi Kumar", TransactionType.INCOME, upiCredit))
    }

    @Test
    fun `businesses, card payments and garbled names are not people`() {
        assertFalse(AutoCategory.categoryFor("Sharma General Store", TransactionType.EXPENSE, upiDebit) == AutoCategory.TO_PEOPLE)
        assertEquals("Others", AutoCategory.categoryFor("Ravi Kumar", TransactionType.CREDIT, cardSpend))
        assertEquals("Others", AutoCategory.categoryFor("a/c X1234 for", TransactionType.EXPENSE, upiDebit))
        assertFalse(AutoCategory.looksLikePerson("Ravi"))
        assertFalse(AutoCategory.looksLikePerson("Shop 24x7 Mart"))
        assertTrue(AutoCategory.looksLikePerson("A K Sharma"))
    }

    @Test
    fun `keywords still win over the person fallback`() {
        assertEquals("Food & Dining", AutoCategory.categoryFor("Swiggy", TransactionType.EXPENSE, upiDebit))
        assertEquals("Salary", AutoCategory.categoryFor("Salary Credit", TransactionType.INCOME, upiCredit))
    }
}
