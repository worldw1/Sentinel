package dev.sentinel;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;

final class ManualWeakness implements Listener {
    private static final int DURATION = 100;
    private static final class Trial {
        final int start = Bukkit.getCurrentTick();
        final PunchWindow punches = new PunchWindow();
        final WeaknessWindow swaps = new WeaknessWindow();
        UUID attacked;
        int tick, gap;
        boolean flagged;
    }
    private final Sentinel app;
    private final Map<UUID,Trial> trials = new HashMap<>();
    private final Map<UUID,Integer> cooldown = new HashMap<>();
    ManualWeakness(Sentinel app) { this.app = app; }
    boolean running(Player p) { return trials.containsKey(p.getUniqueId()); }
    private boolean ready(Player p) {
        return p.isOnline() && !p.isDead() && app.enabled("AntiWeakness") && app.analysis.healthy(p)
            && !p.hasPotionEffect(PotionEffectType.STRENGTH);
    }
    String start(CommandSender sender, Player p) {
        if (p == null) return "Choose an online player.";
        UUID id = p.getUniqueId();
        if (running(p)) return "A manual Weakness test is already running.";
        if (!ready(p) || p.hasPotionEffect(PotionEffectType.WEAKNESS))
            return "Test unavailable. Check survival mode, effects, connection quality and AntiWeakness settings.";
        Integer last = cooldown.get(id);
        if (last != null && Bukkit.getCurrentTick()-last < 1200) return "Manual Weakness test on cooldown.";
        if (!p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS,DURATION,0)) || !ours(p))
            return "Could not apply Weakness. Test cancelled.";
        trials.put(id,new Trial());
        cooldown.put(id,Bukkit.getCurrentTick());
        app.report(p,"Manual AntiWeakness | started by "+sender.getName()+" for 100 ticks");
        return "Testing "+p.getName()+" for 100 ticks. Use /sentinel check "+p.getName()+" stop to end early.";
    }
    private boolean ours(Player p) {
        var effect=p.getPotionEffect(PotionEffectType.WEAKNESS);
        return effect!=null && effect.getAmplifier()==0 && effect.getDuration()>0 && effect.getDuration()<=DURATION;
    }
    void end(Player p,String reason,boolean remove) {
        var t=trials.remove(p.getUniqueId());
        if (t==null) return;
        if (remove && ours(p)) p.removePotionEffect(PotionEffectType.WEAKNESS);
        app.report(p,"Manual AntiWeakness | "+reason+(t.flagged?" | review recorded":" | inconclusive"));
    }
    void reset() {
        for (Player p:Bukkit.getOnlinePlayers()) if (running(p)) end(p,"stopped",true);
        trials.clear();
    }
    void tick(int now) {
        if (now%100==0) cooldown.values().removeIf(n->now-n>=1200);
        if (trials.isEmpty()) return;
        for (UUID id:List.copyOf(trials.keySet())) {
            Player p=Bukkit.getPlayer(id);
            var t=trials.get(id);
            if (p==null) trials.remove(id);
            else if(t!=null && (now-t.start>=DURATION || !ready(p) || !ours(p))) end(p,"ended",true);
        }
    }
    private Trial live(Player p) {
        var t=trials.get(p.getUniqueId());
        return t!=null && !t.flagged && Bukkit.getCurrentTick()-t.start<DURATION && ready(p) && ours(p)?t:null;
    }
    private void flag(Player p,Trial t,String detail) {
        t.flagged=true;
        app.notice(p,"Manual AntiWeakness | crystal "+detail+" | manual play possible",true);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void attempt(PrePlayerAttackEntityEvent e) {
        if (!e.willAttack() || !(e.getAttacked() instanceof EnderCrystal c)) return;
        Player p=e.getPlayer();
        Trial t=live(p);
        if (t!=null && p.getInventory().getItemInMainHand().getType().isAir()
                && t.punches.punch(c.getUniqueId(),Bukkit.getCurrentTick()))
            flag(p,t,"8 empty-hand attempts on distinct ticks within 20t");
    }
    private boolean sword(ItemStack i) { return i!=null && i.getType().name().endsWith("_SWORD"); }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void held(PlayerItemHeldEvent e) {
        var t=live(e.getPlayer());
        if(t==null)return;
        var inv=e.getPlayer().getInventory();
        t.swaps.select(Bukkit.getCurrentTick(),e.getNewSlot(),
            !sword(inv.getItem(e.getPreviousSlot())) && sword(inv.getItem(e.getNewSlot())));
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void hit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof EnderCrystal c) || !(e.getDamager() instanceof Player p)
                || e.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        var t=live(p);
        if(t==null)return;
        t.tick=Bukkit.getCurrentTick();
        t.gap=t.swaps.consume(t.tick,p.getInventory().getHeldItemSlot());
        t.attacked=t.gap>=0 && sword(p.getInventory().getItemInMainHand())?c.getUniqueId():null;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void explode(EntityExplodeEvent e) {
        if (!(e.getEntity() instanceof EnderCrystal c))return;
        for (var entry:trials.entrySet()) {
            var t=entry.getValue();
            if (t.tick!=Bukkit.getCurrentTick() || !c.getUniqueId().equals(t.attacked)) continue;
            Player p=Bukkit.getPlayer(entry.getKey());
            if (p!=null && live(p)==t) flag(p,t,"sword swap to break "+t.gap+"t");
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void changed(EntityPotionEffectEvent e) {
        if(e.getEntity() instanceof Player p && e.getModifiedType()==PotionEffectType.WEAKNESS && running(p))
            end(p,"effect changed or expired",false);
    }
    @EventHandler public void quit(PlayerQuitEvent e) {end(e.getPlayer(),"disconnected",true);}
    @EventHandler public void death(PlayerDeathEvent e) {end(e.getEntity(),"died",false);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void teleport(PlayerTeleportEvent e) {end(e.getPlayer(),"teleported",true);}
}
