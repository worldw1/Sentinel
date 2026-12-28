package dev.sentinel;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;

final class AntiWeakness implements Listener {
    private final Sentinel app;
    private final Map<UUID,WeaknessWindow> windows = new HashMap<>();
    AntiWeakness(Sentinel app) { this.app = app; }
    void reset() { windows.clear(); }
    void discard(UUID id) {
        WeaknessWindow state=windows.get(id);
        if(state!=null)state.discardEvidence();
    }
    private boolean eligible(Player p) {
        return !app.manualWeakness.running(p) && app.enabled("AntiWeakness") && app.analysis.healthy(p)
            && !p.hasPotionEffect(PotionEffectType.STRENGTH);
    }
    private boolean sword(ItemStack item) {
        return item != null && item.getType().name().endsWith("_SWORD");
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void held(PlayerItemHeldEvent event) {
        Player p = event.getPlayer();
        var inv = p.getInventory();
        var state = windows.get(p.getUniqueId());
        boolean valid = p.hasPotionEffect(PotionEffectType.WEAKNESS)
            && !sword(inv.getItem(event.getPreviousSlot())) && sword(inv.getItem(event.getNewSlot()))
            && eligible(p);
        if (valid) state = windows.computeIfAbsent(p.getUniqueId(), k -> new WeaknessWindow());
        if (state != null) state.select(Bukkit.getCurrentTick(), event.getNewSlot(), valid);
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void potion(EntityPotionEffectEvent e) {
        if (e.getModifiedType() == PotionEffectType.WEAKNESS || e.getModifiedType() == PotionEffectType.STRENGTH) {
            var state = windows.get(e.getEntity().getUniqueId());
            if (state != null) state.select(0, -1, false);
        }
    }
    @EventHandler public void quit(PlayerQuitEvent e) { windows.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void death(PlayerDeathEvent e) { windows.remove(e.getEntity().getUniqueId()); }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e) { windows.remove(e.getPlayer().getUniqueId()); }

    // Called once per confirmed self-placed crystal explosion, before a possible new effect.
    void confirmed(Player p, boolean crystalA) {
        UUID id = p.getUniqueId();
        int tick = Bukkit.getCurrentTick();
        var state = windows.get(id);
        int gap = state == null ? -1 : state.consume(tick, p.getInventory().getHeldItemSlot());
        if (!eligible(p)) return;
        if (p.hasPotionEffect(PotionEffectType.WEAKNESS)) {
            if (gap >= 0 && sword(p.getInventory().getItemInMainHand()) && app.enabled("AntiWeaknessB")
                    && state.repeated(tick))
                app.notice(p,"AntiWeaknessB | 3 rapid sword swaps to crystal breaks in 200t | last "+gap+"t | manual swaps possible",true);
            return;
        }
        if (!crystalA || !app.getConfig().getBoolean("anti-weakness.active", false)) return;
        var window = windows.computeIfAbsent(id, k -> new WeaknessWindow());
        if (window.trigger(tick)) {
            Bukkit.getScheduler().runTask(app, () -> {
                if (windows.get(id) != window || !p.isOnline() || p.isDead() || !eligible(p)
                        || p.hasPotionEffect(PotionEffectType.WEAKNESS)) return;
                if (p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 40, 0)))
                    app.report(p, "AntiWeakness | applied Weakness I for 40 ticks after two CrystalA flags");
            });
        }
    }
}
