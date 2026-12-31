# Reading crystal and anchor timing

Sentinel 2.2.4 · Paper 1.21.11 · [worldw1](https://github.com/worldw1/Sentinel)

These examples use server measurements. A timing match alone cannot identify a client or establish intent.

## Count inclusive anchor ticks correctly

Run `/sentinel anchor Alex detail` and compare the placement tick with the trigger tick.

Sentinel counts both ends. A placement and trigger on tick 120 count as one tick. A trigger on 121 counts as two. A trigger on 122 counts as three.

> Two inclusive ticks do not imply exactly 100 ms. The actions can fall on opposite sides of a tick boundary.
