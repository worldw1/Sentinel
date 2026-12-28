## 1.9.1

- Verify server enrollment with `sentinel partners send` from the Paper console after enabling partner reporting. Run `sentinel partners` again to confirm HTTP 204.
- Show the configured server identity, destination host and delivery diagnostics. Manual sends have a one-minute cooldown. Automatic reports continue every 6,000 ticks.
- Reporting remains off by default. Only participating servers appear in the separate private dashboard. No player lists or console logs are uploaded.

## 1.9.0

- Added passive swap-back, explosives, consumables and network checks. Timing reviews now need evidence separated in time.
- Added optional GitHub release staging for Paper 1.21.11. Enable updates.enabled in config.yml and restart. Future compatible releases apply at the next restart.
- Added owner-configured, opt-in partner reports. No telemetry or remote downloads are enabled by default.
- Back up the server, stop Paper, replace the old JAR and restart. Run /sentinel compatibility. Live server testing remains necessary.
