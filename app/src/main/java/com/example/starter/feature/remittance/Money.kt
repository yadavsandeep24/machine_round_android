package com.example.starter.feature.remittance

import java.math.BigDecimal

enum class Currency(val symbol: String) { INR("₹"), USD("$"), EUR("€"), GBP("£"), AED("AED ") }

/** Money as integer minor units (paise, cents). Never Double for currency. */
data class Money(val minor: Long, val currency: Currency) {
    operator fun minus(other: Money): Money {
        require(other.currency == currency) { "Currency mismatch: $currency vs ${other.currency}" }
        return Money(minor - other.minor, currency)
    }

    fun format(): String = "${currency.symbol}${minor / MINOR_PER_UNIT}.${(minor % MINOR_PER_UNIT).toString().padStart(2, '0')}"

    companion object {
        private const val MINOR_PER_UNIT = 100L

        /** "1,250.50" -> 125050 minor units, or null for blank, negative or more than 2 decimals. */
        fun parse(text: String, currency: Currency): Money? {
            val value = text.replace(",", "").trim().toBigDecimalOrNull() ?: return null
            if (value.signum() <= 0 || value.scale() > 2) return null
            return Money(value.movePointRight(2).longValueExact(), currency)
        }
    }
}

/** Source of exchange rates: an API in production, a table in tests. */
fun interface FxRates {
    /** Units of [to] for one unit of [from], or null if the corridor is not supported. */
    fun rate(from: Currency, to: Currency): BigDecimal?
}

/** Compliance audit trail: every quote decision is recorded. */
fun interface AuditLog {
    fun record(event: String)
}

/** 1% fee with a floor, in the send currency. */
data class FeePolicy(val basisPoints: Long = 100, val minimumMinor: Long = 5_000) {
    fun feeFor(send: Money): Money = Money(maxOf(send.minor * basisPoints / BASIS_POINTS_PER_WHOLE, minimumMinor), send.currency)

    private companion object {
        const val BASIS_POINTS_PER_WHOLE = 10_000L
    }
}

data class TransferQuote(val send: Money, val fee: Money, val rate: BigDecimal, val receive: Money)

sealed interface QuoteResult {
    data class Ok(val quote: TransferQuote) : QuoteResult
    data class Unsupported(val from: Currency, val to: Currency) : QuoteResult
    data class BelowMinimum(val minimum: Money) : QuoteResult
}
