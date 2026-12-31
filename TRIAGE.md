# Staff review workflow

Sentinel 2.2.4 · Paper 1.21.11 · [worldw1](https://github.com/worldw1/Sentinel)

Use the queue to decide who needs observation first. Keep player-specific evidence in private staff systems.

## Find an online player in the review queue

Run `/sus gui Alex` with queue access. Use `/sentinel sus gui Alex` if the short command belongs to another plugin.

The grid refreshes. Confirm the name before clicking. Left-click opens investigation with check access. Right-click opens history. Use the reset control if an expected entry is missing.

> For someone who logged out, use `/sus all` or `/sus history Alex` instead of searching the online grid.

## Explain queue admission and priority

Run `/sus why Alex` or shift-left-click the entry. Compare the qualifying bursts and evidence groups.

By default a review or three separate progress bursts can qualify. Nearby events within five seconds count together. Higher priority requires multiple qualifying groups across separate bursts.

> Three lines from one exchange can produce just one queue burst. The full flag log still has the individual events.

## Combine filters for unassigned cases

Select the top name tag for unassigned players. Use the hopper to choose multiple reviews with anchor evidence or crystal evidence.

Use the spyglass for the combat group and the clock for priority or newest first. Right-click the hopper to go backwards. Clear incompatible assignment filters if the grid empties.

> Multiple reviews with anchor evidence can include reviews from other checks. Read the individual rules before writing a report.

## Coordinate assignments between moderators

Check `/sentinel staff` for active observations. With the appropriate permission, shift-right-click a queue entry to claim or release it.

Tell the next reviewer which player, rule and time window you examined. Release the assignment when another moderator takes over. Avoid starting a second observation before stopping the first.

> A useful handover reads “Alex, 14:06 UTC, crystal placement samples held after teleport. Recheck in the next duel.”

## Follow a player across sessions

With moderator access use `/sus watch Alex`. Review `/sus history Alex` and `/sentinel compare Alex`. Remove the watch with `/sus unwatch Alex` when finished.

Separate changes in latency, opponents and server conditions from changes in player behavior. A watch tracks an investigation and should have a named owner and a reason.

> Write down what would close the review before adding someone to the watchlist.

## Preserve an event timeline

Run `/sentinel replay Alex 30` soon after the alert. For more context try 60 or 120 seconds. Use `/sentinel evidence Alex export` with moderator access for the saved evidence.

Read events in order and confirm the target. The timeline has a capacity limit. Note the first and last available events so others can see whether an exchange is incomplete.

> If a hit appears without a placement at the beginning of a replay, try a wider window before describing the sequence.

## Check sample balance across fights

Run `/sentinel check Alex fightcheck` and `/sentinel check Alex balance` separately during comparable play.

The first reports fights with three or more samples. The second shows the largest fight's share. If one duel supplies more than 75%, collect another independent exchange.

> Nine of ten samples from one duel can look remarkably consistent. The second duel still has only one sample.

## Record a defensible staff decision

Open `/sentinel shadow case SNT-1` with the real case ID. Review the original evidence before assigning a label. Check aggregate feedback with `/sentinel accuracy`.

Keep this note with the case. **Observed** — action, counts, time. **Conditions** — ping, TPS, holds. **Alternatives** — lag, protection, shared activity. **Decision** — reason, reviewer and next step.

> Leave an inconclusive case unlabelled. A one-time valid or false label affects later calibration.
