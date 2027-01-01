## 2.3.0

Combat session reports for Paper 1.21.11 by worldw1

- Inspect confirmed crystal and anchor timings with /sentinel session <player>.
- Open history for recent reviews or use export as an administrator.
- Optional session alerts require sustained activity and stable latency. Disabled by default.
- No new movement, inventory or automatic punishment checks. Live gameplay validation pending.

## 2.2.4

Sentinel 2.2.4 by worldw1 for Paper 1.21.11

- Start with `/sentinel alerts status`. Run `/sentinel alerts all` for progress and reviews until logout. Use `on` to restore role defaults or `off` to mute. Requires a progress, review or admin role. The bell in `/sus gui` shows the same controls.
- Combat reviews now use separate cooldowns per player and rule. All qualifying rules in a pass can appear. Shadow Mode remains silent. Discord has separate limits.
- Use `/sentinel check Alex livepvp` with sentinel.check for a private stream of confirmed cycles, fast counts, exclusions and cooldowns. Stop with `/sentinel check Alex stop`. The check lasts 90 seconds at 20 TPS. The final history also includes earlier samples.
- AnchorRapid and CrystalRapid send progress when at least 8 of the latest 10 eligible action ticks within 600 ticks are fast and the latest is fast. Thresholds are at most 2 inclusive ticks or 10 ms respectively. Only the newest action on a tick counts. Shorter analysis windows still apply. Use disabled-checks to opt out by name. No automatic punishments.
- Preserve same-owner anchor tracking through empty interactions and additional charges. Ignore unarmed explosions in timing analysis.
- Single-account alt reports use the last shared date. VPN checks list packaged, active, custom and allowlist matches separately.
- No new movement or refill checks. Server timing cannot prove client identity. Live combined-plugin testing remains outstanding.

## 2.2.3

Sentinel 2.2.3 by worldw1 for Paper 1.21.11

- AnchorToCrystalPhasePair and CrystalToAnchorPhasePair start in Shadow Mode. They compare time to the next placement and time to finish with a confirmed crystal hit or anchor trigger.
- Reject reversed anchor timestamps and ignore cover outside the anchor cycle. Include whole cycles near 50 ms multiples in timing holds.
- Run `/sentinel check Alex handoff` for transitions near both medians after six samples. Run `/sentinel check Alex totalgrid` for cycles within 1.5 ms of a tick boundary. Both observe for 90 seconds at 20 TPS.
- In `/sus gui`, combine unassigned-only with multiple reviews and anchor or crystal evidence. Reviews can involve different checks.
- Account comparisons report consecutive shared UTC days on one network. Shared connections cannot prove identity.
- VPN reports distinguish custom and feed matches. At least half the addresses in each IP family of each list must overlap the other list. Major legitimate changes may require a new packaged snapshot.
- No new movement, refill or punishment rules. These observations cannot identify an installed client. Live combined-plugin testing remains outstanding.

## 2.2.2

Sentinel 2.2.2 by worldw1 for Paper 1.21.11

- CrystalBasePhasePair observes fresh obsidian, crystal placement and a confirmed hit in Shadow Mode. Only the first matching placement can use that base event.
- Hold reviews when at least three samples in the current fight are 90% or more tick-aligned, even if older fights were less aligned.
- Use `/sentinel check Alex cyclecost` to compare complete cycle totals to their median (six samples minimum). Use `/sentinel check Alex phasegrid` for separate counts near server ticks in each phase. Both are passive for 90 seconds at 20 TPS.
- In `/sus gui` filter by activity in the last minute or evidence from both crystals and anchors. The compass shows total pages.
- `/sentinel alt Alex Sam` includes the last shared UTC date. A shared day cannot establish identity or concurrent play.
- VPN refreshes must retain at least half of the bundled address coverage in each IP family. A legitimate major list change may require updating the packaged snapshot.
- No new movement, refill or punishment rules. Server observations cannot identify installed clients. Live combined-plugin testing remains outstanding.

## 2.2.1

Sentinel 2.2.1 by worldw1 for Paper 1.21.11

- Timing streaks reset at fight boundaries. Earlier fights still contribute independent evidence.
- Use /sentinel check Alex runs for adjacent same-action timings within 0.5 ms in one fight. Each pair compares with the previous action, so a run can drift.
- Use /sentinel check Alex balance to see how much of the sample came from one fight. Both checks are passive and last 90 seconds at 20 TPS.
- In /sus gui cycle the hopper to find multiple review bursts or a single evidence group.
- Account comparisons merge duplicate network records and explain matches without shared dates. Shared connections cannot prove identity.
- VPN updates require at least 1,000 distinct non-overlapping IPv4 ranges and 100 IPv6 ranges after merging. Use native IPv4 CIDRs in custom lists. IPv4-mapped IPv6 ranges are rejected.
- No new movement, refill or punishment rules. Live combined-plugin testing is outstanding.

## 2.2.0

Combat evidence and staff review by worldw1 for Paper 1.21.11 and Java 21.

- Require the current and an earlier fight to meet the match rate independently. Add silent paired crystal, anchor and cover observations.
- Run /sus why Alex or Shift-left-click in /sus gui. Filter by evidence group and Shift-right-click to claim or release a review.
- Add phasepairs, drift and spacing to the passive timing audits.
- Compare two retained accounts with /sentinel alt Alex Sam. Limit repeated banned-account hints.
- Inspect VPN list changes with /sentinel vpnfeed. Reject unexpectedly broad or narrow downloads.

Back up counts.yml, network.key and config.yml before upgrading. Keep flight.kick off when Grim owns movement enforcement. Live combined-plugin testing remains pending.

## 2.1.9

Combat review and connection audits by worldw1 for Paper 1.21.11 and Java 21.

- Two new silent observations cover switching between anchors and crystals.
- Fight timing reviews require three consecutive matches in the current fight. Queue ranking counts a burst of reviews once.
- Filter /sus gui by priority, watchlist, assignment or stable connection. Sort by newest or priority.
- Run tickgrid, spread, fightcheck and holds from Timing audits.
- Preview VPN policy with /sentinel vpnaudit. Optional banned-account hints now require repeat shared days and suppress busy networks.

Back up your settings and counts. VPN blocking stays enabled unless configured otherwise. Live combined-plugin testing remains pending.

## 2.1.8

Staff review queue by worldw1 for Paper 1.21.11 and Java 21.

- Run /sus gui to search recent combat alerts, open a player profile or review earlier sessions.
- Compare crystal and anchor timing across sessions, inspect 180 seconds of activity and export evidence.
- Check staff feedback, active observations and processing costs. Grim and TotemGuard routing stays separate.
- Optional priority webhooks, connection limits, banned-account network hints and daily VPN list updates default to off.

Back up config.yml and counts.yml before upgrading. Check proxy forwarding before enabling connection limits. No live combined-plugin test was performed.

## 2.1.7

Network access and staff flag history by worldw1 for Paper 1.21.11.

- Known VPN ranges are blocked before login by default. Configure exceptions before deployment.
- /sentinel alt Alex shows possible shared networks without revealing addresses.
- /flags shows recent alerts, active counts, check names and paged history. /sentinel flags is an alias.
- No external address lookup or automatic alt punishment.

Check proxy forwarding on staging. Protect network.key and counts.yml. See README for configuration and data retention.

## 2.1.6

Shadow Mode 2.0 by worldw1 for Paper 1.21.11 and Java 21.

- Adds 15 silent combat rules and refines AutoPearlB by damage source.
- Groups related observations into cases, filters tick-aligned timing and pauses noisy notifications.
- Adds a staff queue, per-rule settings, case feedback, longer timelines and nine more observation modes.
- Adds threshold previews, seven-day reports, aggregate exports, performance monitoring and optional Discord review alerts.

Back up counts.yml and config.yml before upgrading. New rules start silent. Live combined testing with Grim and TotemGuard is pending.

## 2.1.5

Shadow Mode and staff investigations by worldw1 for Paper 1.21.11 and Java 21.

- Observe 15 new combat patterns silently by default. Existing checks retain their settings.
- Open /sentinel investigate Alex and select the spyglass for manual observations, history and feedback counts.
- Reconstruct the events around a review, bookmark a timeline and assign staff.
- Leave movement and packet enforcement to Grim. Pause inventory sync with TotemGuard.

Back up counts.yml and config.yml before upgrading. Use a staging server before enabling staff notifications. Live compatibility testing is pending.

## 2.1.4

Combat investigations by worldw1 for Paper 1.21.11 and Java 21.

- /sentinel investigate Alex now shows a 30-second event timeline, live status, timers, consistency bars, session comparisons, staff tools and check explanations.
- Sixteen new observations and eight passive modes cover crystal chains, anchor phases, opponent-relative cover, item use and interruptions.
- Review saved timelines and calibration warnings. Configure world context and individual rules. New observations cannot punish.
- Updated staff and setup PDFs included. Automated tests cover timing and retention. Live GUI behaviour and combined plugin operation remain unverified.

## 2.1.3

Behavioural review by worldw1 for Paper 1.21.11 and Java 21.

- Open /sentinel investigate Alex for the player dashboard, consistency bars, passive checks, evidence export and moderator feedback.
- Fourteen measurements compare repeated actions across separate encounters. Adaptive sample requirements and expiring priority groups help staff review timing patterns.
- Use /sentinel case Alex and /sentinel verdict Alex. The previous hotbar and reaction timing views are available as timinghotbar and timingreaction.
- Grim retains movement and packet enforcement. TotemGuard takes priority over refill and inventory rhythm checks. Includes updated staff and setup PDFs.
- Automated tests cover statistics and grouping. Live GUI behaviour, combined plugin operation and false-positive rates remain unverified.

## 2.1.2

Combat precision update by worldw1 for Paper 1.21.11 and Java 21.

- Compare crystal, chain, refill and doublehand intervals with a configurable 0.5 ms window. Inspect repeated slot paths, turns and inventory sequences.
- Add personal baselines, expiring review priorities, staff commands and moderator evidence exports. New signals never punish.
- TotemGuard takes priority over all seven new refill measurements. Grim retains movement, reach and packet enforcement.
- Includes the updated staff and setup PDFs. Times reflect server observations. Live PvP accuracy and combined plugin operation have not been validated.

## 2.1.1

Anchor timing review by worldw1 for Paper 1.21.11.

- Add AnchorPrecision and SafeAnchorPrecision with configurable rolling timing bands and shared review cooldown.
- Show lifetime counts, recent repetition, charge splits, streaks and covered anchors with /sentinel anchor Alex detail.
- Review only. Paper processing intervals can differ from physical input. No automatic bans.

## 2.1.0

Packet and movement diagnostics by worldw1 for Paper 1.21.11 and Java 21.

- Optional GrimAC PacketEvents bridge with client tick groups, attack intervals, Ping/Pong timing and bounded action sequences.
- Experimental packet reviews are off by default. Set diagnostics.reviews only after controlled staging tests.
- Compare movement with clear-air and level-ground predictions. Review mining duration, current hit geometry, criticals and unverified client metadata.
- Compare the attack ray against recent target boxes, review swept block collisions and step paths, and inspect equipment and consumption timing. See both updated 2.1.0 PDF guides.
- No client scanning or new automated punishment. Grim retains enforcement. Live integration and false positive rates remain unverified.

## 2.0.0

Major investigation overhaul by worldw1 for Paper 1.21.11 and Java 21.

- Bounded combat and inventory history, paired rotations, tick grouping, robust timing statistics and staff diagnostics.
- CombinedMacro automatic bans removed. Prior settings are ignored. Existing flight policy is separate.
- Manual upgrade from 1.x required. Test on staging. [Commands and migration](https://github.com/worldw1/Sentinel#major-overhaul--investigations) and [coverage limits](https://github.com/worldw1/Sentinel/blob/main/COVERAGE.md).
- Paper event observations only. No raw packet capture, client identification or standalone movement simulator.

## 1.9.4

- Staff alerts now include current and average ping, jitter, last tick duration, TPS and timing quality. Anchor, crystal, refill, burst and long-term reviews show measured rates or sample counts where available.
- Updated staff and setup guides by worldw1 explain all recent checks, sample interpretation, automatic temporary bans and rollback. [Download the guides](https://worldw1.github.io/Sentinel/#guides).
- Paper 1.21.11 and Java 21. Detection thresholds and enforcement defaults are unchanged. Automatic bans remain off by default.

## 1.9.3

- Added rolling combat profiles, a 32-event staff timeline and new FastPlace, CrystalZero, AnchorLong, SafeAnchor, JumpReset and CombinedMacro review signals.
- Try `/sentinel profile Alex` and `/sentinel replay Alex`. Grim knockback reports are context only. Placements are server events, not physical clicks.
- New enforcement is off by default. Admins can restrict crystal and anchor placements for 60 seconds after review. Read the README and validate on staging before changing long-review settings.
- Paper 1.21.11, Java 21. By worldw1. [Operator guides](https://worldw1.github.io/Sentinel/#guides)

## 1.9.2

- Added CrystalBurst, AnchorBurst, ClosePlace and DoubleHand staff reviews. Each requires two separate bursts. These checks do not cancel actions or punish.
- Run `/sentinel check Alex burst` for a 15-second watch and `/sentinel check Alex recent` for the last 12 eligible observations. Use `/sentinel check Alex stop` to stop watching.
- Paper 1.21.11 and Java 21. Back up and test on staging. On opted-in 1.9.x installations, use `sentinel updates check` in console and restart after staging.
- [Staff handbook and setup PDFs by worldw1](https://worldw1.github.io/Sentinel/#guides). The 1.9.1 guides cover existing commands. See the README for new modes.

## 1.9.1

- Verify server enrollment with `sentinel partners send` from the Paper console after enabling partner reporting. Run `sentinel partners` again to confirm HTTP 204.
- Show the configured server identity, destination host and delivery diagnostics. Manual sends have a one-minute cooldown. Automatic reports continue every 6,000 ticks.
- Reporting remains off by default. Only participating servers appear in the separate private dashboard. No player lists or console logs are uploaded.

## 1.9.0

- Added passive swap-back, explosives, consumables and network checks. Timing reviews now need evidence separated in time.
- Added optional GitHub release staging for Paper 1.21.11. Enable updates.enabled in config.yml and restart. Future compatible releases apply at the next restart.
- Added owner-configured, opt-in partner reports. No telemetry or remote downloads are enabled by default.
- Back up the server, stop Paper, replace the old JAR and restart. Run /sentinel compatibility. Live server testing remains necessary.
