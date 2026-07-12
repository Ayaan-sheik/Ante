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
  MainActivity.kt              # Compose entry point, bottom nav shell
  ui/theme/                    # Dark-only "casino felt" Material3 theme (green/gold/red)
  ui/nav/                      # NavHost + Destination routes
  ui/screens/                  # Dashboard, AppPicker, CasinoLobby, Blocked placeholders
  data/db/                     # Room: AppDatabase, entity/, dao/
  data/settings/               # DataStore-backed SettingsStore (e.g. winnings cap multiplier)
  di/AppContainer.kt           # Manual DI singleton container (no Hilt)
```

## Data model (Room, v1 schema)

- `MonitoredApp(packageName PK, appName, dailyLimitMinutes)` — apps under a screen-time budget.
- `DailyLedger(id, packageName, epochDay, usedMinutes, wonMinutes, lostMinutes, busted)` — per-app/per-day accounting.
- `WagerHistory(id, packageName, timestamp, game, wagerMinutes, outcomeMinutes)` — casino wager log.

## Phase status

Phase 1 (this scaffold) only wires up the project shell, Room skeleton, DataStore settings
holder, and placeholder Compose screens — no usage tracking, enforcement, or actual casino
game logic yet. Those land in later phases (usage tracking, AccessibilityService-based
enforcement/blocking overlay, and the casino games themselves).
