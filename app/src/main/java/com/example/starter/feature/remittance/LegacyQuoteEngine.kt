package com.example.starter.feature.remittance

/*
 * BEFORE: explicit parameter drilling. Every function in the chain must accept and
 * forward `rates` and `audit`, even when it only passes them on. Adding a new cross-cutting
 * dependency (say, a feature-flag reader) means touching every signature and call site.
 *
 * (The other old option, `context(FxRates)` context RECEIVERS, was experimental, used
 * `this@FxRates` to disambiguate, and was replaced by context parameters in Kotlin 2.2.)
 */

fun Money.convertToLegacy(target: Currency, rates: FxRates): Money? {
    if (currency == target) return this
    val rate = rates.rate(currency, target) ?: return null
    return Money(convertMinor(minor, rate), target)
}

fun quoteTransferLegacy(send: Money, payout: Currency, rates: FxRates, audit: AuditLog, feePolicy: FeePolicy = FeePolicy()): QuoteResult {
    val fee = feePolicy.feeFor(send)
    if (send.minor <= fee.minor) {
        audit.record("quote.rejected reason=below_minimum send=${send.format()}")
        return QuoteResult.BelowMinimum(Money(fee.minor + 1, send.currency))
    }
    val net = send - fee
    val receive = net.convertToLegacy(payout, rates) // must forward `rates` by hand
    val rate = rates.rate(send.currency, payout)
    if (receive == null || rate == null) {
        audit.record("quote.rejected reason=unsupported corridor=${send.currency}->$payout")
        return QuoteResult.Unsupported(send.currency, payout)
    }
    audit.record("quote.ok send=${send.format()} fee=${fee.format()} receive=${receive.format()}")
    return QuoteResult.Ok(TransferQuote(send = send, fee = fee, rate = rate, receive = receive))
}
