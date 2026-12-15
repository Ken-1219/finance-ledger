package com.pennywiseai.tracker.data.currency

import java.math.BigDecimal

/**
 * Where live exchange rates would come from. Ledger never goes online, so the only
 * provider returns nothing: conversions use the rates the user enters by hand.
 */
interface ExchangeRateProvider {
    suspend fun fetchAllExchangeRatesWithMetadata(baseCurrency: String): ExchangeRateResponseWithMetadata?
}

/** No network access: there is never a fetched rate. */
class OfflineExchangeRateProvider : ExchangeRateProvider {
    override suspend fun fetchAllExchangeRatesWithMetadata(baseCurrency: String): ExchangeRateResponseWithMetadata? = null
}

/** Rates with the timestamps a provider reports. */
data class ExchangeRateResponseWithMetadata(
    val rates: Map<String, BigDecimal>,
    val nextUpdateTimeUnix: Long,
    val lastUpdateTimeUnix: Long,
    val provider: String,
    val baseCurrency: String
)

object ExchangeRateProviderFactory {
    fun createProvider(): ExchangeRateProvider = OfflineExchangeRateProvider()
}
