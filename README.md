# GamblingMyTime

A native Android app that makes you **gamble your remaining daily screen time** to keep using
the apps you're trying to cut back on. Pick which apps to watch and set a daily minute budget for
each. As you use them, minutes burn down. When you're running low, you can walk into the in-app
casino — blackjack, coin flip, or roulette — and wager your remaining minutes for a shot at more.
Win, and you buy yourself extra time. Lose, and you burn through your budget faster than just
scrolling would have. Go bust, and the app is locked out for the rest of the day — hard block, no
snoozing, no "5 more minutes."

It's a deliberately intrusive, slightly obnoxious intervention against doomscrolling, dressed up
as a casino: haptic buzzes on every win/loss, taunting notifications when you're running low or
when you bust, and even a guilt-trip screen if you try to uninstall.

## Screenshots

_(placeholder — add screenshots of the Dashboard, Casino Lobby, a game screen, and the block
overlay here)_

## How it works

1. **Pick apps to monitor** (App Picker) and set a daily minute limit for each.
2. **Use your apps normally.** A foreground service tracks time spent in each monitored app
   against its limit (bankroll = limit + winnings − losses − time used).
3. **Gamble for more time.** From the Casino Lobby, wager minutes on Blackjack, Coin Flip, or
   Roulette. Winning increases your bankroll (up to a configurable "table limit" cap); losing
   decreases it.
4. **Bust = blocked.** If a wager (or plain usage) zeroes out your bankroll for an app, an
   Accessibility-service overlay hard-blocks that app the instant you open it — no dismiss path
   except "Go Home" — until the ledger resets at local midnight.

Along the way: haptic/tone feedback on wins, losses, and busts; taunting notifications when
you're down to your last few minutes, right after a bust, and again each morning with your fresh
bankroll; and a Stats screen showing lifetime and last-7-day totals, biggest wins/losses, bust
counts, and a per-game win-rate table.

## Permissions it needs, and why

| Permission | Why |
|---|---|
| Usage Access (`PACKAGE_USAGE_STATS`) | Lets the foreground tracking service see which app is in the foreground and for how long, to accrue usage against your daily limits. |
| Accessibility service | The enforcement mechanism — draws the hard-block overlay the instant a monitored app comes to the foreground after you've busted or run out of time. Configured with `canRetrieveWindowContent="false"`: it only ever learns *which package* is in front, never what's on screen. |
| Display over other apps (`SYSTEM_ALERT_WINDOW`) | Fallback path for the block/low-time overlays; the Accessibility-service overlay type is primary and doesn't need this, but it's requested for robustness across OEM variants. |
| Notifications (`POST_NOTIFICATIONS`) | The persistent "tracking" notification, enforcement-disabled nags, and taunting notifications. |
| Battery optimization exemption | Keeps the foreground tracking service and midnight-reset alarm reliable on aggressive OEM battery managers. |
| Foreground service (`FOREGROUND_SERVICE`, `specialUse` subtype) | Required to run the usage-polling service continuously while the app isn't in the foreground. |
| Boot-completed | Restarts tracking and re-arms the midnight alarm after a device reboot (neither foreground services nor `AlarmManager` alarms survive one). |
| Vibrate | Haptic feedback (`feedback/GameFeedback`) on wins, losses, busts, and card/spin ticks. |

No `QUERY_ALL_PACKAGES` — the App Picker lists launchable apps via a scoped `<queries>` manifest
declaration instead.

## Build instructions

Requires JDK 21 (a newer system `java` will break AGP):

```
export JAVA_HOME=/path/to/jdk-21
./gradlew assembleDebug
./gradlew test                      # unit tests
./gradlew connectedAndroidTest      # instrumented tests, needs a device/emulator
```

See `CLAUDE.md` for the full project structure, versions, and phase-by-phase build notes.

## Disclaimer

**This is not a real gambling app.** No real money, no in-app purchases, no wagering of anything
but the app's own synthetic screen-time currency. It's a screen-time-management tool that borrows
casino mechanics (and their psychological hooks) to make *losing time to your phone* feel as
consequential as it actually is. If casino imagery/mechanics are a bad fit for you personally
(e.g. a history of gambling problems), this is probably not the screen-time app for you.

## Platform support

Android only (min SDK 26). iOS is future work — the enforcement mechanism here leans hard on
Android's `UsageStatsManager` and `AccessibilityService`, both of which have no direct iOS
equivalent (iOS's Screen Time / Family Controls APIs work quite differently and would need a
substantially different design, likely a Screen Time API extension).
