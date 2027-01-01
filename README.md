# Sentinel 2.3.0 · Paper 1.21.11

## Network access and combat investigations by worldw1

**[Field guide for staff and operators](FIELD-GUIDE.md)** · [Missing alerts checklist](worldw1-Alert-Checklist.pdf) · [Timing reference](worldw1-Timing-Card.pdf)

[Download the JAR](https://github.com/worldw1/Sentinel/releases/download/v2.3.0/Sentinel-2.3.0.jar) · [IntelliJ source](https://github.com/worldw1/Sentinel/releases/download/v2.3.0/Sentinel-2.3.0-source.zip) · [Staff PDF](worldw1-Sentinel-Staff-2.3.0.pdf) · [Setup PDF](worldw1-Sentinel-Setup-2.3.0.pdf)

These are server-side observations. A timing match can request staff review. It cannot identify a mod, measure physical reaction speed or trigger punishment. No live PvP or combined-plugin validation has been performed for these changes.

## Combat sessions in 2.3.0

Run `/sentinel session Alex` as a reviewer or administrator. Click refresh or history. Admins can use `/sentinel session Alex export` for a local CSV under plugins/Sentinel/exports. Restrict folder access and delete old exports. History holds eight non-manual reviews per player for up to 500 players in memory.

The last 600 server ticks count one confirmed sample per mechanic per tick. Fast means an armed anchor blast in one or two inclusive ticks or a crystal break within 50 ms of placement. The median and p90 are server-observed durations. High latency, low TPS, manual weakness tests and teleports interrupt sampling. Other players can affect explosions.

Optional config key `session-review.enabled` defaults to false. Enabling it requests review at 12 or more samples with at least 90% fast, at least four fast in the latest 100 ticks and four before that, and a ping range of at most 40 ms. Cooldown is 1200 ticks per active window. No new punishments. Review server conditions and spectate first.

## Earlier changes in 2.2.4

Sentinel 2.2.4 by worldw1 for Paper 1.21.11

- Start with `/sentinel alerts status`. Run `/sentinel alerts all` for progress and reviews until logout. Use `on` to restore role defaults or `off` to mute. Requires a progress, review or admin role. The bell in `/sus gui` shows the same controls.
- Combat reviews now use separate cooldowns per player and rule. All qualifying rules in a pass can appear. Shadow Mode remains silent. Discord has separate limits.
- Use `/sentinel check Alex livepvp` with sentinel.check for a private stream of confirmed cycles, fast counts, exclusions and cooldowns. Stop with `/sentinel check Alex stop`. The check lasts 90 seconds at 20 TPS. The final history also includes earlier samples.
- AnchorRapid and CrystalRapid send progress when at least 8 of the latest 10 eligible action ticks within 600 ticks are fast and the latest is fast. Thresholds are at most 2 inclusive ticks or 10 ms respectively. Only the newest action on a tick counts. Shorter analysis windows still apply. Use disabled-checks to opt out by name. No automatic punishments.
- Preserve same-owner anchor tracking through empty interactions and additional charges. Ignore unarmed explosions in timing analysis.
- Single-account alt reports use the last shared date. VPN checks list packaged, active, custom and allowlist matches separately.
- No new movement or refill checks. Server timing cannot prove client identity. Live combined-plugin testing remains outstanding.

## Previous changes in 2.2.3

Sentinel 2.2.3 by worldw1 for Paper 1.21.11

- AnchorToCrystalPhasePair and CrystalToAnchorPhasePair start in Shadow Mode. They compare time to the next placement and time to finish with a confirmed crystal hit or anchor trigger.
- Reject reversed anchor timestamps and ignore cover outside the anchor cycle. Include whole cycles near 50 ms multiples in timing holds.
- Run `/sentinel check Alex handoff` for transitions near both medians after six samples. Run `/sentinel check Alex totalgrid` for cycles within 1.5 ms of a tick boundary. Both observe for 90 seconds at 20 TPS.
- In `/sus gui`, combine unassigned-only with multiple reviews and anchor or crystal evidence. Reviews can involve different checks.
- Account comparisons report consecutive shared UTC days on one network. Shared connections cannot prove identity.
- VPN reports distinguish custom and feed matches. At least half the addresses in each IP family of each list must overlap the other list. Major legitimate changes may require a new packaged snapshot.
- No new movement, refill or punishment rules. These observations cannot identify an installed client. Live combined-plugin testing remains outstanding.

## Previous changes in 2.2.2

Sentinel 2.2.2 by worldw1 for Paper 1.21.11

- CrystalBasePhasePair observes fresh obsidian, crystal placement and a confirmed hit in Shadow Mode. Only the first matching placement can use that base event.
- Hold reviews when at least three samples in the current fight are 90% or more tick-aligned, even if older fights were less aligned.
- Use `/sentinel check Alex cyclecost` to compare complete cycle totals to their median (six samples minimum). Use `/sentinel check Alex phasegrid` for separate counts near server ticks in each phase. Both are passive for 90 seconds at 20 TPS.
- In `/sus gui` filter by activity in the last minute or evidence from both crystals and anchors. The compass shows total pages.
- `/sentinel alt Alex Sam` includes the last shared UTC date. A shared day cannot establish identity or concurrent play.
- VPN refreshes must retain at least half of the bundled address coverage in each IP family. A legitimate major list change may require updating the packaged snapshot.
- No new movement, refill or punishment rules. Server observations cannot identify installed clients. Live combined-plugin testing remains outstanding.

## Previous changes in 2.2.1

Sentinel 2.2.1 by worldw1 for Paper 1.21.11

- Timing streaks reset at fight boundaries. Earlier fights still contribute independent evidence.
- Use /sentinel check Alex runs for adjacent same-action timings within 0.5 ms in one fight. Each pair compares with the previous action, so a run can drift.
- Use /sentinel check Alex balance to see how much of the sample came from one fight. Both checks are passive and last 90 seconds at 20 TPS.
- In /sus gui cycle the hopper to find multiple review bursts or a single evidence group.
- Account comparisons merge duplicate network records and explain matches without shared dates. Shared connections cannot prove identity.
- VPN updates require at least 1,000 distinct non-overlapping IPv4 ranges and 100 IPv6 ranges after merging. Use native IPv4 CIDRs in custom lists. IPv4-mapped IPv6 ranges are rejected.
- No new movement, refill or punishment rules. Live combined-plugin testing is outstanding.

## Previous changes in 2.2.0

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

### Existing observations

Open `/sentinel investigate Alex` and click the head or spyglass. The new rules collect local evidence by default. They never add violations or punish players. Existing checks keep their own settings.

- Run `/sentinel check Alex MODE` with prediction, replacement, macro, swap, pearl, shield, itemuse, interruption, consistency, forensic. Forensic watches ten minutes at 20 TPS. The others run for 15 seconds. Stop early with `/sentinel check Alex stop`. Interruption and consistency reuse existing observations. Itemuse includes repair timing alongside the existing AutoMendB check.
- Use `/sentinel health` for TPS and integrations. Use `/sentinel confidence Alex` for network conditions and the fraction of eligible updates with a qualifying window over 7 and 30 UTC days. Windows overlap. These counts cannot estimate guilt.
- Read `/sentinel shadow Alex` before labelling the latest qualifying result with `/sentinel shadow Alex valid` or `false`. Repeated dismissals can pause alerts. The dashboard shows totals for each rule.
- Use `/sentinel reconstruct Alex` for up to 80 prior events and 40 more over five seconds after the last review. A newer review replaces this capture. Use `/sentinel bookmark Alex` to replace the saved live timeline, `/sentinel search Alex crystal` to search history and snapshots, and `/sentinel assign Alex Sam` to record an online reviewer. Export with `/sentinel evidence Alex export`. Grant sentinel.check for inspection and add sentinel.moderate for labels, assignment, bookmarks and exports.
- These checks use server events during recent melee combat. Grouped inputs, unhealthy connections and duplicate samples in a tick are filtered. Plugins can still change event timing. Grim retains movement and packet enforcement. TotemGuard pauses CrystalInventorySync. No new refill logic runs.

See [rule descriptions](COVERAGE.md).

## Investigation dashboard

Open /sentinel investigate Alex as an in-game administrator or with sentinel.check. Status, ping, observation countdown and matching fractions refresh every 20 ticks. Red indicates priority review, orange means observe, grey means timing paused and cyan means insufficient active evidence. Bars show matching observations, never a probability of guilt.

- Clock at top left opens a snapshot of the previous 30 seconds in chronological order. Use the arrows or refresh. The live buffer holds up to 2,048 events per online player by default. It is a server event log, not video or a packet capture.
- /sentinel timeline Alex [page] shows 12 entries at a time with the newest page first. /sentinel timeline Alex last [page] reads the most recent staff review snapshot, capped at 80 events plus the alert. Each new review replaces that snapshot. The saved copy persists through restarts. /sentinel timeline Alex saved keeps the previous history command for review staff.
- /sentinel compare Alex sessions shows current and previous crystal and anchor means. Disconnect, reload and shutdown archive summaries with at least three samples per type. Up to 30 dated summaries persist across days. The command shows the latest ten.
- /sentinel notes Alex [text] lists or adds moderator notes. Keep notes factual and omit personal information. The last ten entries are retained. The moderator export includes the live timeline and last saved review.
- /sentinel explain CrystalPrecision shows a rule description and staff feedback. /sentinel compatibility shows integration status. Left click a rule for help. Administrators can right click the same rule twice to change it. Five or more staff labels with at least one third marked false trigger a noise warning, never automatic retuning.
- Use /sentinel return after spectating. Only moderators or administrators can export, spectate, edit notes or change watchlist membership.

### New passive observations

Use /sentinel check Alex followed by one mode. The first seven last 300 ticks. Extended lasts 6,000 ticks, approximately five minutes at 20 TPS. Use /sentinel check Alex stop to cancel.

Mode | Report
---|---
adaptive | Crystal and anchor distribution comparison
sequence | Last 24 eligible measurements in order plus repeated action sequences
geometry | Relative anchor cover and nearby trap placement
chain | Crystal combinations and obsidian base timing
damage | Damage responses and weapon switches
defensive | Item use and protective sequences
interruption | Cancelled placements and later actions
extended | Longer observation with network quality and current precision profile

The extended report uses bounded series. It does not extend the live timeline beyond 30 seconds. A teleport, disconnect or reload can interrupt a sample.

### World context and integrations

Set fight-review.worlds to a map of exact world names, for example {lobby: spawn, practice1: practice, arena: duel}. Unmapped worlds use survival. Spawn and excluded suppress fight-review scoring only. Practice adds ten required observations. Duel labels the context. This does not auto-detect arena plugins or disable other checks. Run /sentinel reload after editing.

Grim retains movement, velocity, reach and packet enforcement. No new totem checks are added. Existing TotemGuard suppression remains active when detected. The new reviews never ban or kick. Live compatibility and alert accuracy still need server validation.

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

## Player investigations

Run /sentinel investigate Alex in game with sentinel.check or administrator access. Select combat, crystal, anchor, totem, inventory, network, history, case or consistency. Hover over consistency for bars showing the matching fraction. Refresh with the sunflower. Use spyglasses for passive checks and the barrier to stop. Moderators can export a case or label the latest eligible alert with a second click. Labels update calibration counts and never punish players.

Use /sentinel case Alex for the combined report and /sentinel verdict Alex for the current review priority. /sentinel evidence Alex export saves evidence in plugins/Sentinel/exports with sentinel.moderate or administrator access.

### Manual checks

Run /sentinel check Alex deep, replacing deep with one of the modes below. Choose a visible online player. One new observation per staff member can run at a time. Use /sentinel check Alex stop to cancel. Reports go to the requesting staff member. A teleport, disconnect or reload interrupts observation.

Mode | Purpose
---|---
deep, silent | Passive two-minute review of recent actions, quality and current precision profile. Neither sends a target message
rhythm | Crystal cadence, inventory intervals and combat transitions
recovery | Retries after cancelled placements
hotbar | Repeating slot paths and crystal returns
safeanchor | Cover order, offset and timing
reaction | Damage responses, pearl, web and apple timing
accuracy | Accepted and denied crystal and anchor placement events, with recovery measurements
baseline | Current precision series against previously saved timing means
lag | Mean and peak ping, quality holds and additional sample requirements

Deep and silent last 2,400 ticks. Other new modes last 300 ticks. Older timing-only hotbar and reaction samples remain available through timinghotbar and timingreaction. Session baselines and current priority can include earlier observations.

### Review thresholds

A fight starts with damaging player melee contact. A gap over 200 ticks or a death separates fights. Each rule retains up to 160 observations over 12,000 ticks with one per tick. Default fight-review.minimum is 20, percent is 90 and width-micros is 2000 (2 ms total). At least three matches must occur in each of two fights and the newest sample must match. Jitter of 25 ms, ping of 120 ms or TPS below 19.5 adds ten required samples. Stronger quality holds pause scoring.

Combat, utility and inventory patterns are grouped. Signals within two ticks cannot both raise priority. Groups expire after 1,200 ticks. Live GUI operation, combined plugin compatibility and false-positive rates remain unverified.

Grim retains movement, reach, aim and packet verdicts. TotemGuard suppresses InventoryRhythm and the seven Sentinel refill measurements when enabled. Keep the separate optional flight kick off when Grim handles enforcement.

### Behavioural checks introduced in 2.1.3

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

### Review rules and commands

In config.yml, combat-precision.width-ms defaults to 0.5. Each named check has minimum and percent settings. Crystal checks default to 30 samples at 90% except CrystalChain at 25 and 90%. Refill checks default to 15 at 85% except DoubleHandPrecision at 10 and 90%. Use /sentinel reload after editing.

The densest interval must include the latest measurement and the latest duration must be at most 750 ms. Each series keeps up to 200 samples over five minutes with one observation per tick. Slot, sequence, rotation, burst and fresh-attack patterns only add context. All new reviews share analysis.cooldown-seconds. A recent related legacy review suppresses the new notification for 20 ticks. Triggering both crystal and refill timing families within 1,200 ticks raises priority. This decays automatically and is separate from historical counters.

The four primary timing series retain per-player means from completed windows with at least three samples. After ten historical samples, compare current and prior means. A 300-tick idle gap closes a window. Death, teleport, disconnect or reload archives eligible timings and resets live state. Prior means have capped weight and never trigger reviews.

Command | Purpose
---|---
`/sentinel crystal Alex precision` | Crystal measurements and personal comparisons
`/sentinel totem Alex precision` | Refill timings and action sequences
`/sentinel doublehand Alex` | Doublehand timings
`/sentinel consistency Alex` | Anchor plus combat reports
`/sentinel patterns Alex` | All current combat series
`/sentinel session Alex` | Cycles, pops, excluded observations and reviews since reset
`/sentinel risk Alex` | Active families and time-limited staff priority
`/sentinel evidence Alex export` | Save evidence under plugins/Sentinel/exports. Includes precision details for online players

Read-only reports require sentinel.check or administrator access. Export requires sentinel.moderate or administrator access. Use a visible online player for live reports.

### Compatibility and uncertainty

TotemGuard owns refill checking when enabled. Its presence suppresses the entire new totem group, including doublehand. Grim retains movement, velocity, reach, aim verdicts and packet enforcement. Sentinel reads timings and uses optional Grim packet diagnostics only as a quality filter. It does not feed Grim violations into precision scoring.

Scoring waits two ticks. High ping, ping spikes, poor TPS, slow ticks, manual Weakness and other quality holds can exclude observations. With compatible packet traces, recent clustered, cancelled or irregular frames can also exclude a sample. Without frames, only Paper quality filters apply. Missing actions, server grouping and custom inventories can distort timings. Hands are checked after actions for up to 40 ticks. A refill can be missed or attributed to a nearby action. Verify with video and connection history.

### Anchor precision review

Run `/sentinel anchor Alex detail` with sentinel.check or admin access. Use `/sentinel anchor Alex history` for the last 50 confirmed cycles with timestamps and ping, including excluded cycles. The player must be online. Saved totals count fresh placements, confirmed own cycles and cycles with quick adjacent cover since installation of this update. Live rows show placement to glowstone, glowstone to trigger and the complete duration in milliseconds. Timing ends at the triggering interaction and requires a matching explosion in the same tick. Incomplete or shared anchors do not count as confirmed cycles.

AnchorPrecision checks the busiest interval of width 0.5 ms in the latest 200 eligible cycles within five minutes. SafeAnchorPrecision uses only cycles with the player's own adjacent solid block placed after the anchor and still present at trigger within five inclusive ticks. This does not establish protection from damage or identify a mod. The safe streak counts consecutive matches within the covered subset. Rates use the last 60 seconds of retained samples.

At least 20 eligible samples and 85% in one band are required by default. The latest must match. Covered and overall checks share analysis.cooldown-seconds and produce one staff review at most per cooldown. Use /sentinel checks AnchorPrecision off or /sentinel checks SafeAnchorPrecision off to silence each. No automatic punishment. Adjust anchor-precision.minimum, percent and width-ms in config.yml, then reload.

One eligible cycle per server tick is scored. Health checks apply at placement, charge, cover, trigger and explosion. Teleport, death, quit and reload reset live scoring. Saved counts remain. Tick grouping, latency and processing load may produce very similar server intervals, even during ordinary play. Compare with video and network quality.

[![Latest release](https://img.shields.io/github/v/release/worldw1/Sentinel?style=flat-square&color=008575)](https://github.com/worldw1/Sentinel/releases/latest)
[![Release downloads](https://img.shields.io/github/downloads/worldw1/Sentinel/total?style=flat-square)](https://github.com/worldw1/Sentinel/releases)
![Paper 1.21.11](https://img.shields.io/badge/Paper-1.21.11-4255ac?style=flat-square)
![Java 21](https://img.shields.io/badge/Java-21-c95d12?style=flat-square)
![All rights reserved](https://img.shields.io/badge/license-All_rights_reserved-555?style=flat-square)

[Latest JAR and IntelliJ ZIP](https://github.com/worldw1/Sentinel/releases/latest) · [Interactive guide](https://worldw1.github.io/Sentinel/)

## Sentinel 2.2.4 by worldw1

[Staff handbook](worldw1-Sentinel-Staff-2.3.0.pdf) · [Setup and Discord](worldw1-Sentinel-Setup-2.3.0.pdf)

The new combat and collision diagnostics have not been validated in live gameplay. Use them for staff review only. Inventory now includes armour changes, selected-slot timing and observed item use to consumption. Right-click events can be missing or repeated. Neither interval proves automation.

## Major overhaul — investigations

[Mechanics and module coverage](COVERAGE.md) · [Published builds](https://github.com/worldw1/Sentinel/releases)

Back up the server and counts.yml. Test on staging with Paper 1.21.11 and Java 21. Stop Paper, replace the 1.x JAR manually and restart. The updater intentionally stays within its major version. **CombinedMacro now requests review only. The old auto-tempban setting is ignored.** Existing bans remain until expiry or manual reversal. Use the 2.2.4 PDFs below. Older automatic ban instructions no longer apply.

### 2.1 diagnostic workflow

Back up the plugin directory and use a staging server. Restart after changing diagnostics.packets. The optional listener uses the PacketEvents classes bundled with GrimAC (compile target Modrinth baDrVvfo). Other builds may be incompatible. Check for increasing tick counts and zero decode errors before using any packet report. Without a compatible bridge, core Paper evidence remains available. Client tick markers are required for frame statistics. No packet payloads, messages, IP addresses or files are collected by this listener.

1. Run `/sentinel client Alex` to check the reported brand and protocol. A proxy can rewrite these values and a client can fabricate them.
2. Run `/sentinel packets Alex detail`. Compare the latest ten action strings with `/sentinel clicks Alex` and `/sentinel combat Alex`. Packet timestamps measure decoded receipt, Paper timestamps measure processing. One packet need not produce an accepted hit. RTT is the elapsed time of matched play Ping/Pong IDs, not one-way delay. Unmatched replies can follow resets.
3. Check `/sentinel movement Alex` for horizontal and vertical prediction error and reported input fit. The residual is the larger of excess horizontal acceleration and absolute vertical error. Drag predictions use ordinary free air and selected flat full blocks. Separately, diagnostics.collision clips the reported displacement against loaded block shapes, comparing a step-up path when applicable. Clipped counts are differences over 0.035 blocks. Skip disputed cases with moving blocks, vehicles, fluids, changing poses or entity pushes. Knockback, terrain changes, movement modifiers, custom gravity and event grouping can invalidate comparisons. Use Grim for authoritative movement review. Disable this sampling with diagnostics.air.
4. Check `/sentinel reach Alex detail` against video and Grim. Compare the current box with the rewind count. For a healthy attacker the ray is also checked against recent target boxes expanded by 0.1 blocks from 50 ms before to 150 ms after the reported RTT in sample age. At least two samples are required. Rewind uses the current attack direction and cannot reproduce exact client visibility. A miss alone is inconclusive. `/sentinel mining Alex detail` estimates ticks from block damage speed when the start and end tool type and speed agree. Effects and custom breaking rules can still change during mining.
5. Leave diagnostics.reviews false during calibration. If enabled, the packet listener can request one review per minute per player after at least 200 recent client tick groups. Check for normal building, inventory hotkeys, lag, translation and other plugins. Reviews never feed the multi-family score or trigger a ban. Disable reviews and reload if they are noisy.

Storage per online player is capped at 240 frames of 32 action characters, 256 attack timestamps, 128 pending probes and 64 RTT samples. Frames are evaluated over at most 15 seconds. The bridge only observes existing probes. Teleport, respawn or reconnect resets the trace. The new commands require sentinel.check or admin access.

### Investigation commands

Run `/sentinel <view> Alex` with sentinel.check or admin. Add `detail` for up to 20 rows. Use a visible online player. Records expire after the configured window or 512 rows, whichever comes first. Logout clears live observations. Use saved reports for earlier sessions.

View | Readout
---|---
combat, crystal, anchor, totem | Attack and damage context, projectile events, support blocks, matched breaks, charges, explosions and pops
clicks, cps, timing | Paper attack attempts, swing count, grouped events, rolling one-second peak and interval distribution
rotation, aim | Changes in view and target bearing between consecutive hits on one target, eye angle and switches
reach, velocity, movement | Hit distances, post-hit samples and environment. Grim owns verdicts
inventory | Click type, slot, cancellation, hand changes and consumption
client, mining | Reported client details and block damage timing respectively
packets, network | Bridge status, event clustering, ping, jitter, TPS and last tick duration
history, violations | Last 12 completed PvP encounter summaries (history) or saved notices including observations (violations). Summaries close on the next fight, teleport, death, logout, reload or shutdown. Use evidence and export for further investigation
debug | Admin-only passive movement sampling for 1,200 ticks. Use /sentinel debug Alex stop to finish early

Existing inspect, profile, evidence, replay, checks and alerts remain available with their existing permissions. Run /sentinel coverage for limitations. Configure investigation.window-seconds (10–600, default 120), minimum (8–200, default 20 eligible intervals or pairs) and lines (1–20, default 6). Reload resets the new live buffer.

### Evidence interpretation

Start with network, then combat and clicks. Compare profile, replay and history with video. Attack attempts are Paper callbacks. Denied attempts, damage cancellations and hits are separate observations, not a partition. Swings can miss. Only distinct-tick eligible gaps up to 40 ticks enter timing distributions. CPS is observed attempts per second, not physical clicks. A placement count can include building. Paper callbacks cannot reveal TCP arrival, keybinds, packet cancellation, transaction RTT or hidden information.

Median and p10–90 summarize typical gaps. SD and median absolute deviation measure spread. CV divides SD by the absolute mean. Lag1 measures adjacent dependence. Entropy uses rounded values. Outliers exceed 5.19 MAD from the median and are skipped when MAD is zero. Repeats count recurring four-action sequences with three or more action types. Correlation compares angular magnitudes, not predicted aim. These statistics never punish.

L1 means observe. L2 means two recent review families. L3 adds multiple PvP encounters separated by more than 100 ticks without a hit. These are review priorities, not guilt estimates. Related explosive checks share one family, with inventory separate and a 20-tick separation gate. Bridge notices and diagnostics do not raise the count. Poor quality yields inconclusive. No inferred L4 verdict. Check manual skill, latency, cancellations, custom mechanics and earlier encounters before acting.

## Alert evidence and guides

[Staff handbook PDF](worldw1-Sentinel-Staff-2.3.0.pdf) · [Server setup PDF](worldw1-Sentinel-Setup-2.3.0.pdf)

Staff alerts include ping, average ping, jitter, the last server tick duration, TPS and quality status. An anchor alert showing **2t, same duration 19/20 (95.0%)** means 19 observed cycles matched the current inclusive tick count. A percentage measures matching actions, never the probability of cheating. Compare sample size, timing and lag with /sentinel profile Alex and /sentinel replay Alex. Burst percentages count matching observed ticks in the latest window. The trigger requires two disjoint bursts. FastPlace reports placement rate and peak. No physical CPS is inferred.

## Long-term review in 1.9.3

Sentinel observes eligible Survival players without requiring a manual watch. Use **/sentinel profile Alex** for per-player totals and **/sentinel replay Alex** for the last 32 session events in server tick order. Both require sentinel.check or admin. The replay is a text timeline. It includes inventory and totem context, crystal base angle and distance from the server view, and Grim knockback or velocity signals when the bridge is connected. View angle is descriptive only. Disconnects, teleports and death clear the timeline.

| Signal | What the server observed |
| --- | --- |
| FastPlace | At least 20 successful block or crystal placements in a rolling second, observed three times at least 20 ticks apart and at most 100 ticks apart. Counts include ordinary building. No physical CPS or client attribution is available. |
| CrystalZero | Own placement to confirmed hit below 1 ms. Two bursts of four qualifying ticks in 40 ticks each can trigger early review. Batching is possible. |
| AnchorLong | The same inclusive 1, 2 or 3 tick duration dominates completed owner sequences over time. Two bursts of three sub-ms cycles in 60 ticks each can prompt early review. |
| SafeAnchor | The same player placed a neighboring block between anchor placement and blast in a cycle of at most five inclusive ticks. This does not establish protection or automation. |
| JumpReset | A jump within one tick of a PvP hit, among observed jumps within 12 ticks after damage. Skilled manual play can match this. Grim handles actual knockback verdicts. |
| CombinedMacro | Both long anchor and sub-ms crystal patterns plus both CrystalBurst and AnchorBurst reviews within the last 1,200 ticks in the same session. |

Long checks use at most one observation per type per tick. Each player has up to 12 five-minute UTC buckets per type in counts.yml. Old samples are ignored after the window rolls forward, including across reconnects. Old rows may remain on disk until rewritten. Each strong bucket needs at least 15 observations with 95% qualifying by default. Three strong buckets with the same signature must span at least three bucket boundaries. FastPlace, AnchorLong and CrystalZero also have the early review paths described above. Check for lag, repeated building, ordinary hotkeys and player footage.

### Enforcement and rollback

Use **/sentinel restrict Alex confirm** as admin after reviewing evidence to pause new crystal and anchor placements for 60 seconds. **/sentinel release Alex** clears it early. The restriction does not block existing explosions or other combat. Check the player name first.

The new checks default to review only. For testing, edit long-review in config.yml and run /sentinel reload. The settings minimum (10–200), percent (85–100) and placements (12–60) control sensitivity. Use /sentinel checks FastPlace off to disable an individual check. Test with fast legitimate players and lag first. Compare profile counts with actual clips across multiple fights.

CombinedMacro is review only in 2.0. Ignore prior auto-ban settings.

## Combat burst reviews in 1.9.2

Use `/sentinel check Alex burst` to watch eligible actions for 300 ticks. Live lines are limited to one per ten ticks. Run `/sentinel check Alex recent` to inspect the last 12 observations, prefixed with the server tick. Use `/sentinel check Alex stop` to end the watch. Requires sentinel.check or admin. The background checks run without starting a watch.

| Review | One qualifying burst |
| --- | --- |
| CrystalBurst | Six distinct ticks with a confirmed own crystal hit and explosion within a 20-tick window. Placement to hit must be at most 100 ms. |
| AnchorBurst | Four completed own anchors within 40 ticks, each completed in 1–3 inclusive ticks. |
| ClosePlace | Five crystal or anchor placements within 200 ticks, each no later than one tick after a player inventory close with a recent click. |
| DoubleHand | Three pops within 300 ticks followed by totems in both hands within three ticks. Excludes a spare totem already held at the pop. |

Two non-overlapping bursts must finish 20–600 ticks apart. These experimental thresholds request review only. Timing quality, Survival mode, disabled-checks and analysis.cooldown-seconds apply. Teleports, deaths and disconnects reset tracking. Grim retains movement and packet checks. TotemGuard takes priority over post-pop sampling.

InventoryClose measures the last eligible click to a client close. SlotPlace measures a recent hotbar change to placement. TotemMain and TotemOff record newly equipped hands for up to 40 ticks after a pop. Paper cannot see physical keybinds, every inventory opening or exact client reaction time. Sampling can miss actions between ticks.

On staging, compare slow and repeated sequences with a second observer. Verify one isolated burst produces no new burst review. Check /sentinel status, ping, logs and footage before acting. Add individual review names under disabled-checks and reload to disable them.

## Staff and server guides by worldw1

| Guide | Contents | Download |
| --- | --- | --- |
| Staff handbook | Manual checks, sample results, Weakness testing and reviewing alerts | [PDF](worldw1-Sentinel-Staff-2.3.0.pdf) |
| Server setup | Paper installation, permissions, Discord webhooks and troubleshooting | [PDF](worldw1-Sentinel-Setup-2.3.0.pdf) |

If you use Sentinel on your server and find it helpful, please consider [starring the repository](https://github.com/worldw1/Sentinel).

## 1.9.1 · Evidence and update controls

Install the [latest release](https://github.com/worldw1/Sentinel/releases/latest) manually once on Paper 1.21.11 with Java 21. Back up your server first. All outbound services introduced in 1.9.1 are disabled by default.

### Staff tools

Use `/sentinel check Alex network` for 300 ticks of ping, TPS, MSPT and the fraction of samples in which timing was paused. Replace network with `explosives` for combined anchor and crystal observations, `swapback` for sword and potion return patterns, or `consumables` for apples, potions, pearls and Mending XP. These are passive and use the existing staff check permission. No damage or inventory changes.

The 1.8 timing engine now requires at least two qualifying observations in the most recent 100 ticks and two matching earlier observations within the analysis window before it can request review. For short windows the separation is half the window. This supplements the minimum count and consistency threshold. An isolated burst will not satisfy this gate. Older detectors remain independent. Grim retains movement, reach, knockback and packet validation.

### Automatic updates for server owners

In plugins/Sentinel/config.yml set `updates.enabled: true` inside the existing updates section (the nested YAML key is `enabled`). Restart or run `/sentinel reload`. Use `/sentinel updates` for status or `sentinel updates check` in the server console to check now.

- Checks start after one minute and repeat every 360 minutes by default. Configure `updates.interval-minutes` from 30 to 1440.
- The updater contacts GitHub over HTTPS for the latest stable worldw1/Sentinel release. It accepts only newer same-major x.y.z releases with the expected file name, SHA-256 from the GitHub API, size under 8 MiB, matching plugin identity and Paper API target. This trusts the GitHub release publisher. The digest is not an independent publisher signature.
- A verified JAR is staged in Paper's configured update directory. Restart Paper normally to install. No hot swap, automatic restart, downgrade or overwrite of an existing staged Sentinel JAR. Check pending files before restarting. To opt out, set enabled to false, reload and remove any pending Sentinel update manually. For rollback, stop the server, restore the backup and keep automatic updates disabled.
- GitHub rate limits, blocked outbound HTTPS, an incompatible build or unavailable metadata can delay an update. Operators can still install manually.

### Verify server enrollment

Run `sentinel partners` in the Paper console to review the configured name, optional address and destination host. After opting in, run `sentinel partners send` and check status again. HTTP 204 confirms delivery. Check the token for 401 or 403 and wait for the next scheduled report for 429. Manual sends are limited to once a minute.

### Optional partner heartbeat

Leave `partners.enabled` false unless you choose to share server information. The dashboard operator provides an HTTPS URL ending in /api/report and a per-server write token. Save that token alone in plugins/Sentinel/partner-token.txt, never in this repository. Set `partners.endpoint`, `partners.name`, optionally `partners.public-address` and finally `partners.enabled` in config.yml. Reload and check `/sentinel partners` for HTTP 204.

Reports start after 200 ticks and repeat every 6,000 ticks. They include display name, optional public join address, version, running JAR SHA-256, TPS and aggregate reviews since startup. No raw logs, player data or automatic address discovery. As with any HTTPS connection, the receiving host can see the connection source IP. The included private collector retains reports for seven days. Stop reporting by disabling the setting and reloading. Ask the operator to revoke and erase your registration. A different fingerprint may reflect server remapping. A matching self-report cannot rule out modifications.

### Publishing a new release

After reviewing changes, the repository owner can prepend a new `## 1.9.1` style heading and notes to UPDATELOG.md and push that change to main. Use a new, higher version. The owner-only release workflow tests and packages that commit and attaches the JAR, IntelliJ project and SHA256SUMS. A failed build or repeated version does not publish. Use the latest release for current binaries. Historical root artifacts are snapshots. The update log controls Gradle and the packaged plugin version. Website text and examples are maintained separately.

## 1.8.0 · Combat timing

Use `/sentinel ms Alex` for ping, rolling average, jitter, TPS, MSPT and per-action timing with sample count, latest, mean, minimum, median and population standard deviation. Compare with the last available session saved at disconnect. Times measure server event intervals, not client reaction time. Network batching can produce tiny intervals. A low value alone cannot prove automation.

- `/sentinel live Alex` updates the staff action bar every ten ticks. Use `/sentinel live stop` to exit. Both commands require admin, review or sentinel.check access.
- `/sentinel check Alex full` runs passive timing and the existing all-category monitor for 1,200 ticks (60 seconds at 20 TPS). It never applies Weakness. Use `/sentinel check Alex stop` to end early.
- Replace full with `ms`, `reaction`, `consistency`, `hotbar`, `refill`, `crystal` or `anchor` for a 300-tick sample. Reaction omits health and ordinary slot intervals. Consistency includes the strongest matching bucket. Passive sampling needs sentinel.check or admin. Results go to staff chat and console.

| Check | Repeated event pattern |
| --- | --- |
| CrystalI / J / K | Own place to confirmed hit within 50 ms, previous self-break to next placement within 100 ms, or sword selection to hit and return within 100 ms per step |
| AnchorH / I | Charge to confirmed blast within 100 ms, or recurring slot path with 2–6 switches in a cycle of at most 200 ms |
| AutoTotemI / J | Observed inventory open to refill within 150 ms or totem click to refill within 75 ms. Refills are tick-sampled. Paper cannot observe every personal inventory opening. TotemGuard takes precedence. |
| AutoGapB | Repeated apple start health at or below 12 HP, rounded to half a point and confirmed by consumption |
| AutoPotC | Potion selection to throw and return to the previous slot within 100 ms per step |
| AutoPearlB | Combat damage to pearl launch within 150 ms |
| AutoMendB | XP throws within 200 ms while wearing damaged Mending armor |
| AutoToolA | Selecting a preferred tool within 75 ms before damaging a block |

New checks use 5 ms timing buckets where applicable. They require repeated qualifying samples (default 20 samples and 80% consistency). They defer scoring until the following tick, ignore duplicate samples per check per tick and suppress new timing reviews within 20 ticks of another review. Inventory and effect changes interrupt affected sequences. Use `/sentinel checks CrystalI off` to disable a check. Staff feedback via `/sentinel rate` and `/sentinel calibration` includes all twelve. No new packet, movement or enforcement rules.

When Discord reviews are configured, the report includes UUID, connection context, timing summaries, recent actions and a suggested check. Keep the channel private. Optional `discord.attachments` adds evidence.txt and `discord.player-heads` requests avatars from mc-heads.net. Both are off by default. No live Discord delivery or server accuracy claim is implied by the offline tests.

## 1.7.0 · Precision update

Paper 1.21.11 and Java 21. Start on staging with the automatic Weakness probe and flight kicks off. The new checks only ask staff to review evidence. They cannot prove automation or trigger punishment. Sentinel leaves movement prediction, hitboxes, reach, knockback and packet validation to Grim. It never converts a Grim alert into a new timing sample. The existing optional flight policy consumes Grim reports separately. Keep it disabled if Grim already handles enforcement.

| Check | What qualifies by default |
| --- | --- |
| CrystalH | Repetition of the same joint pattern across self-placed confirmed breaks. Both the cycle (1–6 ticks) and placement-to-hit time (up to 30 ms, rounded to 2 ms) must match. Idle gaps over 40 ticks start a new cycle. |
| AnchorG | Same placement-to-charge and charge-to-blast tick pair within a four-tick sequence. Requires at least two matching samples from the current damage encounter and two from earlier encounters, separated by over 200 ticks without qualifying damage. |
| AntiWeaknessB | Three passive sword swaps to confirmed breaks on different ticks in a rolling 200-tick window, followed by a 1,200-tick cooldown. A sample exactly 200 ticks old expires. |
| AutoTotemH | Repeated fast same-hand refills at the same tick delay across at least three arrangements of totems in storage and hotbar slots. Defers to TotemGuard. |

CrystalH, AnchorG and AutoTotemH use the analysis window, minimum sample count, match percentage and cooldown (defaults 300 seconds, 20 samples, 80%, 60 seconds). Use `/sentinel checks` to see switches and `/sentinel checks CrystalH off` to disable a check. Older checks can still issue independent reviews. Multiple signals from one action are correlated.

**Connection quality and decay.** After four ping samples, Sentinel compares current ping with the rolling median. It also treats slow ticks and bursts of seven hotbar or main-hand interaction events in one tick as reasons to invalidate timing samples. These are event-based safeguards, not a packet monitor. Partial progress halves, rounded down, for each full 15 minutes without another flag of that kind. Set `decay-minutes: 0` to keep partial counts indefinitely when `idle-minutes` is also zero. Historical review totals and notes do not decay.

**Staff workflow**

1. Open `/sentinel gui` and click a visible online player. Hover over the books for up to ten review snapshots, including held items, ping, TPS and up to eight combat or slot events from the preceding 100 ticks. The papers show recent activity. Use `/sentinel timeline Alex` for the text version.
2. Moderators or admins can dispute the latest activity with a second confirmation. If the latest event changes, check it again. This is a staff note, separate from calibration.
3. Run `/sentinel rate Alex` for the latest review if it is one of the tracked checks. Inspect the evidence, then use the displayed identifier in `/sentinel rate Alex <id> valid` or `/sentinel rate Alex <id> false`. Leave uncertain cases unlabeled. One vote per review, restricted to admins and sentinel.moderate. A newer review invalidates the prior identifier.
4. Run `/sentinel calibration` to see review totals, label counts and the confirmed proportion among staff-labeled reviews per new check. This does not measure missed cheats or the actual accuracy across all players. Labels never train a model or change punishments.

**Validation.** Run `sh gradlew clean build` with JDK 21. The offline tests cover simulated variable timing, repeated cycles, encounter boundaries, layout changes, cooldowns and decay. Before production, test ordinary and rapid swaps, unstable ping, protected crystals, Grim routing and the staff permission boundaries on a real server. Keep the prior JAR and a backup of plugins/Sentinel for rollback.

## 1.6.0 pattern checks

Use `/sentinel checks` to inspect switches, `/sentinel diagnose Alex` for sample context and `/sentinel timeline Alex` for recorded evidence. Pattern samples reset on join, teleport and action bursts. Repeated patterns use the configured minimum sample and consistency thresholds. Correlated alerts are weak evidence on their own.

| Check | Repeated behavior |
| --- | --- |
| CrystalF | Closely spaced crystal cycles with matching placement-to-hit timing rounded to 0.1 ms |
| CrystalG | A quick sword selection and a return to the previous slot within one tick after a confirmed own-crystal break |
| AnchorF | Charge to detonation within one tick on short anchor cycles |
| AutoTotemG | Matching inventory source and refill timing in combat without TotemGuard |
| AutoRefillB | Same hotbar destination, material and interval after verified refills |
| AutoPotB | Matching throw delay within three ticks of combat damage |

## Manual Weakness check

Use a controlled survival arena with a volunteer. Weakness changes combat and crystals can damage players and terrain. This test does not place crystals or protect anyone from explosions. It works independently of the optional automatic probe.

1. As an admin or with `sentinel.check.weakness`, run `/sentinel check Alex weakness`. The passive check permission alone cannot apply effects.
2. Weakness I runs for 100 ticks. Stop early with `/sentinel check Alex stop`. Each target has a 1,200-tick cooldown. Existing Strength or Weakness blocks the test. Poor connection quality, teleport, death, disconnect or reload interrupt it.
3. Sentinel requests one manual AntiWeakness review at most. Eight empty-hand attack attempts on distinct ticks against the same crystal within 20 ticks trigger review. Paper pre-attack events measure attempts, even when damage fails. A different crystal starts a new series. Alternatively, switch from a non-sword to a sword, attack a crystal in the same or next tick and cause that crystal to explode in the attack tick. The crystal may belong to another player.
4. Compare with a slow swap, an already selected sword, attacks on different crystals and protected areas. Review the evidence with `/sentinel inspect Alex`. Legitimate players can trigger both signals. No alert is inconclusive. No automatic punishment is attached to this check. Grim remains responsible for movement, reach and packet validation.

Use `/sentinel checks AntiWeakness off` to disable manual and automatic AntiWeakness checks. Live integration testing is pending.

## AntiWeakness · 1.5.0

Passive by default. While a survival player has Weakness and no Strength, Sentinel observes hotbar changes from a non-sword to a sword. A confirmed break of their own crystal with that sword slot in the same or next tick contributes one sample toward AntiWeaknessB. Each swap counts once. The crystal must explode in the attack tick. Existing quality gates apply. Manual swaps, lag and packet batching can produce identical timing. Check repeated patterns and combat context. Never punish from this alert alone.

To test on a staging server, set this in plugins/Sentinel/config.yml and run `/sentinel reload`.

```yaml
anti-weakness:
  active: true
```

Two CrystalA flags on different ticks within 200 ticks schedule Weakness I for 40 ticks starting the next tick. The default CrystalA cutoff is 5 ms from placement to attack. The active probe has a 1,200-tick cooldown per session and changes real combat. Existing Weakness or Strength prevents application. Death, teleport, disconnect and reload reset the window. Set active to false to return to passive mode. Add AntiWeakness to disabled-checks to disable both. Grim keeps its existing responsibilities.

Test with a volunteer in survival on Paper 1.21.11. First confirm passive mode never applies a potion. With existing Weakness, compare manual swaps at 0, 1 and 2 ticks. Only the first two timings should contribute samples. Repeat on distinct ticks to reach the passive threshold. Verify no review with Strength, a cancelled attack or another player's crystal. Then enable active mode and confirm the effect, cooldown and staff routing. Live integration remains unverified.

## Install or upgrade from standalone 1.x

1. Stop Paper and back up the plugins directory. Move every previous Sentinel JAR outside plugins. Keep the standalone 1.x plugins/Sentinel folder to preserve counts, roles and webhook settings. For the older TotemGuard-based fork, move its data folder aside instead.
2. Put only Sentinel-2.2.4.jar in plugins. No client mod is needed. Start Paper and run `/sentinel setup` as an operator. New settings are added to config.yml. Check the console for errors.
3. Try `/sentinel stats Alex` with an online player. Counts use UUIDs and save every five seconds and on clean shutdown. Back up counts.yml before downgrading.

## Open the source in IntelliJ IDEA

1. Download the IntelliJ project ZIP (Sentinel-2.2.4-source.zip) and extract it. Use **File → Open** and select the extracted **Sentinel-2.2.4** folder containing settings.gradle and build.gradle.
2. Select JDK 21 for both the project SDK and Gradle JVM. Use the included Gradle wrapper. Allow network access for the first dependency sync.
3. Run the Gradle **build** task or use `sh gradlew clean build` on macOS/Linux and `gradlew.bat clean build` on Windows. The server plugin is build/libs/Sentinel-2.2.4.jar. The project contains sources and tests, not server worlds, webhook credentials or IntelliJ machine settings.

## 1.4.0 · Accuracy and staff review

New checks only request human review. A high rating is a triage aid, never proof. Review windows and timing proxies can misclassify skilled players, lag and ordinary game mechanics. Test combat, Bedrock identity, routing and webhook behavior on a staging server before enabling enforcement.

### TotemGuard AutoTotemF at 10,000 violations

With TotemGuard 2.2.0 installed, leave its API enabled and check `/sentinel compatibility`. Sentinel reads the AutoTotemF counter after non-cancelled TotemGuard flag events. The first observed crossing of 10,000 VL in a session triggers **POSSIBLE FALSE POSITIVE — experimental — no punishment from F alone**. The count belongs to TotemGuard. A reconnect or a reset below the threshold can rearm the warning. This is not a claim about a measured false-positive rate or a proven Grim conflict.

- Keep AutoTotemF non-punitive in TotemGuard. Sentinel does not change TotemGuard's own permissions, alerts or punishments.
- Inspect evidence first. TotemGuard's own `/totemguard check Alex` can temporarily alter inventory and force damage. Run only in a controlled setting. Sentinel never triggers that command.
- After reading the actual result, a moderator records `/sentinel totemresult Alex pass`, `fail` or `inconclusive`. There is no automatic pass event in this integration. A pass means no AutoTotem was observed during that test. It does not certify future behavior. F-only reports do not contribute to the multi-group priority score.
- Without TotemGuard, Sentinel's passive and manual natural-pop checks remain available. With it installed, the Sentinel refill detectors defer to TotemGuard.

### Commands

| Command | Result |
| --- | --- |
| `/sentinel compatibility` | Plugin versions, Grim listener, Bedrock identity APIs and TotemGuard listener status |
| `/sentinel connection Alex` | Ping, maximum adjacent ping change, last tick duration, TPS and pause reason |
| `/sentinel diagnose Alex` | Recent evidence, sample ratios, previous-session snapshot and staff notes |
| `/sentinel timeline Alex` | Live event timeline. Append saved for historical reviews |
| `/sentinel compare Alex` | Current rolling metrics alongside the previous session's last available snapshot |
| `/sentinel falsepositive Alex optional reason` | Annotate the latest evidence and mark priority inconclusive for five minutes |
| `/sentinel report Alex` | Save the diagnosis and timeline in plugins/Sentinel/exports |
| `/sentinel checks` | List check names and disabled settings |
| `/sentinel checks CrystalE off` | Toggle a Sentinel check with off or on. This clears rolling pattern samples, not persisted counters or external checks. |

The target must be online for these player commands. Read access requires a staff role. Notes, reports and manual results require moderator or admin access. Check changes require admin access. The last ten staff notes are retained per player. Avoid including sensitive information.

Priority considers distinct review groups within five minutes (Grim, totem, anchor, crystal and items). Two or more groups raise review priority, but signals can be correlated. Poor current connection quality or a recent staff dispute makes the result inconclusive. The previous-session snapshot is descriptive and cannot independently increase priority.

### Detection boundaries

- **CrystalD/E** examine repeated break-cycle lengths and rapid changes of placement block. **AnchorD/E** examine completion cadence and repeated hotbar-change counts between completions. Each matched action produces at most one combined Sentinel message.
- **AutoTotemC/D** look for repeated totem source slots near rapid refills and repeated refill timings across damage sessions separated by more than 200 ticks. They defer to TotemGuard when installed.
- **AutoMend** examines repeated XP use with damaged Mending armor, taking precedence over AutoXP. **AutoPearl** measures repeated pearl timing after damage. **AutoGap** measures repeated golden apple consumption intervals. **MacroA** looks for repeating five-action sequences spanning at least three types of anchor, crystal, pearl and apple actions. These are behavior indicators, not client identification.
- Grim owns reach, knockback, movement prediction, packet validation and aim verdicts. The existing InventoryMove check pauses with Grim. The optional flight policy uses only Grim events. Keep it off if another plugin enforces movement. Never duplicate Grim's own alert, proxy or webhook routes.
- Sentinel pauses timing analysis during high ping, low TPS, unstable ping, slow server ticks, join/teleport grace and bursts of seven main-hand interactions or slot changes in a tick. The default grace is 40 ticks, jitter limit 55 ms over ten one-second samples and slow-tick limit 85 ms. Teleports cover corrections exposed as Paper teleport events. Action bursts are a proxy for packet batching, not raw packet inspection.
- Bedrock timing is skipped when identified through a local Floodgate or Geyser-Spigot identity API. A proxy-only install without an accessible identity API cannot guarantee identification. Check compatibility before rollout. Quality settings do not silence Grim or TotemGuard's own reports.

## Combat analysis and staff features

Sentinel now compares actions with the player's recent samples. Use the results to decide what to inspect. A regular rhythm alone can come from normal mechanics, input habits, network batching or server tick timing.

**Grim compatibility.** Grim owns movement prediction, reach, hitboxes, knockback, packet validation and aim verdicts. Sentinel's aim sample is descriptive only. InventoryMove automatically pauses when GrimAC is enabled. TotemGuard takes precedence for totem checks. A single fast action that also matches a pattern generates one combined message. In review mode, the flight threshold is logged locally and Grim owns the staff alert. Keep flight kicks off when Grim or another plugin already enforces movement. Check third-party rules and proxy routes separately.

### Dashboard and moderation

Run `/sentinel gui` with staff access. The nine tabs cover visible online players, recent reviews, combat, anchors and crystals, totems, movement, history, settings and performance. Click a name to inspect, the spyglass to refresh or the comparator item in Settings to open setup. Chat alerts link to player inspection.

| Command | Purpose |
| --- | --- |
| `/sentinel check Alex crystal` | Count matched crystal breaks and average placement-to-hit milliseconds over 300 ticks |
| `/sentinel check Alex anchor` | Count completed anchors and average inclusive ticks |
| `/sentinel check Alex aim` | Measure mean absolute yaw changes and repeated changes rounded to 0.1° |
| `/sentinel top` | Ten highest review request totals since upgrading, including forwarded Grim notices |
| `/sentinel evidence Alex` | Recent ratios and eight recorded entries |
| `/sentinel export Alex` | Save up to 27 entries plus recent ratios under plugins/Sentinel/exports on the server |
| `/sentinel spectate Alex` and `/sentinel return` | Save your return point, observe, then restore game mode and location |
| `/sentinel freeze Alex` and `/sentinel unfreeze Alex` | Temporarily restrict grounded players' movement, interactions, inventory clicks and direct combat for at most 600 ticks |
| `/sentinel watchlist Alex add` or `remove` | Label future alerts. Run `/sentinel watchlist` to list names |
| `/sentinel reset Alex confirm` | Admin only. Clear active counters and analysis, retaining evidence and review totals |

Grant `sentinel.moderate` only to trusted moderators for spectating, freezing, export and watchlist changes. Administrators also have these tools. Operators and holders of `sentinel.exempt.freeze` are immune. Freezing does not protect against environmental damage. Use it only in safe areas. Disconnects end freezes. Spectators are restored on return, disconnect, target departure or clean shutdown. The saved return point also supports recovery on rejoin. Restrict access to evidence files, server backups and Discord channels.

### Pattern settings and limits

The default `analysis` section uses a rolling 300-second window capped at 2,048 eligible samples per metric per player. A pattern needs 20 samples, an 80 percent share and a 60-second per-metric cooldown. Tune `window-seconds`, `minimum`, `percent` and `cooldown-seconds`. Ratios reset on disconnect. Counts and evidence persist. Samples exclude non-survival players, frozen players, ping above 180 ms and one-minute TPS below 18.5. Manual observations can still describe excluded actions.

- **AnchorConsistency** compares repeated inclusive tick counts against matched own-anchor sequences up to 201 ticks. The three-tick threshold needs the configured recent three-tick ratio. One- and two-tick thresholds stay independent.
- **CrystalA** measures fast own-crystal breaks. **CrystalB** measures repeated rounded millisecond intervals up to 150 ms. **CrystalC** checks repeated yaw changes exceeding 100° between placement and detonation within 100 ms. Only matched own breaks within ten seconds enter the denominator. Crystal threshold reviews also require a high recent fast share.
- **AutoTotemB** looks at recurring same-hand refill ticks and recent totem inventory clicks. **AutoRefill** measures intervals between observed number-key refills of empty hotbar slots, verified on the next tick. Totems are excluded from that check.
- **AutoXP** and **AutoPot** measure repeated tick intervals between experience bottles and thrown potions. **InventoryMove** samples movement near inventory clicks only without Grim. These are review prompts, never automatic punishments.

In summaries, ratios count matching actions over eligible samples. Anchor matches mean one to three ticks, with the individual buckets shown separately. An advanced pattern can prompt review before a legacy counter fills. Counter completions without sufficient ratios are marked in the progress feed and reset without escalation.

## Manual observations

Give trusted staff `sentinel.check`. Run one of these commands with an online player. Observations last 300 server ticks (about 15 seconds at 20 TPS). The report goes to eligible staff chat, the server console and recent evidence. These checks do not change gameplay or add violations.

| Command | Measures |
| --- | --- |
| `/sentinel check Alex movement` | Airborne ticks, longest airborne streak, vertical extremes per tick and total horizontal path |
| `/sentinel check Alex combat` | Main-hand swings, successful player hits and any recent contact or post-hit movement sample |
| `/sentinel check Alex inventory` | Inventory click events and hotbar changes, without recording item contents |
| `/sentinel check Alex packets` | Number of Grim flags and the four most frequent check names. This is not a raw packet capture. |
| `/sentinel check Alex all` | All four reports together. Start a natural totem observation separately. |
| `/sentinel check Alex stop` | Cancel the active sample and pending manual totem observation |
| `/sentinel status` | Grim event bridge, current policy, server TPS and Discord configuration |
| `/sentinel flight Alex` | Current count of qualifying airborne movement ticks |

## Airborne movement review

Install GrimAC Bukkit 2.3.74 and restart. The event listener registers automatically and is independent of the optional console routing below. Confirm **Grim events ON** with `/sentinel status`. Without the bridge, this rule cannot kick. The plugin uses Grim’s legacy Bukkit FlagEvent bridge, so recheck compatibility after Grim updates.

The default trigger is 50 distinct server ticks with a Grim Simulation flag during a rolling 300-tick window. Multiple flags in a tick count once. Only survival players continuously observed airborne are eligible. Raw movement packets, manual checks, console reports, reach, knockback and timer alerts never increment this counter. Simulation flags can have other causes, so the count is evidence for review, not proof of flight.

Landing or entering an exempt state clears progress. Operators, players with `sentinel.exempt.flight`, flight privileges, gliding, riptide, climbing, water, lava, vehicles, levitation and slow falling are excluded. Ping above 180 ms or TPS below 18.5 also clears progress. Joining, respawning, teleporting and velocity events reset the count and give 60 ticks of grace. Grim setbacks may reset the count. Progress is session-only.

In plugins/Sentinel/config.yml the defaults are

```yaml
flight:
  kick: false
  threshold: 50
  window-seconds: 15
```

Test on staging with an unprivileged survival account. Compare normal jumps, knockback, elytra and lag against the evidence logs. If appropriate, change only `kick` to `true`, run `/sentinel reload` and verify the policy with `/sentinel status`. A threshold crossing requests review and a disconnect. Restore false and reload to turn kicks off. Reload clears progress. Threshold must be at least 10 and no more than 20 times the window in seconds (3–120). No live-server validation has been performed.

## Set up GrimAC with Sentinel

Grim is a separate plugin. Install it only if you want its checks. The routing test used [GrimAC 2.3.74 for Bukkit](https://modrinth.com/plugin/grimac/version/baDrVvfo). Use the Bukkit build on Paper.

1. Stop Paper. Put the GrimAC Bukkit JAR alongside Sentinel in plugins. Start Paper and confirm both plugins are enabled. Grim generates plugins/GrimAC/punishments.yml.
2. Run `/sentinel grim` as an administrator. This writes **plugins/Sentinel/grim-preview.yml**. It does not activate routing or edit Grim's live configuration. Use only a freshly generated preview after a success message.
3. Compare the preview with Grim's active file. Sentinel preserves the checks, thresholds and log actions. It replaces each standard alert with a console command and removes the matching Grim webhook and proxy actions to prevent duplicate delivery. If you depend on proxy alerts, keep your original file until you have reviewed the changes.
4. Stop Paper. Back up plugins/GrimAC/punishments.yml outside the plugins directory. Copy the preview into plugins/GrimAC/ and rename the copy to **punishments.yml**. Restart Paper. A Sentinel reload alone will not reconfigure Grim.
5. On a test server, with Alex online, run `sentinel grimflag Alex 1 RoutingTest` from the **server console**. Substitute the actual username. This creates a real review entry and sends it to Discord if configured. Confirm one staff message and one entry in `/sentinel logs Alex`. This checks the receiver. Confirm a genuine Grim alert separately before deploying.

**Custom rules** — The generator refuses custom actions, multiple alert lines or already routed groups. To merge manually, replace only the relevant alert action, keeping the original threshold and interval. For example, replace `5:5 [alert]` in the Knockback group with the second line below and keep the log action. Remove redundant webhook and proxy routes for that group. Review any existing punishment commands separately.

```yaml
commands:
  - "1:1 [log]"
  - "5:5 sentinel grimflag %player% %vl% %check_name%"
```

Only the server console can submit Grim reports. Reports for the same player and check within 40 ticks are merged. Grim owns detection and any setbacks it applies. Sentinel records the latest eye-to-hitbox distance and horizontal travel over five ticks after a hit as context for up to five seconds. These observations can include ordinary movement and are not independent reach or knockback verdicts.

**Rollback** — Stop the server, restore the backed-up Grim file and restart. Restore that file before removing Sentinel or Grim will keep calling an unavailable command.

## Totem checks and staff tools

- `/sentinel check Alex` watches a survival player's next natural totem pop for 1,200 ticks. It never damages the player or moves inventory items. Grant `sentinel.check` or admin access. The result appears in staff chat and the console. Disconnecting ends the observation.
- Passive monitoring measures refill of the same hand for up to 40 ticks. The default fast window is two ticks. Ping above 180 ms or one-minute TPS below 18.5 suppresses automatic flags. Manual and passive checks share one measurement. If TotemGuard is enabled, Sentinel defers both checks to it.
- `/sentinel gui` opens the latest 27 events. `/sentinel inspect Alex` shows counts and recent evidence. `/sentinel logs Alex` lists up to eight recent events. `/sentinel alerts` toggles your own chat feed until toggled again or the server restarts.
- Set `totem-ticks` in config.yml to tune the refill window. Set `idle-minutes` to expire individual partial counters after inactivity. Zero disables the hard reset. Set decay-minutes to zero as well for cumulative totals. Use `/sentinel reload` after editing.

## How to read flags

| Check | Observed action | Staff review |
| --- | --- | ---: |
| ANCHOR3TICK | Explosion two server ticks after placement | 50 |
| ANCHOR2TICK | Explosion one server tick after placement | 10 |
| ANCHOR1TICK | Placement and explosion on the same server tick | 1 |
| AUTOTOTEM | Same-hand refill within two ticks | 5 |
| CRYSTAL | Own crystal hit within 5 ms and detonated | 1,000 |

The placement tick counts as tick one. The same player must place an empty anchor, use glowstone, then interact with the charged anchor at the same location. A block explosion must follow. Interference can discard the sequence. Each completion enters only one bucket. Counters accumulate independently across sessions. A full bucket displays its count and resets. The pattern settings above govern three-tick and crystal escalation. For example, Alex | ANCHOR2TICK | 10/10 is a macro review request.

Crystal timing runs from the placement event to a direct attack by the same player on the same entity. The crystal must explode on the attack tick. This measures server processing time. Packet batching, lag and tick boundaries can make human inputs look very fast. Neither 0.0001 ms nor the 5 ms starting threshold proves automation. Review repeated patterns alongside gameplay evidence.

### Handling false positives

Never punish a player based on a single timing alert. Check their ping and server TPS with `/sentinel connection Alex`, then use `/sentinel timeline Alex` to compare the alert with recent combat and earlier flags. Replace Alex with the player's name.

A player's keybinds or mod setup can affect how quickly they place blocks and switch items. An alert alone cannot tell you whether they used a prohibited mod. Use `/sentinel spectate Alex` to watch the sequence in context, then run `/sentinel return` to restore your location and game mode.

If a fast crystal break coincided with a lag spike, check whether the pattern repeats once the connection stabilizes. If the evidence remains unclear, keep observing or run an appropriate manual check. Moderators can record a suspected false positive with `/sentinel falsepositive Alex lag spike during crystal break`.

## Staff roles

| Access | Default permission | Receives |
| --- | --- | --- |
| Progress | sentinel.progress | Every increment, including review requests |
| Review | sentinel.review | Completed buckets only |
| Admin | sentinel.admin | Setup, settings and both feeds |

Grant a non-operator group the appropriate permission. For example, run `lp group moderator permission set sentinel.review true` in a LuckPerms console. To reuse an existing permission, run `/sentinel role review add staff.moderator`. Remove that mapping with `/sentinel role review remove staff.moderator`. Replace review with progress or admin as needed. Grant admin only to trusted managers. Operators always receive both feeds. Each player receives one message per flag even with multiple roles.

Change a target with `/sentinel target ANCHOR2TICK 10`. Existing counts remain until the next qualifying action. Edit crystal-ms in plugins/Sentinel/config.yml to change the timing window (greater than zero, at most 1000 ms). Run `/sentinel reload` after editing files.

## Private Discord alerts

1. Create a webhook in a private Discord staff channel under Server Settings → Integrations → Webhooks. Copy its URL.
2. Save only the URL on one line in plugins/Sentinel/webhook.txt, or set SENTINEL_WEBHOOK in the server environment and restart. The environment variable takes precedence. Never paste the secret into chat or commit it.
3. Run `/sentinel reload` then `/sentinel test`. Check Discord for the test message and check console for any HTTP errors. A queued test does not confirm receipt.
4. Reviews use branded embeds. For separate destinations create webhook-combat.txt, webhook-movement.txt and webhook-punishment.txt alongside webhook.txt, or set SENTINEL_WEBHOOK_COMBAT, SENTINEL_WEBHOOK_MOVEMENT and SENTINEL_WEBHOOK_PUNISHMENT. Missing destinations use the default. The punishment route reports kick requests, not confirmed disconnections. Tests and summaries use the default route.
5. Optional settings under `discord` include a quoted numeric `role-id`, `cooldown-seconds` (30 per player and category), `attachments` (latest player history as a text file), `player-heads` (shares UUID with mc-heads.net) and `daily` (review totals at UTC date rollover). Mentions, attachments, heads and summaries are off by default. Enabling attachments shares the player's stored history with that channel, including other categories. The webhook queue is best effort. Set discord-reviews to false and reload to disable all Discord delivery.

## Verify on staging

Use a private test server. Grant one non-op review access and another progress access. Set a temporary target of 2. Confirm the first match reaches progress staff only and the second reaches both groups once. Check that cancelled explosions and another player breaking your crystal do not count. Restore production thresholds. This build has offline timing and counter coverage. Live Paper and Discord delivery still require verification.

## Build

With JDK 21 and Gradle 9.2.1 installed, run `sh gradlew clean build`. The verifyCounters task checks timing boundaries, player matching and repeated review cycles. Find the server JAR in build/libs.

Credits given to Bram Totem Guard, Grim Anti-cheat.

Copyright © 2026 worldw1. All rights reserved. See [LICENSE](LICENSE).
