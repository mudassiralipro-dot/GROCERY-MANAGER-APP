package com.example

import com.example.data.FormatUtils
import com.example.data.GroceryDefaults
import com.example.data.ShopProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencySystemTest {

    @Test
    fun defaultCurrencyIsPakistaniRupee() {
        assertEquals("Rs.", GroceryDefaults.DEFAULT_CURRENCY_SYMBOL)
        assertEquals("Rs.", ShopProfile().currencySymbol)
        val first = GroceryDefaults.currencies.first()
        assertEquals("PKR", first.code)
        assertEquals("Rs.", first.symbol)
        assertEquals("Pakistani Rupee", first.name)
    }

    @Test
    fun majorCurrenciesAreIncludedAndValidForFirestoreRules() {
        val codes = GroceryDefaults.currencies.map { it.code }.toSet()
        val required = setOf("PKR", "USD", "SAR", "AED", "GBP", "EUR", "INR", "CAD", "AUD")
        assertTrue(codes.containsAll(required))
        assertTrue(GroceryDefaults.currencies.size >= 30)

        // firestore.rules enforces currencySymbol size between 1 and 6 characters
        GroceryDefaults.currencies.forEach { currency ->
            assertTrue("Empty code for $currency", currency.code.isNotBlank())
            assertTrue("Invalid symbol length for $currency", currency.symbol.length in 1..6)
            assertTrue("Empty name for $currency", currency.name.isNotBlank())
        }
    }

    @Test
    fun findCurrencyBySymbolResolvesLegacyAndUnknownValues() {
        assertEquals("PKR", GroceryDefaults.findCurrencyBySymbol("").code)
        assertEquals("PKR", GroceryDefaults.findCurrencyBySymbol("Rs").code)
        assertEquals("PKR", GroceryDefaults.findCurrencyBySymbol("Rs.").code)
        assertEquals("PKR", GroceryDefaults.findCurrencyBySymbol("PKR").code)
        assertEquals("USD", GroceryDefaults.findCurrencyBySymbol("$").code)
        assertEquals("SAR", GroceryDefaults.findCurrencyBySymbol("SAR").code)
        assertEquals("AED", GroceryDefaults.findCurrencyBySymbol("AED").code)
        assertEquals("GBP", GroceryDefaults.findCurrencyBySymbol("£").code)
        assertEquals("EUR", GroceryDefaults.findCurrencyBySymbol("€").code)
        assertEquals("XYZ", GroceryDefaults.findCurrencyBySymbol("xyz").code)
    }

    @Test
    fun moneyFormattingUsesSelectedSymbolAndCleanSpacing() {
        assertEquals("Rs. 1,250.00", FormatUtils.money(1250.0))
        assertEquals("-Rs. 50.00", FormatUtils.money(-50.0, "Rs."))
        assertEquals("SAR 500.25", FormatUtils.money(500.25, "SAR"))
        assertEquals("AED 120.00", FormatUtils.money(120.0, "AED"))
        assertEquals("$99.50", FormatUtils.money(99.5, "$"))
        assertEquals("-$12.00", FormatUtils.money(-12.0, "$"))
        assertEquals("£45.00", FormatUtils.money(45.0, "£"))
        assertEquals("€1,000.00", FormatUtils.money(1000.0, "€"))
    }

    @Test
    fun compactMoneyFormattingRespectsSymbolSpacing() {
        assertEquals("Rs. 25.0K", FormatUtils.compactMoney(25_000.0, "Rs."))
        assertEquals("Rs. 1.5M", FormatUtils.compactMoney(1_500_000.0, "Rs."))
        assertEquals("$25.0K", FormatUtils.compactMoney(25_000.0, "$"))
        assertEquals("SAR 1.2M", FormatUtils.compactMoney(1_200_000.0, "SAR"))
        assertEquals("Rs. 950.00", FormatUtils.compactMoney(950.0, "Rs."))
    }
}
