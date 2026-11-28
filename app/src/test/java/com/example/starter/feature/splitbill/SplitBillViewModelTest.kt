package com.example.starter.feature.splitbill

import app.cash.turbine.test
import com.example.starter.testutil.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class SplitBillViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private fun viewModelWith(total: String, vararg names: String) = SplitBillViewModel().apply {
        onIntent(SplitBillIntent.TotalChanged(total))
        names.forEach {
            onIntent(SplitBillIntent.NameChanged(it))
            onIntent(SplitBillIntent.AddParticipant)
        }
    }

    @Test
    fun `adding people splits the total and shares always add up`() {
        val vm = viewModelWith("100.01", "Asha", "Ben")

        val state = vm.state.value
        assertThat(state.rows).containsExactly(ShareRow("Asha", 5001), ShareRow("Ben", 5000)).inOrder()
        assertThat(state.sumOfShares).isEqualTo(state.totalMinor)
        assertThat(state.nameInput).isEmpty()
    }

    @Test
    fun `changing the total rebalances existing shares`() {
        val vm = viewModelWith("90", "Asha", "Ben", "Chen")

        vm.onIntent(SplitBillIntent.TotalChanged("30"))

        assertThat(vm.state.value.rows.map { it.amountMinor }).containsExactly(1000L, 1000L, 1000L)
    }

    @Test
    fun `invalid amount shows an error and keeps the last good split`() {
        val vm = viewModelWith("50", "Asha")

        vm.onIntent(SplitBillIntent.TotalChanged("12.345"))

        val state = vm.state.value
        assertThat(state.error).isEqualTo(SplitBillError.InvalidAmount)
        assertThat(state.totalInput).isEqualTo("12.345")
        assertThat(state.rows).containsExactly(ShareRow("Asha", 5000))
    }

    @Test
    fun `duplicate name is reported`() {
        val vm = viewModelWith("10", "Asha")

        vm.onIntent(SplitBillIntent.NameChanged("Asha"))
        vm.onIntent(SplitBillIntent.AddParticipant)

        assertThat(vm.state.value.error).isEqualTo(SplitBillError.DuplicateName)
        assertThat(vm.state.value.rows).hasSize(1)
    }

    @Test
    fun `share emits one line per person`() = runTest {
        val vm = viewModelWith("10", "Asha", "Ben")

        vm.effects.test {
            vm.onIntent(SplitBillIntent.Share)
            assertThat(awaitItem()).isEqualTo(SplitBillEffect.ShareSummary(listOf("Asha: 5.00", "Ben: 5.00")))
        }
    }

    @Test
    fun `public state type is StateFlow even though the field is a MutableStateFlow`() {
        val vm = SplitBillViewModel()
        // Compile-time: vm.state.value = ... does not compile outside MviViewModel.
        // Runtime: explicit backing fields return the field itself (no asStateFlow() wrapper),
        // so a cast is possible. That is a known trade-off; see README "Gotchas".
        assertThat(vm.state).isInstanceOf(MutableStateFlow::class.java)
    }

    @Test
    fun `parse and format minor units`() {
        assertThat(SplitBillViewModel.parseMinor("12.5")).isEqualTo(1250)
        assertThat(SplitBillViewModel.parseMinor("")).isEqualTo(0)
        assertThat(SplitBillViewModel.parseMinor("-1")).isNull()
        assertThat(SplitBillViewModel.parseMinor("abc")).isNull()
        assertThat(SplitBillViewModel.formatMinor(1205)).isEqualTo("12.05")
    }
}
