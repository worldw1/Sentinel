# Sentinel · Paper 1.21.11

A standalone Java 21 plugin by [worldw1](https://github.com/worldw1) for staff review of respawn anchor and end crystal timing. No client mod, Grim or PacketEvents dependency. Sentinel never bans, kicks or cancels gameplay.

## Install

1. Stop the server. Back up any previous Sentinel JAR and plugins/Sentinel folder and move both outside the active plugins directory. This project has a new configuration format.
2. Put Sentinel-1.0.0.jar in the Paper server’s plugins folder. Start the server and run `/sentinel setup` as an operator. Operators already receive all progress and review messages.
3. Use `/sentinel stats Alex` to inspect current counters and completed reviews. Offline lookup uses the last stored name. Counts are keyed by UUID and saved to plugins/Sentinel/counts.yml every five seconds and on clean shutdown.

## How to read flags

| Check | Observed action | Staff review |
| --- | --- | ---: |
| ANCHOR3TICK | Explosion two server ticks after placement | 50 |
| ANCHOR2TICK | Explosion one server tick after placement | 10 |
| ANCHOR1TICK | Placement and explosion on the same server tick | 1 |
| CRYSTAL | Own crystal hit within 5 ms and detonated | 1,000 |

The placement tick counts as tick one. The same player must place an empty anchor, use glowstone, then interact with the charged anchor at the same location. A block explosion must follow. Interference can discard the sequence. Each completion enters only one bucket. Counters accumulate independently across sessions. A full bucket displays its final count, requests review and starts again at zero. For example, Alex | ANCHOR2TICK | 10/10 is a macro review request.

Crystal timing runs from the placement event to a direct attack by the same player on the same entity. The crystal must explode on the attack tick. This measures server processing time. Packet batching, lag and tick boundaries can make human inputs look very fast. Neither 0.0001 ms nor the 5 ms starting threshold proves automation. Review repeated patterns alongside gameplay evidence.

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
4. Only review requests and explicit tests go to Discord. Reviews include the Minecraft name, check, count and timing detail. No automatic role ping. Set discord-reviews to false and reload to disable. The bounded queue is best effort.

## Verify on staging

Use a private test server. Grant one non-op review access and another progress access. Set a temporary target of 2. Confirm the first match reaches progress staff only and the second reaches both groups once. Check that cancelled explosions and another player breaking your crystal do not count. Restore production thresholds. This build has offline timing and counter coverage. Live Paper and Discord delivery still require verification.

## Build

With JDK 21 and Gradle 9.2.1 installed, run `gradle clean build`. The verifyCounters task checks timing boundaries, player matching and repeated review cycles. Find the server JAR in build/libs.

Copyright © 2026 worldw1. All rights reserved. See [LICENSE](LICENSE).
