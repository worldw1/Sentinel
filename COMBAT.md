# Reading crystal and anchor timing

Sentinel 2.2.4 · Paper 1.21.11 · [worldw1](https://github.com/worldw1/Sentinel)

These examples use server measurements. A timing match alone cannot identify a client or establish intent.

## Count inclusive anchor ticks correctly

Run `/sentinel anchor Alex detail` and compare the placement tick with the trigger tick.

Sentinel counts both ends. A placement and trigger on tick 120 count as one tick. A trigger on 121 counts as two. A trigger on 122 counts as three.

> Two inclusive ticks do not imply exactly 100 ms. The actions can fall on opposite sides of a tick boundary.

## Reconstruct a confirmed anchor cycle

Use `/sentinel anchor Alex history` while Alex is online. Inspect placement to charge, charge to trigger and total duration.

History retains up to 50 confirmed cycles, including excluded ones. The same player must own the sequence. A matching explosion must follow the trigger in the same tick.

> If two teammates placed and triggered one anchor, avoid assigning the full cycle to either player.

## Interpret safe anchor cover evidence

Read the cover material in anchor history and compare the protected cycles with all confirmed cycles.

Quick adjacent cover is recorded separately. A block placed outside the action window or removed before the trigger can leave no cover sample. The label describes block placement, not guaranteed protection.

> Compare like sequences. Mixing ordinary anchors with covered anchors can hide differences in timing.

## Calculate rapid action progress

Watch `/sentinel check Alex livepvp`. AnchorRapid uses up to two inclusive ticks. CrystalRapid uses up to 10 ms from placement to hit.

Each check takes the latest ten eligible action ticks within 600 ticks, subject to the analysis window. At least eight must be fast, including the latest. Repeated actions on a tick count once.

> Eight fast, one slow, then one fast gives 9/10. If the latest action is slow the rapid notice waits even when the overall share is high.

## Distinguish a crystal swing from a confirmed hit

Use `/sentinel combat Alex detail` and compare the event order with the live PvP feed.

The confirmed path connects a placed crystal to its owner’s direct attack and matching explosion. A missed swing, cancellation or another player breaking the crystal can leave an incomplete cycle.

> A video of rapid swings cannot provide the server's placement-to-hit sample count.

## Read a precision window without overstating certainty

Compare `/sentinel anchor Alex detail` with `/sentinel check Alex spread` in a separate observation.

The default anchor precision window is 0.5 ms wide. It finds a band of elapsed times. The default sample minimum is 20 and the match rate is 85%. The latest cycle also has to fall inside the band.

> 17 of 20 is 85% of samples. It does not mean an 85% probability of cheating.

## Compare anchor-to-crystal and crystal-to-anchor switches

Run `/sentinel check Alex handoff` while both types of action occur. Read each direction independently.

After six samples the report compares switch and finish intervals with their respective medians. A joint match is within 0.5 ms of both. Look at the count and check whether the exchange repeats in another fight.

> A quick switch and a variable finish suggest a different pattern from two tightly repeated intervals.

## Recognize timing imposed by server ticks

Run `/sentinel check Alex phasegrid` and then `/sentinel check Alex totalgrid` on comparable exchanges.

The first checks each phase. The second checks complete cycles within 1.5 ms of a 50 ms multiple. High alignment can cause Sentinel to hold a timing review.

> 20 ms plus 30 ms gives a 50 ms total. Checking only the separate phases would miss this alignment.
