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
