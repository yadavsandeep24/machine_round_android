# Latest feature: Context parameters, now Stable (Android / Kotlin, Kotlin 2.4.0, June 2026)

## What's new

Kotlin 2.4.0 made **context parameters** Stable. You no longer need the `-Xcontext-parameters` compiler flag.

A context parameter is a dependency a function needs from the *caller's scope*, declared before the function:

```kotlin
context(rates: FxRates, audit: AuditLog)
fun quoteTransfer(send: Money, payout: Currency): QuoteResult
```

- The caller supplies it implicitly: an implicit receiver (`with(rates) { ... }`) or the caller's own context parameter.
- It flows down the call chain. A function with `context(rates: FxRates)` can call another function that needs `FxRates` without passing anything.
- Inside the function it has a name (`rates`), so there is no `this@FxRates` ambiguity.
- Kotlin 2.4 also adds *explicit context arguments* at call sites. This branch uses the classic `with(...)` style.

They replace the old experimental **context receivers** (`context(FxRates)`), which are deprecated in favour of context parameters.

Sources:
- [What's new in Kotlin 2.4.0](https://kotlinlang.org/docs/whatsnew24.html) — kotlinlang.org, June 2026 (context parameters Stable).
- [Kotlin 2.4.0 Released](https://blog.jetbrains.com/kotlin/2026/06/kotlin-2-4-0-released/) — Kotlin blog, June 2026.
- [Context parameters](https://kotlinlang.org/docs/context-parameters.html) — Kotlin docs.
- [Kotlin 2.4.20 Released](https://blog.jetbrains.com/kotlin/2026/09/kotlin-2-4-20-released/) — Kotlin blog, Sep 2026 (this branch uses 2.4.21).

## Why it matters

- Cross-cutting dependencies (exchange rates, an audit log, a clock, a logger, feature flags, a transaction scope) end up in every signature. That is **parameter drilling**: functions accept values only to forward them.
- Context parameters keep business functions short and still explicit: the dependency is in the signature, the compiler checks it, and the caller decides which implementation is in scope.
- They are great for small, pure domain code: money conversion, validation, DSL builders, test fixtures.
- Use them for: a few stable, scope-like dependencies used by many functions.
- Do not use them for: replacing Hilt (wiring still belongs in DI), ordinary inputs (amount, currency stay normal parameters), or long lists of contexts (a sign the function does too much).

## Before vs after

```kotlin
// Before: drill every dependency through every call
fun quoteTransferLegacy(send: Money, payout: Currency, rates: FxRates, audit: AuditLog): QuoteResult {
    val receive = net.convertToLegacy(payout, rates)   // forward by hand
    audit.record("quote.ok ...")
    ...
}
quoteTransferLegacy(send, Currency.USD, rates, audit)
```

```kotlin
// After (Kotlin 2.4, Stable): declare once, flows down automatically
context(rates: FxRates)
fun Money.convertTo(target: Currency): Money? = ...

context(rates: FxRates, audit: AuditLog)
fun quoteTransfer(send: Money, payout: Currency): QuoteResult {
    val receive = net.convertTo(payout)                 // `rates` comes from this function's context
    audit.record("quote.ok ...")
    ...
}

with(rates) { with(audit) { quoteTransfer(send, Currency.USD) } }
```

## How this branch uses it

A "Send money abroad" screen: type an INR amount, pick USD / EUR / GBP / AED, see the fee, rate and what the receiver gets. Every quote decision goes to an audit log.

- `app/src/main/java/com/example/starter/feature/remittance/QuoteEngine.kt` — the core: `context(rates: FxRates) Money.convertTo()` and `context(rates: FxRates, audit: AuditLog) quoteTransfer()`.
- `.../remittance/LegacyQuoteEngine.kt` — the "before": the same logic with explicit `rates` / `audit` parameters.
- `.../remittance/Money.kt` — `Money` in minor units, parsing, `FxRates` / `AuditLog` fun interfaces, `FeePolicy`, `QuoteResult`.
- `.../remittance/RemittanceViewModel.kt` — Hilt injects `FxRates` and `AuditLog`; the ViewModel brings them into scope once with `with(rates) { with(audit) { ... } }`.
- `.../remittance/RemittanceScreen.kt` — Compose UI: amount field, currency chips, quote card.
- `.../remittance/RemittanceModule.kt` — Hilt bindings: demo rate table and a Timber audit log.
- `app/src/main/java/com/example/starter/navigation/AppNavHost.kt` — home route is now the remittance screen.
- `app/src/test/.../remittance/QuoteEngineTest.kt` — fees, half-even rounding, minimum, unsupported corridor, swapping the context, and old vs new giving identical results.
- `app/src/test/.../remittance/RemittanceViewModelTest.kt` — quotes on input and currency change, invalid input, auditing.

## Interview talking points

- "Context parameters are compile-time, scoped dependencies. The signature says what the function needs; the caller's scope provides it. No service locator, no globals."
- "They flow: `quoteTransfer` needs `FxRates`, and calls `convertTo`, which also needs it. Nothing is forwarded by hand."
- "I keep Hilt for wiring. The ViewModel gets dependencies by constructor injection and opens the context once. The domain functions have no DI annotations and are trivial to test."
- "Testing is just a different scope: `with(fakeRates) { with(recordingAudit) { quoteTransfer(...) } }`. One test swaps in promo rates without touching any call site."
- "Money stays in `Long` minor units; conversion uses `BigDecimal` with `HALF_EVEN` rounding, the usual choice in finance."
- "They replace context receivers. Named context parameters remove the `this@Type` ambiguity, and Stable means no opt-in flag in production code."

**Likely follow-ups**

1. *How is this different from an extension receiver?* — A function has one extension receiver and it becomes `this`. Context parameters can be several, are named, and do not change what `this` means. Use the receiver for the main subject (`Money.convertTo`), contexts for the environment (`FxRates`).
2. *Is this just a hidden global?* — No. It is in the signature and checked by the compiler. If no `FxRates` is in scope, the call does not compile. A global or service locator would fail at runtime.
3. *Java interop?* — Context parameters compile to ordinary leading parameters, so Java callers pass them explicitly. Do not expose them on public APIs meant for Java or for other teams without thinking about binary compatibility.

## Gotchas and compatibility

- **Versions**: Kotlin 2.4.0+ for Stable context parameters (2.2–2.3 needed `-Xcontext-parameters`). Works on any Android API level; it is a compiler feature.
- **Dependency bumps in this branch** (all in `gradle/libs.versions.toml` / `app/build.gradle.kts`):
  - Kotlin `2.1.0` → `2.4.21`; KSP `2.1.0-1.0.29` → `2.3.7`; Hilt `2.54` → `2.58`; ktlint `1.4.1` → `1.8.0`.
  - Added `org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.21` to `ksp` and `annotationProcessor`: Hilt 2.58 ships a metadata reader that stops at Kotlin 2.3 ("Provided Metadata instance has version 2.4.0"). Newer releases did not work with this repo's AGP 8.7.3: Hilt 2.60.1 requires AGP 9, and KSP 2.3.14 failed with a missing AGP API. Upgrading AGP was out of scope for this branch.
  - `kotlinOptions { jvmTarget }` → `kotlin { compilerOptions { jvmTarget } }` (the old DSL was removed in Kotlin 2.3).
  - `@StringRes` on a constructor property → `@param:StringRes` (same fix as the Kotlin 2.3 branch; avoids the annotation use-site warning).
  - ktlint 1.4.1 cannot parse `context(name: Type)`; 1.8.0 can. `ktlintFormat` also added blank lines in `ui/theme/Theme.kt` for a newer rule.
- **Gradle**: KGP 2.4 warns that Gradle 8.11.1 is deprecated (Kotlin 2.5 will need Gradle 8.14.4+). Not upgraded here.
- **Do not overuse**: two or three contexts at most. More than that usually means a missing abstraction.

## Run it

```bash
git checkout latest/2026-11-29-context-parameters
./gradlew testDebugUnitTest
./gradlew ktlintCheck detekt
./gradlew installDebug
```
