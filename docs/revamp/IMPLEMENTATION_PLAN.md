# Ante V1 Implementation Plan and Status

## Architecture

- Android 10+ phones/tablets; normal unmanaged private-beta install.
- Compose/Material 3 with phone bottom navigation and tablet navigation rail.
- Encrypted Room is authoritative for policy, ledgers, wagers, clock checkpoints, persisted tracking
  session, and protection audit events. DataStore is presentation-only.
- SQLCipher uses a random secret wrapped by Android Keystore AES-256-GCM. Legacy plaintext export is
  atomic and rollback-safe; migrations 1→2→3→4 are explicit.
- Usage accrual, global policy commits, and wager settlement are transactional. Wagers carry a
  stable unique round ID and recorded rule disclosure.

## Milestone 1 — product foundation (implemented)

Deliverables: Ante name/voice, Cappuccino/Mocha/OLED tokens, type and 4dp spacing scale, abstract
launcher mark, shared cards/status/empty states, adaptive shell, Today/Apps/Wager/History/Protection
navigation, Settings entry.

Acceptance criteria:

- No taunts, shame, guilt-based uninstall flow, loss-chasing CTA, or literal casino launcher art.
- All primary screens use the same surfaces, semantic colors, hierarchy, and insets.
- Phone and ≥840dp layouts remain navigable; theme and reduced motion persist.

Verification: `./gradlew lintDebug assembleDebug`

## Milestone 2 — policy and persistence (implemented)

Deliverables: one global draft/commit boundary; rolling 24-hour mutation cooldown; current-day usage
lock; fixed enforcement zone; new-app usage import; retired policies retain history; SQLCipher,
Keystore wrapping, rollback conversion, unique ledger key, schema migrations.

Acceptance criteria:

- Add/change/remove cannot bypass the same global eligibility rule.
- Confirmation states 24-hour/day locks, fixed zone, and usage import.
- No authoritative policy or usage state is editable through DataStore.
- A partial final minute blocks at exact zero and cannot be wagered as a whole minute.
- Legacy whole-minute usage survives migration as seconds; duplicate ledgers aggregate once.

Verification: `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin`

## Milestone 3 — time and tracking (implemented; device scenarios pending)

Deliverables: elapsed-realtime active slices, encrypted persisted foreground checkpoint, boot-aware
attribution, UsageStats reconciliation for process/service gaps, fixed-zone day flows, boot/midnight
restoration, explicit wall-clock broadcast checks, 24 coherent-hour anomaly recovery.

Acceptance criteria:

- Wall-clock edits do not change active-session elapsed duration.
- Elapsed values are never compared across boots.
- Long process gaps are capped for direct attribution and restored from Android UsageStats.
- Clock anomaly blocks policy changes/wagers and keeps selected apps behind repair restriction.
- The foreground tracker returns `START_STICKY` and boot receiver restarts it when Android permits.

Verification: `./gradlew testDebugUnitTest`; emulator scenarios for service kill, UI kill, reboot,
clock change, timezone change, and direct restricted-app launch.

## Milestone 4 — permission and enforcement state (implemented; OEM testing pending)

Deliverables: mandatory Usage Access, Accessibility experiment, display-over-apps, notifications,
foreground tracker; advisory battery Settings flow; continuous checks; self-UI gate; high-priority
repair notification; real application-overlay fallback; Accessibility restriction/repair overlay;
protection audit events.

Acceptance criteria:

- Tracking cannot be activated before the four user-granted permissions are ready.
- Revocation removes the “active” claim within one polling interval and opens repair in Ante.
- A reached limit has only a safe Home path; no reset/unlock action exists.
- `canRetrieveWindowContent=false`; overlays and permission copy explain their purpose.
- Battery exemption opens Android Settings and is never represented as mandatory.

Verification: `./gradlew lintDebug assembleDebug`; emulator/device permission-revocation matrix.

## Milestone 5 — Commitment Ledger and wagers (implemented)

Deliverables: Today ledger, global Apps editor, neutral Wager selection, separate confirmation before
deal/flip/ride/spin/double, production CSPRNG, durable disclosed odds/rules, redesigned results,
History/Insights, Protection diagnostics, Settings.

Acceptance criteria:

- Every new stake confirmation shows current whole-minute balance, maximum loss, possible gain,
  rules/odds, immediate settlement, and zero-balance consequence.
- Stable round IDs make repository retries idempotent.
- History retains inactive app names and the rule version/disclosure used at settlement.
- Reduced motion removes the coin animation.

Verification: `./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease`

## Milestone 6 — device acceptance (not executable in this workspace)

Run on at least one AOSP Android 10 emulator, one current Android emulator, and representative OEM
hardware. Execute `./gradlew connectedDebugAndroidTest`, then the adversarial matrix in
`ENFORCEMENT_THREAT_MODEL.md`. Record OEM battery/autostart behavior, Accessibility behavior,
overlay ordering, TalkBack, keyboard/D-pad, 200% font scale, rotation, split screen, and contrast.

V1 is not release-approved until connected migrations and the realistic enforcement scenarios have
been observed. Device-owner or server-backed enforcement remains a separate future architecture.

## Known asset follow-up

The approved Source Sans 3 scale is implemented with the platform humanist-sans fallback, but the
licensed offline font binary is not present in this repository. Bundle the official Source Sans 3
asset before visual release approval; do not replace it with a network-only downloadable font,
because core UI must render predictably offline.
