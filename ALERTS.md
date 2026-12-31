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
