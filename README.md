# Sentinel 1.1.0 · Paper 1.21.11

[Download Sentinel 1.1.0](https://github.com/worldw1/Sentinel/raw/main/Sentinel-1.1.0.jar) · [Source ZIP](https://github.com/worldw1/Sentinel/raw/main/Sentinel-1.1.0-source.zip) · [Browse Java](src/main/java/dev/sentinel)

A Java 21 server plugin by [worldw1](https://github.com/worldw1). Sentinel tracks respawn anchor, crystal and totem timings. Optional GrimAC integration forwards movement, knockback, reach, hitbox and packet alerts to the same staff feed. Sentinel requests review and never issues bans or kicks.

## Install or upgrade from 1.0.0

1. Stop Paper and back up the plugins directory. Move every previous Sentinel JAR outside plugins. Keep the standalone 1.0.0 plugins/Sentinel folder to preserve counts, roles and webhook settings. For the older TotemGuard-based fork, move its data folder aside instead.
2. Put only Sentinel-1.1.0.jar in plugins. No client mod is needed. Start Paper and run `/sentinel setup` as an operator. New settings are added to config.yml. Check the console for errors.
3. Try `/sentinel stats Alex` with an online player. Counts use UUIDs and save every five seconds and on clean shutdown. Back up counts.yml before downgrading.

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
- Set `totem-ticks` in config.yml to tune the refill window. Set `idle-minutes` to expire individual partial counters after inactivity. Zero keeps cumulative totals. Use `/sentinel reload` after editing.

## How to read flags

| Check | Observed action | Staff review |
| --- | --- | ---: |
| ANCHOR3TICK | Explosion two server ticks after placement | 50 |
| ANCHOR2TICK | Explosion one server tick after placement | 10 |
| ANCHOR1TICK | Placement and explosion on the same server tick | 1 |
| AUTOTOTEM | Same-hand refill within two ticks | 5 |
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
4. Only review requests (including forwarded Grim alerts) and explicit tests go to Discord. Reviews include the Minecraft name, check, count and timing detail. No automatic role ping. Set discord-reviews to false and reload to disable. The bounded queue is best effort.

## Verify on staging

Use a private test server. Grant one non-op review access and another progress access. Set a temporary target of 2. Confirm the first match reaches progress staff only and the second reaches both groups once. Check that cancelled explosions and another player breaking your crystal do not count. Restore production thresholds. This build has offline timing and counter coverage. Live Paper and Discord delivery still require verification.

## Build

With JDK 21 and Gradle 9.2.1 installed, run `gradle clean build`. The verifyCounters task checks timing boundaries, player matching and repeated review cycles. Find the server JAR in build/libs.

Copyright © 2026 worldw1. All rights reserved. See [LICENSE](LICENSE).
