# GamblingMyTime

Native Android app where users gamble their remaining daily screen-time minutes in casino
games (blackjack, coin flip, roulette) to try to win more time before it runs out. Losing a
wager burns minutes faster than just using the app normally, and going bust for the day locks
the monitored apps until midnight. The concept is a deliberately intrusive/aversive intervention
against doomscrolling, dressed up as a casino.

## Environment setup

- JDK 21 is required (system `java` may be newer and will break AGP). Always export:
  ```
  export JAVA_HOME=/home/ayaan/.jdks/jdk-21.0.11+10
  ```
  `org.gradle.java.home` is also pinned to this path in `gradle.properties`, so plain
  `./gradlew` invocations pick it up automatically.
- Android SDK lives at `/home/ayaan/Android/Sdk` (`local.properties`, gitignored, points at it).
  Uses `compileSdk`/`targetSdk` 35, build-tools 35.0.0.

## Build & test

```
JAVA_HOME=/home/ayaan/.jdks/jdk-21.0.11+10 ./gradlew assembleDebug
JAVA_HOME=/home/ayaan/.jdks/jdk-21.0.11+10 ./gradlew test          # unit tests
JAVA_HOME=/home/ayaan/.jdks/jdk-21.0.11+10 ./gradlew connectedAndroidTest  # instrumented, needs device/emulator
```

## Versions

- AGP 8.7.3, Kotlin 2.0.21 (`org.jetbrains.kotlin.plugin.compose` for the Compose compiler), KSP 2.0.21-1.0.28.
- Compose BOM 2024.12.01 + Material3, Navigation Compose 2.8.5.
- Room 2.6.1 (KSP-generated), DataStore Preferences 1.1.1, kotlinx-coroutines 1.9.0.
- `applicationId` / `namespace`: `com.ayaan.gamblingmytime`. `minSdk` 26, `compileSdk`/`targetSdk` 35, JVM target 17.

## Project structure

```
app/src/main/java/com/ayaan/gamblingmytime/
  MainActivity.kt              # Compose entry point, bottom nav shell; starts tracking service + midnight alarm
  ui/theme/                    # Dark-only "casino felt" Material3 theme (green/gold/red)
  ui/nav/                      # NavHost + Destination routes
  ui/screens/                  # Dashboard, AppPicker (+ ViewModels), CasinoLobby, Blocked
  domain/economy/              # Pure-Kotlin economy math: EconomyState, ScreenTimeEconomy
  data/db/                     # Room: AppDatabase, entity/, dao/
  data/repository/             # EconomyRepository (bridges DAOs + domain, owns "today")
  data/settings/                # DataStore-backed SettingsStore (e.g. winnings cap multiplier)
  tracking/                    # UsageTrackingService, PermissionChecker, boot/midnight receivers
  enforcement/                 # EnforcementAccessibilityService (blocking + low-time overlays)
  di/AppContainer.kt           # Manual DI singleton container (no Hilt)
```

## Data model (Room, v2 schema)

- `MonitoredApp(packageName PK, appName, dailyLimitMinutes)` — apps under a screen-time budget.
- `DailyLedger(id, packageName, epochDay, usedSeconds, wonMinutes, lostMinutes, busted)` — per-app/per-day
  accounting. `usedSeconds` (added in v2, replacing `usedMinutes`) carries sub-minute precision from the
  tracking service's ~5s polling; `DailyLedger.usedMinutes` is a derived `get()`. DB upgrades are handled
  with `fallbackToDestructiveMigration()` — no real migration path exists yet.
- `WagerHistory(id, packageName, timestamp, game, wagerMinutes, outcomeMinutes)` — casino wager log.

## Phase status

Phase 1 wired up the project shell, Room skeleton, DataStore settings holder, and placeholder
Compose screens.

Phase 2 (usage tracking & screen-time economy) added:
- `domain/economy/ScreenTimeEconomy` + `EconomyState`: pure Kotlin bankroll math (remaining =
  limit + won − lost − used, floored at zero; busted/canWager; day-rollover via epochDay), unit
  tested in `app/src/test/.../domain/economy/ScreenTimeEconomyTest.kt`.
- `data/repository/EconomyRepository`: Flow-based per-app state for "today", usage accrual,
  wager result application (ready for Phase 4), busted marking. Injectable `java.time.Clock`.
- `tracking/UsageTrackingService`: foreground service (type `specialUse`), polls
  `UsageStatsManager` every ~5s via `UsageEvents`, accrues elapsed foreground time for monitored
  apps, shows a persistent low-priority notification. Falls back to a "grant Usage Access"
  notification when `tracking/PermissionChecker.hasUsageAccess()` is false. Started from
  `MainActivity.onCreate` and `tracking/BootCompletedReceiver` (BOOT_COMPLETED).
  `tracking/MidnightAlarmScheduler` + `MidnightResetReceiver` re-arm an inexact `AlarmManager`
  alarm at local midnight purely to nudge the notification/UI promptly at rollover — the ledger's
  `epochDay` keying is what actually makes a new day start with a fresh bankroll.
- App Picker screen lists launchable apps via `<queries>` (no `QUERY_ALL_PACKAGES`), with search
  and a 5–240-minute (5-min step) limit picker; Dashboard shows live progress bars, remaining
  minutes, and a "BUSTED — back tomorrow" state, both backed by `ViewModel`s reading
  `EconomyRepository` Flows.

Phase 3 (enforcement) added:
- `enforcement/EnforcementAccessibilityService`: listens to `TYPE_WINDOW_STATE_CHANGED`
  (config in `res/xml/accessibility_service_config.xml`, `canRetrieveWindowContent=false` —
  it only ever learns the foreground package). When a monitored app comes to the foreground it
  collects `EconomyRepository.observeEconomyState(pkg)` and, per state, adds a service-owned
  `TYPE_ACCESSIBILITY_OVERLAY` window (classic programmatic Views, not Compose): a full-screen
  black/red block ("YOU'RE BROKE" when `busted`, "TIME'S UP" when remaining hits 0 without a
  bust; countdown-to-midnight + a "Go Home" button = `GLOBAL_ACTION_HOME`, no back/dismiss
  path), or a top-of-screen low-time banner (<=5 min left) whose button deep-links MainActivity
  to the Casino Lobby via `MainActivity.EXTRA_NAVIGATE_TO`. Overlays are removed when the app
  leaves the foreground; events from our own package / repeats from the same package are
  debounced. Busted (gambling loss) vs out-of-time only differ in headline — both hard-block.
- `ui/screens/OnboardingScreen`: start destination whenever
  `PermissionChecker.hasAllEnforcementPermissions()` is false; checklist cards (Usage Access,
  Accessibility service, overlay/"display over other apps" fallback, notifications runtime
  permission, battery-optimization exemption) that re-check on resume and auto-navigate to the
  Dashboard once all granted. `PermissionChecker` gained the corresponding checks + settings
  intents. `UsageTrackingService` posts a high-priority "Enforcement is disabled!" nag
  (channel `enforcement_alerts`) if any of these get revoked later, and clears it on re-grant.
- Manifest: `BIND_ACCESSIBILITY_SERVICE` service declaration + XML meta-data,
  `SYSTEM_ALERT_WINDOW`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.

Enabling the accessibility service on an emulator without clicking through Settings:
```
adb shell settings put secure enabled_accessibility_services \
  com.ayaan.gamblingmytime/com.ayaan.gamblingmytime.enforcement.EnforcementAccessibilityService
adb shell settings put secure accessibility_enabled 1
```

Phase 4 (casino games) added:
- `games/`: pure-Kotlin, injectable-`Random` engines, no Android deps.
  - `Cards.kt`: 52-card deck build/shuffle + `bestHandValue`/`isSoft`/`isBust`/`isBlackjack` (aces
    soften from 11 down to 1 one at a time).
  - `BlackjackEngine.kt`: single deck, no splits, dealer stands on all 17s (hard and soft),
    blackjack pays 3:2 rounded up (`ceil`) in the player's favor, double-down requires bankroll
    >= 2x wager. Rules are split into a pure, directly-testable `BlackjackRules` object
    (`resolveNaturals`/`playDealer`/`resolveShowdown`/`outcomeFor`) so tests don't need to
    reverse-engineer a shuffle seed to script a scenario; `BlackjackEngine` just wires those rules
    to a real shuffled deck.
  - `CoinFlipEngine.kt`: true 50/50 (`Random.nextBoolean`) ladder — win doubles the pot and stays
    active (`ride`/`cashOut` available), one loss zeroes it. `outcomeMinutes` is always net vs. the
    *original* wager, not the pot.
  - `RouletteEngine.kt` / `Roulette` object: European single-zero wheel (`Random.nextInt(37)`).
    One bet per spin: color (1:1), odd/even (1:1), dozen (2:1), straight number incl. 0 (35:1).
    Zero loses every outside bet (color/parity/dozen).
- Winnings cap ("table limit"): `ScreenTimeEconomy.applyWagerResultWithCap` (pure, unit-tested)
  clamps a win so `dailyLimit + wonMinutes - lostMinutes` never exceeds
  `SettingsStore.winningsCapMultiplier * dailyLimit`; losses/pushes are never clamped.
  `EconomyRepository.applyWagerResult` now reads the cap multiplier, applies it, persists the
  *post-clamp* outcome to both the ledger and `WagerHistory`, and returns a `WagerOutcome`
  (applied outcome, whether it was clamped, whether it busted the app) for the calling screen.
  `EconomyRepository` now takes a required `SettingsStore` constructor param.
- `ui/screens/CasinoLobbyScreen`: app-picker cards (name + remaining minutes; busted apps greyed
  out with "You went bust. See you tomorrow.") feeding a game picker; empty state when no app has
  wagerable minutes. Takes an optional preselected package (nav arg `casino_lobby?pkg={pkg}`) so
  the low-time overlay banner's "Feeling lucky?" button lands with the right app already chosen —
  `MainActivity.EXTRA_NAVIGATE_PACKAGE` carries the package name alongside the existing
  `EXTRA_NAVIGATE_TO` route extra.
- One screen + ViewModel per game (`BlackjackScreen`/`CoinFlipScreen`/`RouletteScreen`, routes
  `blackjack/{pkg}` etc.), all sharing `ui/components/WagerSelector` (slider + 1/5/10/ALL-IN chips,
  bounded by live `remainingMinutes`) and `ui/components/BustInterstitial` (full-screen "YOU WENT
  BUST" shown whenever a settled wager's `WagerOutcome.busted` is true, routing back to Dashboard).
  Each ViewModel calls `EconomyRepository.applyWagerResult` on settle and surfaces a "Table limit
  reached" message when `WagerOutcome.clamped` is true.
- `ui/screens/WagerHistoryScreen` (reachable from a Dashboard button): today's won/lost totals plus
  a full reverse-chronological wager list, backed by `EconomyRepository.observeWagerHistory()` /
  `.observeTodayWagerHistory()` (joins `WagerHistory` with `MonitoredApp` for display names).
- Tests: `app/src/test/.../games/{BlackjackEngineTest,CoinFlipEngineTest,RouletteEngineTest}.kt`
  plus winnings-cap cases added to `ScreenTimeEconomyTest.kt` (73 unit tests total across the
  module). Blackjack tests exercise `BlackjackRules` directly with hand-crafted `Card` lists rather
  than scripting a shuffle; coin flip/roulette tests use a seeded/fixed `Random` for determinism
  and fairness checks.

Not yet built (Phase 5): haptics, taunting notifications, stats/insights, uninstall friction,
custom app icon/branding polish.
