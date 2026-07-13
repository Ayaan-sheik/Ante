# Ante Revamp: Current State

## Repository and platform

GamblingMyTime is a single-module native Android application written in Kotlin. It uses Jetpack
Compose and Material 3 for most UI, Navigation Compose for routing, Room v2 for local data,
DataStore for settings, and coroutines/Flow for state. The current application ID is
`com.ayaan.gamblingmytime`; min SDK is 26 and target/compile SDK is 35.

There is no backend, authentication, account, remote administration, analytics service, device
owner, VPN, browser extension, or cross-device synchronization. Deployment is a normal Android APK.

## Current product

Each selected installed app has a daily base limit. Foreground usage consumes that limit. Blackjack,
coin flip, and roulette wagers add or subtract synthetic minutes. The effective balance is currently:

`base limit + won minutes - lost minutes - whole used minutes`

At zero, an Accessibility-service overlay attempts to cover the selected app until local midnight.

## Relevant implementation

- Entry/navigation: `MainActivity.kt`, `ui/nav/NavGraph.kt`
- Compose UI: `ui/screens`, `ui/components`, `ui/theme`
- Economy: `domain/economy`, `data/repository/EconomyRepository.kt`
- Storage: `data/db`, `data/settings/SettingsStore.kt`
- Tracking: `tracking/UsageTrackingService.kt`, boot/midnight receivers and scheduler
- Permissions: `tracking/PermissionChecker.kt`, `ui/screens/OnboardingScreen.kt`
- Blocking: `enforcement/EnforcementAccessibilityService.kt`
- Games/statistics: `games`, `domain/stats`, `notifications`, `feedback`

## Current UI

The UI is dark-only casino green/gold/red with default Material components, generic stacked cards,
emoji iconography, inconsistent app bars and insets, and a provocative voice. Screens include setup,
dashboard, app picker, casino lobby, three games, wager history, statistics, settings, a guilt-based
uninstall screen, and two separate blocked states.

## Reliability and bypass findings

- Clearing data or uninstalling removes every authoritative record.
- Selected apps and limits can be removed or increased immediately.
- Permission loss only posts a notification; it does not fail closed.
- The declared application-overlay fallback is not implemented.
- Force-stop prevents self-restart until explicit package launch.
- Usage and daily identity rely on editable wall time.
- Foreground event attribution can continue charging the previous app after it backgrounds.
- Long-lived day-specific Flows can remain attached to the previous day.
- Ledger read/modify/write is not transactional and `(packageName, epochDay)` is not unique.
- Room uses destructive fallback and Auto Backup is enabled.
- Tests cover pure game/economy/statistics logic but not services, Room migrations, permissions,
  process death, clock anomalies, Compose UI, or enforcement.

These findings describe an ordinary unmanaged app. Root, safe mode, recovery, data clear, uninstall,
and factory reset remain outside the enforceable boundary.
