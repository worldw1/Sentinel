package dev.sentinel;

import org.bukkit.event.*;
import ac.grim.grimac.api.events.FlagEvent;

// Isolated so the rest of Sentinel can run without Grim.
@SuppressWarnings("removal")
final class GrimEvents implements Listener {
    private final Monitor monitor;
    GrimEvents(Monitor monitor) { this.monitor=monitor; }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void onFlag(FlagEvent event) {
        if (event.getClass()!=FlagEvent.class) return;
        var id=event.getUser().getUniqueId();
        var check=event.getCheck().getCheckName();
        if (id!=null && check!=null) monitor.flag(id,check);
    }
}
