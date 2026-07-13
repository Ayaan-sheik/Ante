# Ante V1 Enforcement Threat Model

## Boundary

V1 is a normally installed, unmanaged Android 10+ application. It uses user-granted Usage Access,
Accessibility during a private-beta experiment, display-over-apps, notifications, a foreground
service, a boot receiver, and an optional battery-optimization exemption.

Accessibility use is not represented as public Play-policy approval. The app never reads screen
content and configures `canRetrieveWindowContent=false`.

## Required protection state

Usage Access, Accessibility, display-over-apps, notifications, and a running foreground tracker are
mandatory. Battery exemption is advisory. Missing mandatory protection enters repair-required state,
gates Ante, blocks selected apps through every remaining overlay path, and never reports protection
as active.

## Classification

| Scenario | Classification |
|---|---|
| Activity/UI process restart | Prevented by service separation and persisted policy |
| Ordinary service death | Detected and restored; reconcile persisted session and UsageStats |
| Device restart | Detected and restored through boot receiver/checkpoints, subject to OEM limits |
| Revoke one required permission | Detected; repair restriction uses every remaining path |
| Revoke Accessibility and overlay | Detected and honestly reported, but blocking cannot be guaranteed |
| Cache clear | Prevented; authoritative state is not cache |
| Clear ordinary app data | Device owner can erase all V1 local authority; not preventable |
| Preference edit | DataStore is presentation-only; enforcement remains in encrypted Room |
| Direct database/preference tamper without root | Prevented by app sandbox plus SQLCipher/Keystore |
| Remove/re-add app | Prevented; retired policy and daily history remain |
| Repeated limit change | Prevented by global cooldown and usage lock |
| Offline operation | Cached policy remains effective; untrusted mutations are denied |
| Observed wall-clock change | Detected; cached restrictions remain in clock-anomaly state |
| Direct restricted-app launch | Blocked while an overlay path remains active |
| Force-stop | Cannot self-recover until the user explicitly starts the package |
| Uninstall/reinstall | Cannot preserve local authority without server/device management |
| Disable every permission/overlay | Device owner can bypass |
| Safe mode/root/recovery/factory reset | Outside V1 guarantees |
| Go offline | Continues from encrypted cached policy; no server is required |
| Expired authentication/logout-login | Not applicable; V1 has no account or auth session |
| Kill visible Ante activity | Tracker/service and overlay state are independent |
| Kill background service | `START_STICKY` may restore it; UsageStats reconciles gaps, subject to OEM/force-stop |
| Application update | Room migrations preserve policy; connected update test required |
| Unauthorized reset button | Prevented by design; no reset or unlock action exists |
| Start restricted content by notification/deep link | Accessibility/overlay evaluates the foreground package |

## Safety and privacy

Ante must not brick the device, hide persistence, exploit vulnerabilities, prevent system Settings,
collect screen content, upload usage, or claim to resist an authorized owner, administrator, root,
recovery, or wipe. V1 has no backend and stores only enforcement/product data locally.

Device-owner and server-backed authority are possible future modes, not V1 dependencies.

## Device acceptance protocol

For each realistic test, capture permission snapshot, foreground-service notification, ledger before
and after, protection audit event, and whether the restricted package remained covered. Classify the
result as **prevented**, **detected/restored**, **requires server-backed state**, **requires OS device
management**, or **cannot be guaranteed against owner/root/wipe**. Force-stop must be recorded as an
Android platform boundary, not a passed recovery test.
