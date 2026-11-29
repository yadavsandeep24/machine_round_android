package com.example.starter.feature.remittance

import java.math.BigDecimal
import java.math.RoundingMode

/*
 * AFTER: Kotlin 2.4 context parameters (Stable; no compiler flag).
 *
 * `context(rates: FxRates)` declares a dependency that the CALLER must have in scope
 * (an implicit receiver from `with(...)`, or another context parameter). It is not part
 * of the normal argument list, so call sites stay short and the dependency flows down
 * the call chain automatically.
 */

/** Converts using whatever [FxRates] is in context. Rounds half-even (banker's rounding). */
context(rates: FxRates)
fun Money.convertTo(target: Currency): Money? {
    if (currency == target) return this
    val rate = rates.rate(currency, target) ?: return null
    return Money(convertMinor(minor, rate), target)
}

/**
 * Quotes an outbound transfer. Needs rates AND an audit log, but neither appears in the
 * parameter list. Note that [convertTo] below gets `rates` from this function's context.
 */
context(rates: FxRates, audit: AuditLog)
fun quoteTransfer(send: Money, payout: Currency, feePolicy: FeePolicy = FeePolicy()): QuoteResult {
    val fee = feePolicy.feeFor(send)
    if (send.minor <= fee.minor) {
        audit.record("quote.rejected reason=below_minimum send=${send.format()}")
        return QuoteResult.BelowMinimum(Money(fee.minor + 1, send.currency))
    }
    val net = send - fee
    val receive = net.convertTo(payout)
    val rate = rates.rate(send.currency, payout)
    if (receive == null || rate == null) {
        audit.record("quote.rejected reason=unsupported corridor=${send.currency}->$payout")
        return QuoteResult.Unsupported(send.currency, payout)
    }
    audit.record("quote.ok send=${send.format()} fee=${fee.format()} receive=${receive.format()}")
    return QuoteResult.Ok(TransferQuote(send = send, fee = fee, rate = rate, receive = receive))
}

internal fun convertMinor(minor: Long, rate: BigDecimal): Long =
    BigDecimal.valueOf(minor).multiply(rate).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
