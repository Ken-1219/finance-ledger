package com.pennywiseai.tracker.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class BottomNavItemTest {

    private val allRoutes = BottomNavItem.all.map { it.route }.toSet()

    @Test
    fun `tab routes keep their stored values`() {
        // The hidden-tabs preference and MainScreen's saved current tab hold these
        // strings. Renaming one would lose that state on update.
        assertEquals(
            listOf("home", "transactions", "analytics", "accounts", "settings"),
            BottomNavItem.all.map { it.route },
        )
    }

    @Test
    fun `nothing hidden by default shows every tab in order`() {
        assertEquals(
            listOf(BottomNavItem.Home, BottomNavItem.Transactions, BottomNavItem.Analytics, BottomNavItem.Accounts, BottomNavItem.Settings),
            BottomNavItem.visible(emptySet())
        )
    }

    @Test
    fun `home and settings stay even when every route is hidden`() {
        assertEquals(listOf(BottomNavItem.Home, BottomNavItem.Settings), BottomNavItem.visible(allRoutes))
    }

    @Test
    fun `hidden tabs drop out and the rest keep their order`() {
        assertEquals(
            listOf(BottomNavItem.Home, BottomNavItem.Analytics, BottomNavItem.Accounts, BottomNavItem.Settings),
            BottomNavItem.visible(setOf("transactions", "chat"))
        )
    }

    @Test
    fun `home and settings are not offered as hideable`() {
        assertFalse(BottomNavItem.Home in BottomNavItem.hideable)
        assertFalse(BottomNavItem.Settings in BottomNavItem.hideable)
        assertEquals(BottomNavItem.all.size - 2, BottomNavItem.hideable.size)
    }

    @Test
    fun `being on a tab that was just hidden falls back to home`() {
        assertEquals("home", BottomNavItem.fallbackFor("chat", setOf("chat")))
        assertEquals("home", BottomNavItem.fallbackFor("transactions", setOf("transactions", "chat")))
    }

    @Test
    fun `visible tabs and home stay put`() {
        assertNull(BottomNavItem.fallbackFor("analytics", setOf("chat")))
        assertNull(BottomNavItem.fallbackFor("home", allRoutes))
    }
}
