# Ante V1 UX Requirements

## Product direction

- Public-name candidate: **Ante**
- Tagline: **Set the limit. Honor the commitment.**
- Package/repository identifiers remain unchanged.
- Positioning: self-control and screen-time commitment, not a casino product.
- Keep wagering time as the central mechanic, but remove shame, taunts, loss chasing, near misses,
  fake urgency, insults, and guilt-based uninstall friction.

## Approved direction

Use the **Commitment Ledger** direction: calm, premium, minimal, and authoritative. The primary
hierarchy is protection status, current available time, base limit, used time, earned time, wager
losses, and policy eligibility.

Phone navigation: Today, Apps, Wager, History, Protection; Settings is an app-bar destination.
Tablets use a navigation rail.

## Themes

One Material 3 component system supports three reusable token sets:

- Cappuccino: default warm light theme
- Mocha: warm tonal dark theme
- OLED: true-black dark theme

Use Source Sans 3 Variable, tabular timer numerals, a 4dp spacing foundation, medium-radius tonal
surfaces, semantic red only for critical/blocked states, muted amber for warnings, and desaturated
sage for healthy/success states. Theme changes apply immediately and persist.

The complete approved color, type, spacing, shape, motion, state, and screen specifications are in
`IMPLEMENTATION_PLAN.md`.

## Policy UX

- App configuration changes are drafted and committed as one global revision.
- A global revision is allowed only after 24 trusted hours and only before any active monitored app
  has usage in the current enforcement day.
- Add/change/remove all participate in the same lock.
- Confirmation lists every change, the fixed timezone, imported usage, and the lock consequence.
- Removal retires a policy without deleting history or current-day enforcement state.
- There is no reset-usage, unlock-now, or emergency bypass action.

## Wager UX

Before every deal, spin, flip, ride, or double-down, disclose stake, applicable probability/rule,
maximum loss, possible gain, current available time, and zero-balance consequence. Require a separate
confirmation. Results use neutral language; Done is primary and no loss-chasing prompt appears.

## Accessibility

- TalkBack semantics and meaningful traversal order
- 48dp minimum targets
- 200% font-scale resilience
- Keyboard/D-pad navigation
- No information communicated by color alone
- Reduced-motion mode and system animation-scale support
- Responsive phone/tablet, portrait/landscape layouts
- Contrast tests for every theme and semantic component state
