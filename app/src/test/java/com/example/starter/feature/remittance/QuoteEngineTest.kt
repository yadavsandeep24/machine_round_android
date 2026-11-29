package com.example.starter.feature.remittance

import com.google.common.truth.Truth.assertThat
import java.math.BigDecimal
import org.junit.Test

class QuoteEngineTest {

    private val rates = StaticFxRates()
    private val audit = RecordingAuditLog()

    /** Context parameters are satisfied by implicit receivers in scope. */
    private fun quote(text: String, payout: Currency): QuoteResult =
        with(rates) { with(audit) { quoteTransfer(Money.parse(text, Currency.INR)!!, payout) } }

    @Test
    fun `quote takes a 1 percent fee then converts with half-even rounding`() {
        val result = quote("10,000", Currency.USD) as QuoteResult.Ok

        assertThat(result.quote.fee).isEqualTo(Money(10_000, Currency.INR)) // ₹100.00
        assertThat(result.quote.rate).isEqualTo(BigDecimal("0.011850"))
        // (1,000,000 - 10,000) paise * 0.01185 = 11,731.5 cents -> 11,732 (half-even)
        assertThat(result.quote.receive).isEqualTo(Money(11_732, Currency.USD))
        assertThat(audit.events.single()).startsWith("quote.ok")
    }

    @Test
    fun `fee has a floor and tiny amounts are rejected with the minimum`() {
        val result = quote("50", Currency.EUR)

        assertThat(result).isEqualTo(QuoteResult.BelowMinimum(Money(5_001, Currency.INR)))
        assertThat(audit.events.single()).contains("below_minimum")
    }

    @Test
    fun `unknown corridor is unsupported and audited`() {
        val result = quote("2,000", Currency.AED)

        assertThat(result).isEqualTo(QuoteResult.Unsupported(Currency.INR, Currency.AED))
        assertThat(audit.events.single()).contains("corridor=INR->AED")
    }

    @Test
    fun `convertTo needs only FxRates in context`() {
        val converted = with(rates) { Money(100_00, Currency.INR).convertTo(Currency.GBP) }

        assertThat(converted).isEqualTo(Money(89, Currency.GBP))
        assertThat(with(rates) { Money(1, Currency.INR).convertTo(Currency.INR) }).isEqualTo(Money(1, Currency.INR))
    }

    @Test
    fun `a different context changes behaviour without changing call sites`() {
        val promoRates = FxRates { _, _ -> BigDecimal("0.012") }

        val result = with(promoRates) { with(audit) { quoteTransfer(Money(1_000_000, Currency.INR), Currency.AED) } }

        assertThat((result as QuoteResult.Ok).quote.receive).isEqualTo(Money(11_880, Currency.AED))
    }

    @Test
    fun `old explicit-parameter version gives the same answers`() {
        val sends = listOf("50", "2,000", "10,000", "12,345.67").map { Money.parse(it, Currency.INR)!! }
        val payouts = Currency.entries.filter { it != Currency.INR }
        val pairs = sends.flatMap { send -> payouts.map { send to it } }

        pairs.forEach { (send, payout) ->
            val new = with(rates) { with(audit) { quoteTransfer(send, payout) } }
            assertThat(new).isEqualTo(quoteTransferLegacy(send, payout, rates, audit))
        }
    }

    @Test
    fun `money parsing`() {
        assertThat(Money.parse("1,250.50", Currency.INR)).isEqualTo(Money(125_050, Currency.INR))
        assertThat(Money.parse("0", Currency.INR)).isNull()
        assertThat(Money.parse("-5", Currency.INR)).isNull()
        assertThat(Money.parse("1.234", Currency.INR)).isNull()
        assertThat(Money.parse("abc", Currency.INR)).isNull()
        assertThat(Money(11_732, Currency.USD).format()).isEqualTo("$117.32")
    }
}

class RecordingAuditLog : AuditLog {
    val events = mutableListOf<String>()
    override fun record(event: String) {
        events += event
    }
}
