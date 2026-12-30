# Sentinel 2.1 coverage by worldw1

## What's new in 2.2.0

**Review priority.** Use `/sus why Alex` or Shift-left-click a player in `/sus gui` to see the admission threshold, qualifying bursts, evidence groups, latest signal and held events. The spyglass combines a crystal, anchor or utility filter with search and assignment filters. Shift-right-click to claim an unassigned player or release your own assignment. Claiming requires check and moderator access. It cannot overwrite another reviewer.

**Fight timing.** The current fight and at least one previous fight must each meet the configured match percentage with at least three matches. The rolling window and current streak must also qualify. A long first fight cannot compensate for an inconsistent second one. This affects FightSeries checks only. It does not change Grim movement enforcement or TotemGuard refill checks.

| Silent rule | First interval | Second interval |
| --- | --- | --- |
| CrystalPhasePair | Confirmed blast to replacement placement | Placement to confirmed hit |
| AnchorPhasePair | Placement to charge | Charge to trigger |
| SafeAnchorPhasePair | Placement to cover | Cover to trigger |

The first interval is grouped into bands using fight-review.width-micros. The second must repeat within the configured width for the same action and first band. Tick alignment in either interval counts toward the 90% suppression threshold. These three additions default to Shadow Mode. They do not independently punish players.

### New manual checks

Use the Timing audits menu under the investigation spyglass or run `/sentinel check Alex MODE`. Each is passive and lasts 90 seconds at 20 TPS. It uses up to 160 recent eligible samples per series.

- **phasepairs** reports both interval medians and the number of tick-aligned pairs. A median is a summary, not a reconstruction of a single action.
- **drift** compares early and late timing medians after at least 12 samples. The middle observation is omitted when the count is odd.
- **spacing** compares consecutive action gaps in server ticks within each fight. A repeated gap is common in tick-driven gameplay.

### Account and VPN review

With sentinel.alt, use `/sentinel alt Alex Sam` to compare two distinct retained accounts. Results show the number of shared networks, distinct common UTC dates and networks that individually reached alt.min-shared-days. Dates do not prove simultaneous play. Optional ban hints now have a per-player cooldown set by alt.hint-cooldown-minutes, default 60. Shared networks never increase combat priority.

Use `/sentinel vpnfeed` or the map in /sus gui to compare the active VPN list against the packaged snapshot for visible players. This shows list membership changes, with exceptions explained separately. It does not kick anyone. It also shows feed status and merged range counts. Downloaded IPv4 and IPv6 coverage must each stay between half and twice the bundled address count. This is a size safeguard, not a guarantee of list accuracy. Invalid downloads keep the previous list. Invalid caches fall back to the packaged snapshot at startup.

## Timing audits introduced in 2.1.9

Open `/sus gui`. The hopper cycles through all, priority, watched, assigned to you, unassigned and stable connections. Right click to cycle back. The clock switches between priority and newest. Search with `/sus gui Alex`. If the player in a slot changes while you click, select them again.

**Transition checks.** AnchorToCrystal measures time from a trigger to the placement of the next confirmed crystal, grouped by hit interval. CrystalToAnchor measures time from a confirmed blast to the placement of the next completed anchor, grouped by cover order. Both use the combat event stream and start in Shadow Mode. Neither issues automatic punishment. Grim handles movement and TotemGuard retains refill analysis.

Fight-series timing reviews require two fights with at least three matching samples each and a current streak of at least three. Windows dominated by tick timing stay out of fight-series notifications. Five-second review bursts count once in the queue. The underlying event log still includes individual events. These are review criteria, not proof of automation.

### Passive timing audits

Use `/sentinel investigate Alex`, open the spyglass and select Timing audits. Or run `/sentinel check Alex MODE` with one of these modes. Each lasts 90 seconds at 20 TPS. Reports cover up to 160 eligible observations per series during that interval.

| Mode | What to check |
| --- | --- |
| tickgrid | Share of intervals within 1.5 ms of a 50 ms boundary. At 90% or more, tick timing dominates. |
| fightcheck | Number of fights and how many supplied at least three observations. This counts samples, not confirmed matches. |
| spread | Median and middle half of crystal, anchor and covered-anchor timings. Fewer than ten samples are labelled small. |
| holds | Ticks excluded for connection issues, grouped actions, context or server load. |

### Connection audits

Use `/sentinel vpnaudit` or the shield in /sus gui with sentinel.alt. It previews listed VPN denials for visible online players without kicking anyone. /sentinel vpncheck Alex explains exceptions. /sentinel vpn reports simulated denials, source and cache download time when available. A cache over 48 hours old is marked stale.

Merge these options into config.yml and run /sentinel reload.

```yaml
vpn:
  audit-only: false
alt:
  min-shared-days: 2
  shared-network-size: 5
```

Set audit-only to true with vpn.enabled true to count would-be denials while permitting VPN joins. Other login rules, including connection caps, remain independent. The bundled list is a snapshot. Audit mode cannot identify unlisted VPNs.

With alt.ban-alerts enabled, a private hint requires the same network on at least two common UTC dates by default. Five or more accounts on that network suppress the hint. Reconnecting on one day counts once. Older records supply only their last known date until new visits accumulate. /sentinel alt Alex shows shared dates as a count. Dates do not establish simultaneous play or common ownership. No network information contributes to combat priority.

## Staff review queue

Run `/sus gui` to see visible online players. Filter names with `/sus gui Alex`. The grid refreshes every second. Hover for counts, assignment, ping and timing distribution. Left click to investigate with sentinel.check or right click for history. The queue requires sentinel.sus, the review role or administrator access. Use /sentinel sus if another plugin owns /sus.

| Task | Command |
| --- | --- |
| Recent suspects including offline players | `/sus all 2` for page two, or `/sus` for online only |
| Track a player until removed | `/sus watch Alex` and `/sus unwatch Alex` with moderator access |
| Recent UTC activity and session comparisons | `/sus history Alex` or `/sentinel inspect Alex` |
| Browse the event timeline | `/sentinel replay Alex 180` within the event cap |
| Active timed observations and online assignments | `/sentinel staff` with sentinel.check |
| Export the timeline, session summaries and case evidence | `/sentinel evidence Alex export` with moderator access |
| Check mean and peak processing times for sampled fight rules | `/sentinel performance` |
| Compare staff-confirmed and dismissed results | `/sentinel accuracy` with moderator access |
| List shared networks or check one connection | `/alts 2` for page two or `/sentinel vpncheck Alex` with sentinel.alt |

A review or three separate progress bursts qualifies by default. Events within five seconds count as one burst. Priority requires at least two groups among crystal, anchor and utility actions in separate bursts. Ties use review burst count then recency. Entries expire after flags.active-minutes (10 by default). Watched players get a persistent marker and eligible staff can receive extra notices at most once per 15 seconds. Watching does not raise priority.

Routed Grim, airborne Simulation and totem signals, network matches, silent samples and login refusals do not add priority. New events during poor connection quality, grouped packets or server lag are marked held in /flags and excluded from the queue. This filter does not change existing alerts or enforcement. Keep flight.kick false when Grim handles movement enforcement. TotemGuard retains refill checks.

Timing heatmaps show six 50 ms bins ending in 250+ ms. Compare current means with up to ten previous session means per action, saved after at least three samples. Staff feedback is a proportion of labelled results, not a measured cheat detection rate. None of these tools automatically punish suspects.

### Optional settings

Merge into the existing sections of config.yml. Reload with /sentinel reload. The competitive queue uses five bursts, casual uses three and custom uses minimum-bursts. Profiles only change queue admission. Discord priority notices use the combat route.

```yaml
sus:
  profile: custom
  minimum-bursts: 3
  discord: false
vpn:
  auto-update: false
alt:
  max-connections: 0
  ban-alerts: false
```

When enabled, the server downloads the two VPN-only lists from X4BNet over HTTPS once a day. It validates the ranges before replacing the local cache. Failed updates keep the previous list and retry after an hour. No player address is sent. A positive connection limit caps simultaneous logins from one public address. VPN exceptions bypass that cap. Verify forwarding before enabling it. Ban-link alerts privately inform sentinel.alt staff when a joining account shares a retained address with a banned account. They never trigger a ban.

## Login checks and staff flags

**Upgrade notice** — VPN blocking and shared-network history are enabled by default. Verify that Paper sees each player's real address before deployment. Behind a proxy, restrict backend access and use authenticated forwarding. A shared proxy address can lead to mass blocking or misleading links. Set vpn.enabled and alt.enabled to false until forwarding is correct.

| Command | What staff see |
| --- | --- |
| `/sentinel vpn` | Blocking status and VPN refusals since startup |
| `/sentinel alt Alex` | Up to 30 other accounts that shared an exact public address with Alex, including offline records |
| `/flags` or `/flags newest Alex` | Latest eight events, timestamps, check names and counts |
| `/flags active` | Counts grouped by account name, check and category in the last ten minutes |
| `/flags all Alex 2` | Page two of Alex's retained history. Omit Alex for everyone |
| `/flags types 2` | Page two of the registered check catalogue |

Use /sentinel flags if another plugin owns /flags. Use /flags all player 123 for a numeric name. Grant sentinel.flags or the review role for flag history. Grant sentinel.alt separately for account links and VPN status. Operators and Sentinel administrators can use both. Results go only to the requester.

History starts at installation. It keeps up to 2,000 progress, review and VPN refusal events for 30 days. Counts cover the selected window, including repeated notifications. Active means recent, not confirmed cheating. Manual observations and silent Shadow Mode samples stay separate. The refusal counter includes bursts beyond the bounded 128-entry pending log.

### Configuration

Merge these sections into plugins/Sentinel/config.yml and run /sentinel reload.

```yaml
vpn:
  enabled: true
  message: "VPN network detected. Disconnect your VPN or contact staff."
  allow-ranges: []
  extra-ranges: []
  exempt-uuids: []
alt:
  enabled: true
  days: 30
flags:
  active-minutes: 10
```

Sentinel compares public addresses against a bundled [X4BNet VPN list](https://github.com/X4BNet/lists_vpn) locally. It uses the VPN-only IPv4 and IPv6 snapshot, not the broader datacenter list. Its MIT notice and upstream attribution are in src/main/resources/vpn-networks.txt. The bundled list is used unless optional background updates are enabled. Unknown exits can pass and reassigned addresses can match incorrectly. No provider gets player addresses.

For a mistaken block add the verified account UUID to exempt-uuids on authenticated servers or a narrowly scoped numeric address or CIDR to allow-ranges. Allow rules take priority. Use extra-ranges to supplement the snapshot. Example on staging only — add the tester's public IP to extra-ranges, reload and reconnect, then remove the test entry and reload. Already connected players are unaffected.

Only successful joins create alt records. Sentinel stores up to five keyed address fingerprints per UUID, with last-seen times and the latest username. Retention is configurable from 1 to 90 days. Keep network.key and counts.yml private and inform players about this processing. Disabling alt stops collection and lookups. Old entries expire on schedule. Households, campuses and shared carriers can match. A link alone never causes a kick or ban.

## Shadow Mode 2.0

Run `/sentinel shadow dashboard` or `/sentinel cases`. Select a player and open the spyglass. The queue shows visible online players with pending counts and staff assignments. The archive holds up to 500 cases across the server for up to 30 days. Each stores up to 40 preceding events. Live timelines are server events, not video.

| Staff task | Command |
| --- | --- |
| Read case history | `/sentinel shadow history Alex` or `/sentinel evidence Alex` |
| Inspect a saved case | `/sentinel shadow case SNT-1` |
| Label a case once | `/sentinel shadow case SNT-1 valid` or replace valid with false |
| Select a live timeline | `/sentinel replay Alex 30`, 60 or 120 |
| Compare earlier and new rules | `/sentinel shadow versions Alex` |
| View current and previous session | `/sentinel compare Alex` |
| Preview a 75-sample minimum | `/sentinel shadow simulate 75` |
| Seven-day summary or anonymous totals | `/sentinel shadow weekly` or `/sentinel shadow export` |
| Check processing time and server heap use | `/sentinel performance` |
| Write a player report | `/sentinel report Alex` |

Use sentinel.check for observation. Add sentinel.moderate for feedback, simulation and exports. Only administrators can change modes. Right click the same rule twice to confirm. Use the case ID when reviewing older alerts.

### Passive checks

Run `/sentinel check Alex MODE`. Use crystaldeep for placement and break cycles, anchordeep for charge and detonation, hotbarpattern for swaps, recoverydeep for interruptions, reactiondeep for defensive responses, consistencydeep for repeated intervals, networkdeep for connection quality or compare for earlier session context. These run for one minute at 20 TPS. Session counts events for 30 minutes with a rolling ten-minute timing view. Forensic watches ten minutes. Safeanchor and defensive remain available. Stop with `/sentinel check Alex stop`.

### Configure review alerts

Merge these options into the existing shadow-mode section in config.yml. Restart after editing. Existing installations can keep minimum or override it with minimum-samples.

```yaml
shadow-mode:
  enabled: true
  minimum: 100
  history-days: 30
  case-cap: 500
  timeline-cap: 2048
  auto-pause: true
  discord: false
  checks:
    CrystalPredictC: shadow
    AnchorMacroC: shadow
```

The 20 additions default to shadow even on upgraded servers. Per-rule shadow, review and disabled override the fallback for older Shadow Mode rules. Review permits local staff alerts. Enable discord separately for the combat webhook. Use /sentinel test for a test message. The new rules cannot punish players. Grim retains movement and packet enforcement. TotemGuard pauses inventory sync and refill analysis.

A qualifying window requires at least two fights with three matches each. One primary case is retained per player per fight with a 1,200-tick cooldown. Related signals share the case. An early silent result can suppress a later notification in that fight. Recovery observations and windows with at least 90% of intervals within 1.5 ms of a 50 ms tick boundary stay out of alerts. The simulator only applies sample thresholds to retained primary cases. It cannot estimate accuracy or reconstruct discarded events.

After at least ten ratings, a dismissal share of 50% or above pauses notifications on the next dismissal. Review the evidence and confirm a mode change to reset the pause. Rating totals persist. Fight sampling pauses above 48 MSPT or below 18 TPS. The case and event limits bound retained counts, not JVM memory. Session summaries and ratings are separate from expiring cases.

### 2.1.6 observations

- **CrystalPredictC** — Placement to confirmed attack by preceding action
- **CrystalReplaceB** — Same-base replacement by health band
- **CrystalChainC** — Explosion to next confirmed hit by placement interval
- **CrystalRecoveryB** — Denied placement to accepted placement by combat action
- **CrystalTargetSync** — Opponent change to placement
- **AnchorMacroC** — Charge and detonation timing by slot
- **AnchorChainB** — Successive detonations by cover use
- **SafeAnchorB** — Cover placement by side and charge order
- **AnchorRecoveryB** — Interrupted anchor placement by combat action
- **AutoObsidianC** — Base to placement by attack interval
- **AutoWebC** — Movement to web by distance band
- **AutoGapC** — Incoming damage to apple consumption by health
- **AutoShieldC** — Weapon to shield input by health
- **CombatSequenceC** — Four successive combat actions
- **HotbarPatternB** — Four hotbar slots by combat action
- **AutoPearlB** — groups the existing damage response by damage source.

### Existing observations

Open `/sentinel investigate Alex` and click the head or spyglass. The new rules collect local evidence by default. They never add violations or punish players. Existing checks keep their own settings.

- Run `/sentinel check Alex MODE` with prediction, replacement, macro, swap, pearl, shield, itemuse, interruption, consistency, forensic. Forensic watches ten minutes at 20 TPS. The others run for 15 seconds. Stop early with `/sentinel check Alex stop`. Interruption and consistency reuse existing observations. Itemuse includes repair timing alongside the existing AutoMendB check.
- Use `/sentinel health` for TPS and integrations. Use `/sentinel confidence Alex` for network conditions and the fraction of eligible updates with a qualifying window over 7 and 30 UTC days. Windows overlap. These counts cannot estimate guilt.
- Read `/sentinel shadow Alex` before labelling the latest qualifying result with `/sentinel shadow Alex valid` or `false`. Repeated dismissals can pause alerts. The dashboard shows totals for each rule.
- Use `/sentinel reconstruct Alex` for up to 80 prior events and 40 more over five seconds after the last review. A newer review replaces this capture. Use `/sentinel bookmark Alex` to replace the saved live timeline, `/sentinel search Alex crystal` to search history and snapshots, and `/sentinel assign Alex Sam` to record an online reviewer. Export with `/sentinel evidence Alex export`. Grant sentinel.check for inspection and add sentinel.moderate for labels, assignment, bookmarks and exports.
- These checks use server events during recent melee combat. Grouped inputs, unhealthy connections and duplicate samples in a tick are filtered. Plugins can still change event timing. Grim retains movement and packet enforcement. TotemGuard pauses CrystalInventorySync. No new refill logic runs.

- **CrystalPredictionB** — Confirmed placement to attack by slot
- **CrystalReplace** — Explosion to same-base replacement
- **CrystalBurstC** — Time across four confirmed blasts
- **CrystalInventorySync** — Inventory click to placement
- **CrystalDamageResponse** — Incoming melee to crystal placement
- **AnchorMacroB** — Charge, swap and trigger order
- **AnchorSwapBack** — Return to pre-trigger slot
- **AnchorChain** — Trigger to next placement
- **SafeAnchorAdaptive** — Covered cycles by health band
- **AutoObsidianB** — Base to blast through placement
- **AutoWebB** — Movement to web by opponent stance
- **AutoPearlCatch** — Opponent pearl to follow-up throw
- **AutoShieldB** — Shield input by incoming weapon
- **AutoToolB** — Tool selection to block damage
- **CombatSequenceB** — Three consecutive action types


Paper 1.21.11. Implemented means an event or measurement is recorded. Heuristic means repeated evidence can request review. Partial means only context or a separate validator is available. Unsupported means Sentinel lacks the required data. A check cannot identify a client by name.

## Packet and physics validation boundaries

Implemented measurements include decoded packet ordering, client tick intervals, attack arrival gaps, matching play Ping/Pong round trips, block mining duration, critical-hit state, target box distance, and a movement estimate. See the README for prerequisites. The decoded feed is optional. It provides no view of packets never sent or discarded upstream.

Heuristics include multiple attack targets in one client tick, repeated attack and block-use order, clustered block use, click and attack overlap, non-finite movement or pitch outside the normal range, and sustained high client tick rates. These are observations about packet sequences. They do not identify the item, confirm a hit or identify a particular client. Repeated patterns and rapid inputs can be legitimate.

Partial coverage includes friction, gravity, acceleration, input fit, current ray intersection and mining progress. Loaded block shape sweeps and latency-window target ray checks are contextual. Exact client simulation, historical world reconstruction, server inventory reconciliation, vehicle and elytra prediction, and client installation inspection are outside this implementation.

Automated tests exercise synthetic traces, sample limits, cancellation, timing, matching and prediction math. Live Grim compatibility, Paper event ordering, translated clients, server performance and false positive rates require staging.

## Mechanic reference

Each section gives ordinary play, potential abuse and common confounders. The validation column describes what a complete check would require. Partial rows only have the section’s contextual evidence. Paper and Grim retain responsibility for native rules and prediction.

### Crystals

Crosshair correction and chains can resemble autocrystal. Review paper placement, support, hits and explosion. Consider custom blocks, packet grouping.

Mechanic | Validation needed | Coverage
---|---|---
Crystal placing | Valid support block, placement geometry and entity collision | Implemented event record
Crystal breaking | Existing crystal, valid target and server interaction | Implemented event record
Fast placing | Legal interaction and placement progression | Heuristic
Fast breaking | Legal entity interaction and destruction state | Heuristic
Double placing | Individual placement validity and event ordering | Partial
Double breaking | Crystal existence and destruction consistency | Partial
Crystal chaining | Explosion and placement state transitions | Partial
Crystal stacking | Entity state and placement geometry | Partial
Crystal predicting | Server-observable target and interaction history | Partial
Crystal aiming | Interaction geometry and rotation observations | Partial
Crystal face placing | Valid placement face and block support | Partial
Crystal surround | Block placement and surrounding geometry | Partial
Crystal bombing | Explosion and placement event correlation | Partial
Crystal trading | Both players' accepted actions and damage | Partial
Crystal trapping | Block geometry and player collision | Partial
Crystal mining | Mining progression and block state | Partial
Crystal damage calculation | Armour, enchantments, resistance and exposure | Partial
Self-damage management | Server-calculated explosion damage | Partial
Crystal obstruction | Block collision and line-of-sight state | Partial
Crystal range | Server-side interaction distance | Partial
Crystal timing | Action validity and game timing | Heuristic

### Totems

Manual refill after a pop can resemble autototem. Review resurrection, inventory clicks and hand states. Consider pre-held spare, TotemGuard.

Mechanic | Validation needed | Coverage
---|---|---
Totem popping | Server-confirmed totem activation | Implemented event record
Totem swapping | Inventory and offhand transitions | Heuristic
Instant retotem | Validity of inventory state transitions | Partial
AutoTotem | Repeated automated swap behaviour | Heuristic
Totem counting | No reliable server-only detection in general | Unsupported as a detector
Offhand swapping | Server-confirmed item state | Implemented event record
Totem chain | Correlate consecutive activations | Partial
Totem desync | Compare authoritative inventory states | Partial
AntiTotem | Validate actual combat and inventory state | Partial
Inventory refilling | Validate available items and slot transitions | Partial
Totem prediction | Analyse observable swap patterns, not presumed client intent | Unsupported as a detector

### Anchors

Rapid hotkey cycles can resemble anchor macro. Review placement, charge attempt and blast. Consider shared anchors, tick boundaries.

Mechanic | Validation needed | Coverage
---|---|---
Anchor placing | Block placement validity | Implemented event record
Anchor charging | Charge-state progression | Implemented event record
Anchor exploding | Valid explosion conditions | Implemented event record
Anchor chaining | State and event correlation | Partial
Anchor bombing | Placement and explosion history | Partial
Anchor trapping | Collision and block geometry | Partial
Anchor swapping | Inventory state validation | Partial
Anchor predicting | Repeated action-pattern analysis | Partial
Anchor baiting | No direct cheat inference; record interaction history | Unsupported as a detector
Anchor damage | Server-side damage calculation | Partial
Anchor mining | Block-breaking progression | Partial
Dual anchoring | Correlate both combat sequences | Partial
Triple swapping | Validate each inventory transition | Partial
Safe anchoring | Validate explosion and damage state | Heuristic
Air placing | Validate placement rules for the current game version | Partial

### Pearls

Escape or pursuit can resemble autopearl. Review launch, impact and teleport cause. Consider teleport plugins, collision.

Mechanic | Validation needed | Coverage
---|---|---
Pearling | Projectile creation and launch state | Implemented event record
Pearl trajectory | Server-side projectile simulation | Partial
Pearl catching | Projectile collision and teleport state | Partial
Pearl escaping | Position and teleport validation | Partial
Pearl chasing | Movement and projectile history | Partial
Pearl predicting | Behavioural analysis only | Partial
Pearl cooldown | Server-side cooldown validation where applicable | Partial
Pearl damage | Server-confirmed damage | Partial
Pearl clipping | Collision and teleport validation | Partial
Pearl desync | Authoritative projectile and player position | Partial

### Movement

Skilled movement and sprint resets can resemble movement modification. Review sampled movement, velocity and grim if connected. Consider effects, vehicles, server corrections.

Mechanic | Validation needed | Coverage
---|---|---
W-tapping | Movement history; do not flag legitimate technique | Partial
S-tapping | Movement history | Partial
Sprint resetting | Sprint-state transitions | Partial
Strafing | Direction and movement prediction | Partial
Circle strafing | Movement trajectory | Partial
Counter-strafing | Acceleration and direction changes | Partial
Jump resetting | Jump and velocity history | Heuristic
Knockback management | Expected versus observed velocity | Partial
Hole movement | Collision-aware movement prediction | Partial
Hole escaping | Movement and block geometry | Partial
Surrounding | Block placement history | Partial
Anti-surround | Block interaction history | Partial
Burrowing | Collision validation | Partial
Web escaping | Movement under cobweb constraints | Partial
Elytra movement | Elytra physics | Partial
Boat movement | Vehicle physics | Partial
Water movement | Fluid physics | Partial
Step movement | Collision and elevation | Partial
Sprinting | Sprint state and movement constraints | Partial
Jumping | Gravity and jump progression | Partial
Reverse movement | Direction and acceleration | Partial
Fall damage avoidance | Fall state and damage validation | Unsupported as a detector

### Inventory

Hotkeys and quick transfers can resemble inventory automation. Review slot, click, held item and consumption events. Consider custom menus and cancelled clicks.

Mechanic | Validation needed | Coverage
---|---|---
Hotbar swapping | Selected-slot state | Implemented event record
Offhand swapping | Server-confirmed inventory changes | Implemented event record
Silent switching | Compare action state with server-held item | Partial
Fast swapping | Legal state transitions and timing | Partial
AutoSwap | Repeated swap/action correlations | Partial
AutoRefill | Item availability and slot transitions | Heuristic
AutoArmor | Armour slot changes | Partial, equipment transitions and slot timing
AutoTool | Held-item and block-breaking correlation | Heuristic
InventoryMove | Version- and server-specific inventory movement rules | Heuristic
Inventory crafting | Crafting state validation | Unsupported as a detector
Dropping items | Item entity and inventory consistency | Partial
Chest stealing | Container interaction validation | Partial
AutoEat | Food consumption and item-use progression | Partial, item type and consumption intervals
AutoPotion | Potion use and projectile validation | Heuristic
AutoWeapon | Weapon selection and attack correlation | Partial
FastUse | Item-use restrictions | Partial, last observed use to consumption
FastPlace | Block placement restrictions | Partial
FastMine | Block-breaking progression | Partial, initial break speed and elapsed ticks
Inventory desync | Server-authoritative slot comparison | Unsupported as a detector
Invalid slot switching | Protocol and inventory-state validation | Unsupported as a detector

### Combat

Manual tracking and combos can resemble aim or attack assistance. Review pre-attack, damage, view angle and projectiles. Consider target height, strafing and lag.

Mechanic | Validation needed | Coverage
---|---|---
Sword attacking | Attack validity and cooldown | Partial
Axe attacking | Attack validity and cooldown | Partial
Shield blocking | Shield state and damage events | Partial
Shield breaking | Weapon and shield state | Unsupported as a detector
Critical hits | Actual critical-hit conditions | Partial
Sprint attacks | Sprint and attack state | Partial
Knockback | Expected velocity and observed movement | Partial
Combos | Attack and movement history | Partial
Strafing | Movement trajectory | Partial
W-tapping | Sprint state transitions | Partial
S-tapping | Movement and sprint state | Partial
Block hitting | Blocking and attack event correlation | Partial
Projectile combat | Projectile trajectory and collision | Partial
Bow aiming | Rotation and projectile observations | Partial
Crossbow combat | Loading and firing state | Unsupported as a detector
Mace combat | Fall distance and attack conditions | Partial
Elytra combat | Elytra movement and attack conditions | Partial
Trident combat | Item use and projectile state | Partial

### Environment

Terrain and item use can resemble automated utility use. Review block changes, projectile and final damage context. Consider other players, plugin effects.

Mechanic | Validation needed | Coverage
---|---|---
Cobweb placement | Block placement validity | Partial
Lava placement | Placement and fluid state | Unsupported as a detector
Water placement | Placement and fluid state | Unsupported as a detector
Flint and steel | Item-use validation | Unsupported as a detector
TNT | Entity and explosion state | Partial
TNT minecart | Vehicle and explosion state | Partial
Chorus fruit | Teleport and item-use state | Partial
Golden apples | Consumption and effects | Partial
Enchanted golden apples | Item and effect state | Partial
Potions | Effect and item-use state | Partial
Strength | Damage modifiers | Partial
Speed | Movement effect modifiers | Partial
Fire resistance | Damage calculations | Unsupported as a detector
Slow falling | Gravity and fall calculations | Partial
Resistance | Damage calculations | Partial
Armour durability | Equipment state | Unsupported as a detector
Blast protection | Explosion damage calculation | Unsupported as a detector
Terrain manipulation | Block changes and interactions | Partial

### Combat investigation measurements

Rule | Observation and caution
---|---
CrystalAdaptive | Similar crystal timing distributions across fights. Tick grouping can repeat.
CrystalChainAdvanced | Blast to placement to hit rhythm. Compare server batching.
CrystalInterrupt | Denied crystal placement to confirmed blast. Check protection plugins.
CrystalDamageSync | Melee damage dealt to subsequent own crystal blast. Combos are common.
AnchorAdaptive | Similar anchor timing distributions. Check normal player rhythm.
AnchorChargePrecision | Placement to charge interval. Tick grouping may dominate.
AnchorDetonatePrecision | Charge to trigger interval. Check server scheduling.
SafeAnchorGeometry | Cover direction relative to opponent. Terrain constrains placement.
SafeAnchorSequence | Cover, charge, latest slot and trigger order. Hotkeys can repeat.
CombatSwapPrecision | Weapon hit to item selection. Normal hotkeys can be quick.
AutoTrapPrecision | Multiple nearby trap blocks. Check confined terrain.
AutoObsidian | Own obsidian to crystal on that block. Building can repeat.
AutoMendPrecision | XP bottle to repair event. Nearby XP can be unrelated.
AutoPotionPrecision | Damage to potion use. Compare health and item use duration.
AutoShield | Damage to shield use. The player might already be blocking.
CombatRecovery | Denied placement to another combat action. Region rules may interfere.

The 16 additions are heuristic. CrystalInterrupt and CombatRecovery are context only. The adaptive rules compare the latest fight with pooled earlier fights, requiring at least eight samples on each side, similar median, median absolute deviation and percentiles plus the regular timing threshold. A similar distribution does not identify a randomised macro.

Measurements use server events during a recent player melee encounter. Cancelled placements are excluded from success measures. Repetition caused by region protection, hotkeys, other plugins, server batching or routine building deserves manual review. Shield input does not imply a successful block. Nearby experience is not necessarily from the last bottle. Cover direction uses the last melee opponent at trigger time and cannot establish actual blast protection.

### Behavioural checks in 2.1.3

Check | Server observation
---|---
CrystalRhythm | Gap between confirmed own crystal explosions
CrystalRecovery | Cancelled crystal placement event to the next accepted one
CrystalSwapBack | Confirmed explosion to return to a preceding hotbar slot after a recent switch
CrystalMultiTarget | Change of player melee target to the next confirmed own crystal explosion
AnchorRecovery | Denied anchor placement to the next accepted anchor placement
AnchorSequence | Trigger duration, cover order and charge interval rounded to 5 ms
SafeAnchorAdvanced | Time to adjacent cover with the same relative block offset
HotbarMacro | Repeated four-slot path in one second
InventoryRhythm | Consecutive inventory click intervals by click type. Disabled with TotemGuard
AutoPearlPrecision | Recent player damage to pearl launch
AutoGapPrecision | Recent player damage to golden apple completion at similar rounded health
AutoWebPrecision | Last melee opponent crossing a block boundary to a nearby cobweb placement
CombatTransitions | Changes between action types ending in melee, crystal or anchor
ReactionPrecision | Damage to the next observed melee, crystal or anchor response

These are heuristic measurements. Intervals over two seconds are excluded. Recovery covers server placement events only. Protection plugins can cancel legal actions. Missing events, inventory plugins, movement, ping and grouping can distort results. No measurement determines whether an anchor actually protected a player.

### Crystal and refill measurements

Measurement | What staff see
---|---
CrystalPrecision | Own placement to direct hit with a matching explosion in the hit tick
CrystalChain | Previous confirmed blast to next placement within two seconds, counted when that placement is confirmed
CrystalSwitch | Recent hotbar transitions before placement
CrystalBurstB | Share of confirmed cycles when at least six occurred in the trailing second
CrystalRotation | Last substantial yaw and pitch change within 250 ms before placement, rounded to half degrees
CrystalTarget | Switch between two player melee targets within 100 ticks to the next confirmed placement within two seconds
CrystalPredict | Eligible attack attempts on tracked own crystals within 50 ms versus later attempts. This cannot prove prediction
TotemPrecision | Pop to the last observed inventory action before a confirmed same-hand refill
DoubleHandPrecision | Pop to the observed action preceding both hands holding totems, requiring multiple actions and no pre-held spare
TotemSlot | First observed player inventory slot, hotbar change or hand swap after a pop
TotemReaction | Pop to the first observed inventory action in a confirmed refill
TotemSwapBack | Refill action to return to the original hotbar slot
InventoryClosePrecision | Refill action to inventory close
TotemSequence | First six action codes in a multi-action refill. C means player inventory click, H means hotbar, swap means hand swap

These measurements are heuristic or contextual. Timing reviews are advisory only. See the [review rules](README.md#review-rules-and-commands) for sample sizes, permissions and limitations.

## Anchor timing in 2.1.1

AnchorPrecision measures repetition from placement to trigger on confirmed own blasts. SafeAnchorPrecision measures the subset with quick adjacent cover. Both are heuristics. Tick batching and ordinary hotkeys can produce similar intervals. Neither measures physical key presses or actual damage protection. See [configuration and sample limits](README.md#anchor-precision-review).

## Module reference

Module | Evidence required | Current status and limit
---|---|---
AutoCrystal | Repeated suspicious placement/break sequences and server-state validation | Heuristic, repeated event patterns only
CrystalAura | Combat sequence correlation and interaction consistency | Heuristic, repeated event patterns only
MultiCrystal | Multiple entity interactions and placement validity | Partial, event context only
AutoAnchor | Anchor state and interaction validation | Heuristic, repeated event patterns only
AnchorAura | Repeated automated anchor sequences | Heuristic, repeated event patterns only
AutoTotem | Repeated inventory transitions and state consistency | Heuristic, repeated event patterns only
AntiTotem | Examine actual server-authoritative combat outcomes | Partial, event context only
CrystalPredict | Repeated prediction-like interactions, supporting evidence only | Partial, event context only
AutoPlace | Placement timing and legality | Heuristic, repeated event patterns only
AutoBreak | Entity destruction and interaction validation | Heuristic, repeated event patterns only
CrystalMacro | Repeated action sequences | Heuristic, repeated event patterns only
AutoTrap | Block placement and geometry validation | Partial, event context only
AutoSurround | Placement timing and block state | Partial, event context only
AutoCity | Mining progression and target block selection | Partial, event context only
AutoMine | Block-breaking progression | Partial, event context only
AutoWeb | Block placement and interaction history | Partial, event context only
AutoObsidian | Block placement and item availability | Partial, event context only
KillAura | Attack validity, target changes and combat correlation | Partial, event context only
AimAssist | Rotation and target acquisition analysis | Partial, event context only
TriggerBot | Target visibility, attack timing and interaction history | Partial, event context only
Reach | Server-authoritative attack distance | Partial, current distance and recent target ray samples
Hitbox | Server-side entity geometry | Partial, expanded current and latency-window target boxes
AutoClicker | Click intervals, burst statistics and attack validation | Partial, event context only
MultiAura | Multiple-target attack validity | Heuristic, repeated multi-target tick groups
Criticals | Critical-hit conditions | Partial, critical state and fall distance
Velocity | Expected versus observed movement | Partial, event context only
AntiKnockback | Repeated unexplained velocity deviations | Partial, event context only
Backtrack | Historical entity-state and attack validity | Partial, recent target boxes and RTT
AimLock | Rotation-target correlation | Partial, event context only
SilentAim | Server-observable attack and targeting consistency, with limited confidence | Partial, event context only
AutoWeapon | Weapon state and attack correlation | Partial, event context only
AutoBlock | Shield and blocking state | Partial, event context only
FastAttack | Server combat restrictions | Partial, event context only
ProjectileAim | Projectile trajectory and rotation observations | Partial, event context only
BowAim | Aim and projectile patterns | Partial, event context only
Speed | Movement prediction residuals | Partial, requires external movement validation
Fly | Gravity and movement-state validation | Partial, requires external movement validation
AirJump | Jump-state and vertical movement validation | Partial, requires external movement validation
NoFall | Fall and damage-state consistency | Partial, requires external movement validation
LongJump | Movement and acceleration validation | Partial, requires external movement validation
HighJump | Vertical movement constraints | Partial, requires external movement validation
Step | Collision and elevation validation | Partial, requires external movement validation
Spider | Climbing and collision rules | Partial, requires external movement validation
Jesus | Fluid movement rules | Partial, requires external movement validation
Phase | Collision validation | Partial, swept block shapes and step paths
NoClip | World collision consistency | Partial, swept block geometry
Sprint | Sprint-state and movement rules | Partial, requires external movement validation
SafeWalk | Usually not reliably detectable | Not reliably detectable server-side
NoSlow | Item-use movement constraints | Partial, requires external movement validation
Timer | Tick and movement consistency | Heuristic, sustained client tick rate only
Blink | Position-update and state consistency | Partial, requires external movement validation
Strafe | Movement physics | Partial, requires external movement validation
ElytraFly | Elytra physics | Partial, requires external movement validation
InventoryMove | Inventory movement rules | Heuristic, repeated event patterns only
AntiVoid | Limited server-side observability | Not reliably detectable server-side
ReverseStep | Vertical movement prediction | Partial, requires external movement validation
FastStop | Acceleration and movement prediction | Partial, requires external movement validation
PlayerESP | Generally not reliably detectable | Not reliably detectable server-side
StorageESP | Generally not reliably detectable | Not reliably detectable server-side
EntityESP | Generally not reliably detectable | Not reliably detectable server-side
Tracers | Not reliably detectable | Not reliably detectable server-side
NameTags | Not reliably detectable | Not reliably detectable server-side
Freecam | Can sometimes reveal position/interaction inconsistencies | Not reliably detectable server-side
Fullbright | Not reliably detectable | Not reliably detectable server-side
Xray | Only indirect behavioural evidence | Not reliably detectable server-side
CaveFinder | Not reliably detectable | Not reliably detectable server-side
Radar | Not reliably detectable | Not reliably detectable server-side
Trajectory | Not reliably detectable | Not reliably detectable server-side
BlockOverlay | Not reliably detectable | Not reliably detectable server-side
ItemESP | Not reliably detectable | Not reliably detectable server-side
HealthESP | Depends on exposed server information | Not reliably detectable server-side
DurabilityESP | Depends on exposed server information | Not reliably detectable server-side
PotionESP | Depends on exposed server information | Not reliably detectable server-side
CrystalESP | Not reliably detectable | Not reliably detectable server-side
HoleESP | Not reliably detectable | Not reliably detectable server-side
TotemCounter | Limited indirect evidence | Not reliably detectable server-side
Coordinates | Not reliably detectable | Not reliably detectable server-side
AntiBlind | Not reliably detectable | Not reliably detectable server-side
Packet manipulation | Protocol and state validation | Partial, selected decoded fields only
Packet delay | Timing and synchronization analysis | Partial, observed gaps and probe timing
Packet batching | Receive-time clustering | Partial, client tick spacing and attack clustering
Packet cancellation | Missing expected state transitions, where observable | Partial, cancellation visible at the monitor listener only
Packet spoofing | Server-authoritative state consistency | Unsupported at wire level, check Grim independently
Transaction manipulation | Synchronization validation | Partial, Ping/Pong pairing and RTT only
KeepAlive manipulation | Connection timing analysis | Unsupported at wire level, check Grim independently
Timer manipulation | Timing and movement consistency | Heuristic, sustained client tick rate only
Rotation manipulation | Rotation and interaction consistency | Partial, pitch range and finite values
Position manipulation | Movement validation | Partial, finite values and travel residuals
Interaction manipulation | Block and entity validation | Partial, ordered interactions
Entity interaction manipulation | Entity identity and state | Partial, target changes in attack packets
Inventory manipulation | Inventory state machine | Partial, click/attack overlap
Desynchronization abuse | State reconciliation | Unsupported at wire level, check Grim independently
Latency manipulation | Network quality analysis | Partial, elapsed time only
Artificial lag | Insufficient evidence from latency alone | Unsupported at wire level, check Grim independently
Movement packet irregularities | Movement state and timing analysis | Partial, finite coordinate and pitch checks
AutoSwap | Review server state and event history | Partial, no standalone verdict
FastPlace | Repeated server event timing | Heuristic, compare with ordinary hotkeys and lag
FastMine | Review server state and event history | Partial, initial break speed and elapsed ticks
FastUse | Review server state and event history | Partial, last observed use to consumption
AutoRefill | Repeated server event timing | Heuristic, compare with ordinary hotkeys and lag
AutoArmor | Review server state and event history | Partial, equipment transitions and slot timing
AutoTool | Repeated server event timing | Heuristic, compare with ordinary hotkeys and lag
AutoEat | Review server state and event history | Partial, item type and consumption intervals
AutoPotion | Repeated server event timing | Heuristic, compare with ordinary hotkeys and lag
