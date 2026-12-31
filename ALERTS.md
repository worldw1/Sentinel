# Where did the alert go?

Sentinel 2.2.4 · Paper 1.21.11 · [worldw1](https://github.com/worldw1/Sentinel)

Follow one player from a confirmed action to staff chat. Replace Alex with an online player you can see.

## Check the receiving staff account

Run `/sentinel alerts status` on the account that missed the message. The command reports the current setting without toggling it.

**Muted** stops routine messages. **Reviews only** omits progress. **Progress + reviews** includes both. Compare two moderators during the same fight before changing server settings.

> A moderator who can open the queue may still lack a chat role. Check the role assigned to that moderator.

## Restore alerts without changing team permissions

Use `/sentinel alerts all` with a progress, review or admin role. In `/sus gui`, right-click the bell for the same action. Left-click checks the current setting.

The override ends on logout. Use `/sentinel alerts on` to restore role defaults or `/sentinel alerts off` to mute. The bare command toggles mute, so avoid using it as a status check.

> If chat disappears after reconnecting, check the normal role before changing thresholds.

## Trace one player with live PvP chat

With `sentinel.check`, run `/sentinel check Alex livepvp`. Stop early with `/sentinel check Alex stop`.

The private feed runs for 1,800 ticks, about 90 seconds at 20 TPS. Record the action, fast count, ping and any hold reason. The final history can include samples from before the watch.

> A blank feed can mean no confirmed cycles. Check the player's name, visibility and activity before drawing a conclusion.

## Compare missing chat with the flag log

Run `/flags newest Alex` with `sentinel.flags`, a review role or admin access. To look further back use `/flags all Alex 2`.

Newest displays up to eight recent rows. The multiplier is a count across the selected history. Compare UTC timestamps, player, rule and event type to avoid counting the same row twice.

> A stored progress row and a quiet review-only account are consistent with normal routing.

## Understand held samples and cooldowns

Run `/sentinel check Alex holds` during another exchange. Check `/sentinel network Alex` for connection context.

A hold excludes unreliable evidence. A cooldown limits repeated notifications. Independent fight rules have separate timers. The default analysis cooldown is 60 seconds. Some detectors have their own limits.

> An action visible in the private feed can be excluded from scoring. Record the reason alongside its timing.

## Find observations kept in Shadow Mode

Open `/sentinel shadow dashboard` and look up `/sentinel shadow history Alex` with staff check access.

Silent rules collect cases without sending ordinary review messages. Check the exact rule and its configured mode before investigating Discord delivery. Leave new checks silent while calibrating.

> A saved shadow case and an empty public alert log can both be correct.

## Separate Discord delivery from in-game routing

Have an administrator run `/sentinel test` and verify the message in the intended private channel.

A queued test confirms submission only. Review messages have separate Discord settings and rate limits. Routine progress in chat does not guarantee a webhook message.

> If the test arrives but a combat review does not, check combat-specific routing and the Discord cooldown.

## Capture a reproducible missing-alert report

Copy this checklist into a private staff ticket. Use a test alias when sharing outside the team.

**Build and time** — Sentinel version, Paper version and UTC time. **Action** — trigger, placement or hit. **Evidence** — live line, flag row, ping and TPS. **Delivery** — alert status, expected channel and actual result.

> Remove tokens, webhook URLs, network addresses and unrelated player details from screenshots.
