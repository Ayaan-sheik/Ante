# Ante repository guide

Native Kotlin Android application using Jetpack Compose, Material 3, Room/SQLCipher, DataStore,
coroutines, a foreground service, Usage Access, and an Accessibility enforcement experiment.

## Source map

- `data/db`: encrypted Room schema, explicit migrations, Keystore-wrapped database secret
- `data/repository`: transactional economy, global policy, and clock-integrity boundaries
- `domain`: pure economy, policy, statistics, time, and protection rules
- `tracking`: foreground service, UsageStats reconciliation, boot/midnight/time receivers
- `enforcement`: Accessibility and application-overlay restriction/repair surfaces
- `games`: pure wager engines with production CSPRNG and injectable test randomness
- `ui`: Ante themes, reusable components, navigation, screens, and ViewModels
- `docs/revamp`: current-state analysis, UX contract, threat model, and implementation plan

## Invariants

- Do not mutate monitored apps outside `PolicyRepository.commit`.
- Do not put authoritative policy, time, usage, or recovery state in DataStore.
- Use elapsed realtime for active-session duration; wall time only identifies the fixed-zone day and
  is checked against persisted evidence.
- Keep policy commits, accrual, and wager settlement transactional.
- Every wager settlement has a stable round ID and recorded rule disclosure.
- Missing mandatory protection fails closed while leaving Android Settings and legitimate device
  recovery accessible.
- Never claim resistance to force-stop, clear-data, uninstall, safe mode, root, recovery, or wipe on
  an unmanaged device.

## Verification

```bash
./gradlew testDebugUnitTest compileDebugAndroidTestKotlin lintDebug assembleDebug assembleRelease
```

Connected migration and adversarial lifecycle tests require an emulator or physical device.
