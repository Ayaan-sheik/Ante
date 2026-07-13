# Ante

**Set the limit. Honor the commitment.**

Ante is a private-beta Android 10+ screen-time commitment app. The user chooses installed apps,
sets one daily allowance for each, and grants Android's special-access permissions. Optional time
wagers can increase or reduce today's remaining allowance; every wager is confirmed and recorded.

## Protection model

V1 is a normal, unmanaged consumer app. It does not require factory reset, ADB provisioning, a work
profile, kiosk mode, device-owner status, or MDM.

Mandatory protection:

- Usage Access to measure selected foreground apps
- the private-beta Accessibility experiment to present the restriction surface
- display-over-other-apps as a fallback repair/restriction path
- notifications and a foreground tracking service
- boot restoration and continuous permission checks

Battery-optimization exemption is recommended, not required. Ante configures Accessibility with
`canRetrieveWindowContent=false`; it does not inspect screen content. V1 has no backend and uploads
nothing.

If a mandatory permission is missing, Ante gates its own UI, presents repair status through every
remaining path, and does not call protection active. Reached limits have no reset-now or unlock-now
action.

## Policy rules

- A policy revision drafts all app additions, removals, and limit changes together.
- The global policy can be revised at most once per rolling 24-hour period.
- Any monitored usage locks the policy for the current fixed-zone enforcement day.
- Newly added apps import Android's available usage for the current day.
- Active sessions use elapsed realtime; Android UsageStats reconciles service/process gaps.
- Cached policy remains authoritative offline.
- Observed clock anomalies fail closed and block policy changes.

Policy, ledgers, clock checkpoints, tracking sessions, wagers, and audit events live in a
transactional SQLCipher Room database. Its random passphrase is wrapped by Android Keystore.
DataStore contains appearance and feedback preferences only.

## Honest limits

An unmanaged app cannot defeat the device owner. Force-stop prevents self-restart until the package
is opened again. Clearing app data, uninstalling, revoking every permission, safe mode, root,
recovery, and factory reset can bypass or remove Ante. Preserving authority across app-data clear or
reinstall would require a server-backed account or OS device-management privileges; neither is in
V1. Device-owner support is only a possible future optional mode.

## Setup

Ante requires Android 10 or newer. The easiest installation method is Android Studio: open this
repository, connect a phone, select it in the device selector, and press **Run**.

### Install from the command line

1. On the phone, open **Settings → About phone** and tap **Build number** seven times.
2. Open **Developer options**, enable **USB debugging**, and connect the phone with a USB data
   cable.
3. Unlock the phone and accept the **Allow USB debugging** prompt.
4. From the repository root, verify the connection and install the signed debug build:

```bash
ADB="${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb"

"$ADB" devices
./gradlew installDebug
"$ADB" shell am start -n com.ayaan.gamblingmytime/.MainActivity
```

The device should appear as `device`, not `unauthorized`, in the `adb devices` output. You can also
build and install the APK directly:

```bash
./gradlew assembleDebug
"$ADB" install -r app/build/outputs/apk/debug/app-debug.apk
```

Do not install `app-release-unsigned.apk`; it has not been release-signed.

### Android 13+ restricted settings

Android may prevent a sideloaded app from enabling Accessibility. If **Ante protection** is greyed
out, open **Settings → Apps → Ante**, use the three-dot menu, select **Allow restricted settings**,
and return to Ante. Only allow this for a build whose source and developer you trust, because
Accessibility is a sensitive capability.

### Complete protection setup

Open Ante and complete its checklist:

1. Grant **Usage Access**.
2. Enable **Ante protection** under Accessibility.
3. Grant **Display over other apps**.
4. Allow **Notifications**.
5. Optionally configure **Battery resilience** from Android Settings.
6. Keep **Automatic date and time** enabled.
7. Tap **Start protected tracking**.

Then open **Apps**, select the applications to monitor, set their daily allowances, review the
fixed-zone policy, and commit it. Committing locks further policy changes for 24 hours; monitored
usage also locks changes for the current enforcement day.

If installation reports a signature mismatch, remove the older development build and reinstall.
This deliberately erases that installation's local Ante state:

```bash
"$ADB" uninstall com.ayaan.gamblingmytime
./gradlew installDebug
```

## Build and verify

```bash
./gradlew testDebugUnitTest
./gradlew compileDebugAndroidTestKotlin
./gradlew lintDebug
./gradlew assembleDebug assembleRelease
```

Run `./gradlew connectedDebugAndroidTest` with an Android 10+ emulator/device to execute database
migration tests. Device scenarios and their expected classification are in
[`docs/revamp/ENFORCEMENT_THREAT_MODEL.md`](docs/revamp/ENFORCEMENT_THREAT_MODEL.md).
