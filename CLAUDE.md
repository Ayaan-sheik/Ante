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

Not yet built: enforcement (nothing currently blocks a busted app from being used — see Phase 3),
and the casino games themselves (Phase 4). `EconomyRepository.applyWagerResult` /
`.markBusted` exist and are unit-testable via the domain layer but have no caller yet.
