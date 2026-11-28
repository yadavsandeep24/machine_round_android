# Latest feature: Explicit backing fields (Android / Kotlin, Kotlin 2.3.0 Experimental → Stable in Kotlin 2.4.0)

## What's new

Kotlin lets a property declare its own backing field with a different (more specific) type:

```kotlin
val state: StateFlow<UiState>
    field = MutableStateFlow(UiState())
```

Outside the class, `state` is a read-only `StateFlow`. Inside the class, the compiler smart-casts it to `MutableStateFlow`, so you can write `state.value = ...` or `state.update { }`. You no longer need the `_state` / `state` pair.

- Introduced as Experimental in Kotlin 2.3.0 (flag `-Xexplicit-backing-fields`): [What's new in Kotlin 2.3.0](https://kotlinlang.org/docs/whatsnew23.html) and [Kotlin 2.3.0 Released](https://blog.jetbrains.com/kotlin/2025/12/kotlin-2-3-0-released/) (16 Dec 2025).
- Promoted to Stable in Kotlin 2.4.0, no flag needed: [What's new in Kotlin 2.4.0](https://kotlinlang.org/docs/whatsnew24.html) and [Kotlin 2.4.0 Released](https://blog.jetbrains.com/kotlin/2026/06/kotlin-2-4-0-released/) (June 2026).
- Design document: [KEEP / KT-14663](https://youtrack.jetbrains.com/issue/KT-14663).

This branch uses Kotlin **2.3.21** (the newest Kotlin cached on this machine), so it turns the feature on with the compiler flag.

## Why it matters

- The "backing property" pattern (`private val _x` + `val x get() = _x`) is in almost every ViewModel and repository. It doubles the declarations and it is easy to write to the wrong one.
- With an explicit backing field there is one name. The public type is still read-only, so callers cannot mutate it by accident.
- Use it when the stored type is a mutable subtype of the exposed type: `MutableStateFlow` → `StateFlow`, `MutableList` → `List`, `MutableMap` → `Map`, `MutableSharedFlow` → `SharedFlow`.
- Do not use it when you want a real defensive barrier. The getter returns the field object itself. A caller can still cast it. If that matters (a public SDK API), keep `asStateFlow()` / `toList()`.
- Do not use it for `Channel` → `Flow` (`receiveAsFlow()` creates a new object, it is not a subtype relation).

## Before vs after

```kotlin
// Before: two declarations, underscore convention
private val _state = MutableStateFlow(initialState)
val state: StateFlow<S> = _state.asStateFlow()
protected fun setState(reducer: S.() -> S) = _state.update(reducer)

// After (Kotlin 2.3 + flag, Kotlin 2.4 stable): one declaration
val state: StateFlow<S>
    field = MutableStateFlow(initialState)
protected fun setState(reducer: S.() -> S) = state.update(reducer) // smart-cast inside the class
```

```kotlin
// Before
private val _history = mutableListOf<String>()
override val history: List<String> get() = _history

// After
override val history: List<String>
    field = mutableListOf()
```

## How this branch uses it

A "split the bill" screen: enter a total, add friends, see equal shares in paise (leftover paise go to the first people, so shares always add up), share the result.

- `app/src/main/java/com/example/starter/core/mvi/MviViewModel.kt` — the shared MVI base now exposes `state` with an explicit backing field (no `_state`).
- `app/src/main/java/com/example/starter/feature/splitbill/SplitLedger.kt` — `ExplicitFieldLedger` (new way) and `BackingPropertyLedger` (old way) implement the same interface.
- `app/src/main/java/com/example/starter/feature/splitbill/SplitBillViewModel.kt` — MVI ViewModel; parses money into minor units and copies the ledger's live view into immutable state.
- `app/src/main/java/com/example/starter/feature/splitbill/SplitBillScreen.kt` — Compose UI (stateless screen + route that handles the share effect).
- `app/src/main/java/com/example/starter/navigation/AppNavHost.kt` — home route now shows the split-bill screen.
- `app/build.gradle.kts` — adds `-Xexplicit-backing-fields`.
- `app/src/test/.../splitbill/SplitLedgerTest.kt` — one parameterized spec run against both ledgers (old vs new).
- `app/src/test/.../splitbill/SplitBillViewModelTest.kt` — ViewModel behaviour, effects (Turbine) and the "it is the same object" trade-off.

## Interview talking points

- "Explicit backing fields remove the `_state` / `state` boilerplate. The property has a public type and a private field type, and inside the class the compiler smart-casts to the field type."
- "It is a compile-time visibility tool, not a runtime copy. The getter returns the same `MutableStateFlow`. `asStateFlow()` wraps it in a read-only object, which stops downcasting. For app code I prefer the shorter form; for a public SDK I would keep the wrapper."
- "The smart cast only works where the field is visible, so inside the declaring class. A subclass sees only `StateFlow`, which is why the base class still offers `setState`."
- "Exposed collections are live views. I copy them (`toList()` / `map`) before putting them in UI state, so Compose gets a new, immutable value and recomposes correctly."
- "Money is kept in minor units (`Long` paise) and the remainder is distributed deterministically, so the sum of shares always equals the bill."
- "It was Experimental in 2.3 and became Stable in 2.4, so on 2.3 you need a compiler flag. I check that the linters (ktlint, detekt) and Android Studio understand the syntax before adopting it in a team."

**Likely follow-ups**

1. *Can I use it with `var`?* — The feature targets `val` with an initializer; the field type must be a subtype of the property type. For `var` with custom setters, keep a normal backing property.
2. *Does it change the bytecode or Java callers?* — Java sees the getter with the public type (`StateFlow`). The field is private. No extra wrapper object is created.
3. *Why not just `private set`?* — `private set` only stops reassignment of the reference. It does not hide mutating methods. A `MutableStateFlow` with `private set` is still mutable from outside through `.value`.

## Gotchas and compatibility

- **Kotlin**: 2.3.0+ with `-Xexplicit-backing-fields` (Experimental), 2.4.0+ Stable without the flag. Remove the flag when you upgrade to 2.4.
- **Runtime**: compiler-only feature. Works on any Android API level (this app: minSdk 24).
- **Tooling**: ktlint 1.4.1 and detekt 1.23.7 (this repo's versions) accept the syntax. Some IDE versions may still mark it Experimental.
- **No defensive copy**: the exposed object is the field itself (see `SplitLedgerTest` "live view" test and `SplitBillViewModelTest` cast test).
- **Dependency bumps in this branch** (same as `latest/2026-11-27-kotlin-time-clock`): Kotlin 2.1.0 → 2.3.21, KSP 2.1.0-1.0.29 → 2.3.7, Hilt 2.54 → 2.58. Kotlin 2.3 removed `kotlinOptions.jvmTarget`, so `app/build.gradle.kts` uses `kotlin { compilerOptions { ... } }`. `UiText.Res` uses `@param:StringRes` (Kotlin 2.3 annotation target warning).

## Run it

```bash
git checkout latest/2026-11-28-explicit-backing-fields
./gradlew testDebugUnitTest
./gradlew ktlintCheck detekt
./gradlew installDebug
```
