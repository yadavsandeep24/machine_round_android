package com.example.starter.feature.splitbill

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Same contract, old pattern vs Kotlin 2.3 explicit backing fields: both must pass. */
@RunWith(Parameterized::class)
class SplitLedgerTest(@Suppress("unused") private val label: String, private val factory: () -> SplitLedger) {

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun ledgers(): List<Array<Any>> = listOf(
            arrayOf("explicit backing field", { ExplicitFieldLedger() }),
            arrayOf("backing property (old)", { BackingPropertyLedger() })
        )
    }

    @Test
    fun `splits equally and gives leftover paise to the first people`() {
        val ledger = factory()
        ledger.setTotal(1000) // 10.00 between 3
        listOf("Asha", "Ben", "Chen").forEach { ledger.add(it) }

        assertThat(ledger.shares).containsExactly("Asha", 334L, "Ben", 333L, "Chen", 333L).inOrder()
        assertThat(ledger.shares.values.sum()).isEqualTo(1000)
    }

    @Test
    fun `removing a person rebalances the rest`() {
        val ledger = factory()
        ledger.setTotal(900)
        listOf("Asha", "Ben", "Chen").forEach { ledger.add(it) }

        assertThat(ledger.remove("Ben")).isTrue()

        assertThat(ledger.shares).containsExactly("Asha", 450L, "Chen", 450L).inOrder()
        assertThat(ledger.remove("Ben")).isFalse()
    }

    @Test
    fun `duplicate and blank names are rejected`() {
        val ledger = factory()
        assertThat(ledger.add(" Asha ")).isTrue()
        assertThat(ledger.add("Asha")).isFalse()
        assertThat(ledger.add("   ")).isFalse()
        assertThat(ledger.shares.keys).containsExactly("Asha")
    }

    @Test
    fun `history records every change in order`() {
        val ledger = factory()
        ledger.add("Asha")
        ledger.setTotal(500)
        ledger.remove("Asha")

        assertThat(ledger.history).containsExactly("add=Asha", "total=500", "remove=Asha").inOrder()
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative total is rejected`() {
        factory().setTotal(-1)
    }

    @Test
    fun `exposed collection is a live read-only view, not a copy`() {
        val ledger = factory()
        val view = ledger.history
        ledger.add("Asha")
        // Gotcha for both patterns: the getter returns the same object, so callers see later changes.
        // Copy (toList) when you need a snapshot, e.g. before putting it in UI state.
        assertThat(view).containsExactly("add=Asha")
        assertThat(ledger.history).isSameInstanceAs(view)
    }
}
