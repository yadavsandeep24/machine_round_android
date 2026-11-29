package com.example.starter.feature.remittance

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.math.BigDecimal
import timber.log.Timber

/** Demo rates (INR -> X). A real app would fetch and cache these with a timestamp. */
class StaticFxRates(private val table: Map<Pair<Currency, Currency>, BigDecimal> = DEFAULT) : FxRates {
    override fun rate(from: Currency, to: Currency): BigDecimal? = table[from to to]

    companion object {
        val DEFAULT = mapOf(
            (Currency.INR to Currency.USD) to BigDecimal("0.011850"),
            (Currency.INR to Currency.EUR) to BigDecimal("0.010230"),
            (Currency.INR to Currency.GBP) to BigDecimal("0.008940")
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
object RemittanceModule {
    @Provides
    fun provideFxRates(): FxRates = StaticFxRates()

    @Provides
    fun provideAuditLog(): AuditLog = AuditLog { event -> Timber.tag("audit").i(event) }
}
