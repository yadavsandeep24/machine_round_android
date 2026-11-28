package com.example.starter.feature.splitbill

/**
 * Splits a bill (in minor units, e.g. paise) equally between participants.
 * Leftover paise go one each to the first participants, so the shares always add up to the total.
 *
 * Two implementations show the same contract written the old way and the Kotlin 2.3 way.
 */
interface SplitLedger {
    /** Read-only view of participant -> share in minor units, in join order. */
    val shares: Map<String, Long>

    /** Read-only audit trail of what happened, newest last. */
    val history: List<String>

    fun setTotal(totalMinor: Long)
    fun add(name: String): Boolean
    fun remove(name: String): Boolean
}

/** Equal split with a deterministic remainder. Pure function, shared by both ledgers. */
internal fun splitEqually(totalMinor: Long, names: List<String>): Map<String, Long> {
    if (names.isEmpty()) return emptyMap()
    val base = totalMinor / names.size
    val remainder = totalMinor % names.size
    return names.withIndex().associate { (index, name) -> name to base + if (index < remainder) 1 else 0 }
}

/**
 * NEW (Kotlin 2.3, Stable in 2.4): explicit backing fields.
 * One declaration per property. Outside the class it is a `Map` / `List`;
 * inside, the compiler smart-casts it to the mutable field type.
 */
class ExplicitFieldLedger : SplitLedger {
    override val shares: Map<String, Long>
        field = linkedMapOf()

    override val history: List<String>
        field = mutableListOf()

    private var totalMinor = 0L

    override fun setTotal(totalMinor: Long) {
        require(totalMinor >= 0) { "Total cannot be negative" }
        this.totalMinor = totalMinor
        history += "total=$totalMinor"
        rebalance()
    }

    override fun add(name: String): Boolean {
        val key = name.trim()
        if (key.isEmpty() || key in shares) return false
        shares[key] = 0L // smart-cast: `shares` is a LinkedHashMap here
        history += "add=$key"
        rebalance()
        return true
    }

    override fun remove(name: String): Boolean {
        if (shares.remove(name) == null) return false
        history += "remove=$name"
        rebalance()
        return true
    }

    private fun rebalance() {
        val split = splitEqually(totalMinor, shares.keys.toList())
        shares.putAll(split)
    }
}

/**
 * OLD: the "backing property" pattern. Two declarations per property,
 * and every write has to remember to use the underscore twin.
 */
class BackingPropertyLedger : SplitLedger {
    private val _shares = linkedMapOf<String, Long>()
    override val shares: Map<String, Long> get() = _shares

    private val _history = mutableListOf<String>()
    override val history: List<String> get() = _history

    private var totalMinor = 0L

    override fun setTotal(totalMinor: Long) {
        require(totalMinor >= 0) { "Total cannot be negative" }
        this.totalMinor = totalMinor
        _history += "total=$totalMinor"
        rebalance()
    }

    override fun add(name: String): Boolean {
        val key = name.trim()
        if (key.isEmpty() || key in _shares) return false
        _shares[key] = 0L
        _history += "add=$key"
        rebalance()
        return true
    }

    override fun remove(name: String): Boolean {
        if (_shares.remove(name) == null) return false
        _history += "remove=$name"
        rebalance()
        return true
    }

    private fun rebalance() {
        _shares.putAll(splitEqually(totalMinor, _shares.keys.toList()))
    }
}
