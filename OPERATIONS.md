# Server operator checklist

Sentinel 2.2.4 · Paper 1.21.11 · [worldw1](https://github.com/worldw1/Sentinel)

For Paper 1.21.11 and Java 21. Work on a staging copy first. Keep credentials and private player records outside public issues.

## Install one plugin build and verify startup

Download the JAR and SHA256SUMS from the [2.2.4 release](https://github.com/worldw1/Sentinel/releases/tag/v2.2.4). Compare the JAR digest with its own line in the checksum file.

Stop Paper, back up the plugin directory and place one Sentinel JAR in `plugins/`. Start Paper and check the loaded version and `/sentinel status`. Keep the previous build outside the plugin directory.

> On macOS, run `shasum -a 256 Sentinel-2.2.4.jar` in the download folder. Compare the complete digest before installing.

## Grant the smallest useful staff role

Test a non-operator account. Grant `sentinel.sus` for the queue, `sentinel.flags` for the log or `sentinel.check` for passive observations as needed.

The default chat roles are `sentinel.progress` and `sentinel.review`. Network lookups require `sentinel.alt` or administrator access. Keep `sentinel.check.weakness` separate because the active test changes gameplay.

> A log reader can inspect stored rows without receiving every progress message. Test the actual role after reconnecting.

## Check Grim and TotemGuard integration

Run `/sentinel compatibility` after a full restart. Record plugin versions and which listeners are active.

Leave movement enforcement with Grim and refill analysis with TotemGuard. Verify that the relevant integration is detected before interpreting missing Sentinel samples. Review one event across plugins using its timestamp.

> Two messages about the same action can describe the same evidence. Count the exchange once in a staff report.

## Connect and test a private Discord webhook

Save the URL as a single line in `plugins/Sentinel/webhook.txt` or set `SENTINEL_WEBHOOK` and restart. The environment variable takes precedence.

Use `/sentinel reload` after editing the file and `/sentinel test` to send a test. Confirm actual receipt in the private channel. If necessary inspect console errors after redacting sensitive values.

> If the webhook is exposed, rotate it in Discord and replace the active secret. Never post the URL in chat or a GitHub issue.

## Diagnose connection quality holds

Start with `/sentinel network Alex` and check whether Alex just joined, teleported, changed modes or was frozen by staff.

The quality gate checks survival mode, server lag, ping over 180 ms, jitter and recent disruptions. The default grace period is 40 ticks. Identified Bedrock clients are skipped by default.

> After a lag spike, wait for a stable interval and repeat the same observation. Avoid lowering every threshold to recover missing samples.

## Preview VPN policy before enforcing it

In the existing `vpn` section set `audit-only` to `true` for a trial. Reload, then use `/sentinel vpnaudit`, `/sentinel vpncheck Alex` and `/sentinel vpnfeed`.

Check the packaged list, active feed, custom ranges and exceptions. Verify proxy forwarding when no public address appears. A separate connection cap can still apply in audit mode.

> A packaged match and an active miss can reflect a list refresh. Check the current policy line before changing any exception.

## Investigate shared accounts without exposing addresses

Run `/sentinel alt Alex` for possible links, then `/sentinel alt Alex Sam` to compare two retained records.

Look for shared UTC days and the longest consecutive run on one network. A common date only shows both records include that date. Households, campuses and reused addresses can produce links.

> The default retention is 30 days. An empty comparison outside that window cannot establish whether people ever shared a connection.

## Plan updates and recovery

Check `/sentinel updates`. Automatic downloads default to off. To opt in, change `enabled` inside the existing `updates` section and reload. The default interval is 360 minutes.

Use `sentinel updates check` from the server console for a manual check. Plan a restart to apply a staged build. Confirm the loaded version and integrations after restart.

> Before rollback, stop Paper and inspect the update directory for staged replacements. Restore the matching backed-up JAR and data, then verify startup.
