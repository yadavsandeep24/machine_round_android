# Latest platform features

One branch per day shows a recent Android / Kotlin / Jetpack feature, built on `01-minimal`, with tests and an interview-ready README. Each branch's README explains what is new, why it matters, a before vs after, and talking points.

| Date | Branch | Feature | Source |
|---|---|---|---|
| 2026-11-27 | `latest/2026-11-27-kotlin-time-clock` | Kotlin 2.3: stable `kotlin.time.Clock` / `Instant` (payment-hold countdown with an injected clock) | [What's new in Kotlin 2.3.0](https://kotlinlang.org/docs/whatsnew23.html) (16 Dec 2025) |
| 2026-11-28 | `latest/2026-11-28-explicit-backing-fields` | Kotlin 2.3 explicit backing fields (Experimental, Stable in 2.4): `val state: StateFlow<S> field = MutableStateFlow(...)` in the MVI base and a split-bill ledger, old vs new | [What's new in Kotlin 2.3.0](https://kotlinlang.org/docs/whatsnew23.html) (16 Dec 2025); [What's new in Kotlin 2.4.0](https://kotlinlang.org/docs/whatsnew24.html) (June 2026) |
| 2026-11-29 | `latest/2026-11-29-context-parameters` | Kotlin 2.4 Stable context parameters: `context(rates: FxRates, audit: AuditLog) quoteTransfer(...)` for an international transfer quote, old explicit-parameter version for comparison (bumps Kotlin 2.4.21, Hilt 2.58 + kotlin-metadata-jvm, ktlint 1.8.0) | [What's new in Kotlin 2.4.0](https://kotlinlang.org/docs/whatsnew24.html) (June 2026) |
