package dev.sentinel;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.RespawnAnchor;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static dev.sentinel.Counter.*;

public final class Sentinel extends JavaPlugin implements Listener {
    private record Pos(UUID world, int x, int y, int z) {
        static Pos of(Block b) { return new Pos(b.getWorld().getUID(), b.getX(), b.getY(), b.getZ()); }
    }
    private record Hit(UUID owner, int tick, long nanos) {}
    private final Map<Pos, Anchor> anchors = new HashMap<>();
    private final Map<UUID, Crystal> crystals = new HashMap<>();
    private final Map<UUID, Hit> hits = new HashMap<>();
    private final Map<Kind,Integer> targets = new EnumMap<>(Kind.class);
    private final YamlConfiguration data = new YamlConfiguration();
    private final Discord discord = new Discord(getLogger());
    private final Totems totems = new Totems(this);
    private final GrimRoute grim = new GrimRoute(this);
    final Combat combat=new Combat();
    private final Monitor monitor=new Monitor(this);
    private final Panel panel = new Panel();
    private final Set<UUID> muted = new HashSet<>();
    private File file;
    private boolean dirty;
    private double limit;

    public void onEnable() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();
        file = new File(getDataFolder(), "counts.yml");
        try {
            if (file.exists()) data.load(file);
            configure();
        } catch (Exception e) {
            getLogger().severe("Check config.yml and counts.yml. Existing counts were left untouched.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        monitor.start();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(totems,this);
        getServer().getPluginManager().registerEvents(panel,this);
        getServer().getPluginManager().registerEvents(combat,this);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            int tick = Bukkit.getCurrentTick();
            totems.tick(tick);
            combat.tick(tick);
            monitor.tick(tick);
            anchors.values().removeIf(a -> tick - a.placed() > 2);
            hits.values().removeIf(h -> h.tick() != tick);
        }, 1, 1);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            long now = System.nanoTime();
            crystals.values().removeIf(c -> now - c.start() > 2_000_000_000L);
            save();
        }, 100, 100);
    }

    private void configure() throws IOException {
        double ms = getConfig().getDouble("crystal-ms");
        if (!(ms > 0 && ms <= 1000)) throw new IllegalArgumentException();
        var next = new EnumMap<Kind,Integer>(Kind.class);
        for (Kind kind : Kind.values()) {
            int target = getConfig().getInt("targets." + kind);
            if (target < 1) throw new IllegalArgumentException();
            next.put(kind, target);
        }
        monitor.configure();
        discord.configure(getDataFolder().toPath(), getConfig().getBoolean("discord-reviews"));
        limit = ms;
        targets.putAll(next);
    }

    private void save() {
        if (!dirty) return;
        try {
            Path temp = file.toPath().resolveSibling("counts.tmp");
            Files.writeString(temp, data.saveToString());
            Files.move(temp, file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            dirty = false;
        } catch (IOException e) { getLogger().severe("Could not save counts.yml. Check disk access."); }
    }
    public void onDisable() { save(); discord.close(); }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void place(BlockPlaceEvent e) {
        if (e.canBuild() && e.getBlockPlaced().getBlockData() instanceof RespawnAnchor a && a.getCharges()==0)
            anchors.put(Pos.of(e.getBlockPlaced()), new Anchor(e.getPlayer().getUniqueId(), Bukkit.getCurrentTick(), false, false));
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void broken(BlockBreakEvent e) { anchors.remove(Pos.of(e.getBlock())); }

    @EventHandler(priority=EventPriority.MONITOR)
    public void interact(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (e.getAction()!=Action.RIGHT_CLICK_BLOCK || b==null || e.useInteractedBlock()==Event.Result.DENY
                || !(b.getBlockData() instanceof RespawnAnchor a)) return;
        anchors.computeIfPresent(Pos.of(b), (key, value) -> value.interact(e.getPlayer().getUniqueId(),
                e.getMaterial()==Material.GLOWSTONE, a.getCharges()));
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void blast(BlockExplodeEvent e) {
        var state = e.getExplodedBlockState();
        if (state==null || state.getType()!=Material.RESPAWN_ANCHOR) return;
        Anchor a = anchors.remove(Pos.of(state.getBlock()));
        if (a==null) return;
        Kind kind = a.explosion(Bukkit.getCurrentTick());
        if (kind!=null) flag(a.owner(), kind, "macro review");
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void crystal(EntityPlaceEvent e) {
        if (e.getEntity() instanceof EnderCrystal && e.getPlayer()!=null)
            crystals.put(e.getEntity().getUniqueId(), new Crystal(e.getPlayer().getUniqueId(), System.nanoTime()));
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void attack(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof EnderCrystal) || !(e.getDamager() instanceof Player p)
            || e.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        UUID id = e.getEntity().getUniqueId();
        Crystal c = crystals.get(id);
        long now = System.nanoTime();
        if (c!=null && c.fast(p.getUniqueId(), now, limit))
            hits.put(id, new Hit(p.getUniqueId(), Bukkit.getCurrentTick(), now-c.start()));
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void explode(EntityExplodeEvent e) {
        if (!(e.getEntity() instanceof EnderCrystal)) return;
        UUID id = e.getEntity().getUniqueId();
        Hit h = hits.remove(id);
        if (crystals.remove(id)!=null && h!=null && h.tick()==Bukkit.getCurrentTick())
            flag(h.owner(), Kind.CRYSTAL, String.format(Locale.ROOT,"%.4f ms", h.nanos()/1e6));
    }

    private boolean allowed(CommandSender s, String role) {
        return s.isOp() || getConfig().getStringList("roles."+role).stream().anyMatch(s::hasPermission);
    }
    private int count(String key) {
        return Review.current(data.getInt(key),data.getLong(key+"-last"),System.currentTimeMillis(),getConfig().getInt("idle-minutes"));
    }
    void flag(UUID id, Kind kind, String details) {
        Player p = Bukkit.getPlayer(id);
        if (p==null) return;
        int target = targets.get(kind);
        String key = id+"."+kind;
        Step step = Counter.add(count(key),target);
        data.set(key+"-last",System.currentTimeMillis());
        data.set(key, step.review()?0:step.count());
        data.set(id+".name", p.getName());
        dirty = true;
        if (step.review()) data.set(id+".reviews."+kind, data.getLong(id+".reviews."+kind)+1);
        notice(p,kind+" | "+step.count()+"/"+target+" | "+details,step.review());
    }
    void report(Player player,String message) { notice(player,message,false); }
    void notice(Player p,String detail,boolean review) {
        String id=p.getUniqueId().toString();
        String line=p.getName()+" | "+detail+" | "+p.getPing()+" ms ping | "+String.format(Locale.ROOT,"%.1f TPS",Bukkit.getTPS()[0]);
        if(review) line="STAFF REVIEW • "+line;
        String row=java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)+" "+line;
        data.set(id+".name",p.getName());
        for(String path:List.of(id+".history","recent")) {
            var list=new ArrayList<>(data.getStringList(path));
            list.add(0,row);
            data.set(path,new ArrayList<>(list.subList(0,Math.min(27,list.size()))));
        }
        dirty=true;
        for(Player staff:Bukkit.getOnlinePlayers()) {
            boolean manual=detail.startsWith("Manual");
            if(!muted.contains(staff.getUniqueId()) && (allowed(staff,"progress") || (review && allowed(staff,"review"))
                    || (manual && (staff.hasPermission("sentinel.check") || allowed(staff,"admin")))))
                staff.sendMessage("§bSentinel §8» "+(review?"§c":"§f")+line);
        }
        if(review || detail.startsWith("Manual")) getLogger().info(line);
        if(review) discord.send(line);
    }

    @Override public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        boolean admin = allowed(s,"admin");
        String sub=args.length==0?"setup":args[0].toLowerCase(Locale.ROOT);
        if(sub.equals("grimflag")) {
            if(s==Bukkit.getConsoleSender()) grim.receive(args);
            return true;
        }
        if(sub.equals("check") && (admin || s.hasPermission("sentinel.check"))) {
            if (args.length<2 || args.length>3) {
                s.sendMessage("/sentinel check <player> [totem|movement|combat|inventory|packets|all|stop]");
                return true;
            }
            Player target=Bukkit.getPlayerExact(args[1]);
            String mode=args.length==2?"totem":args[2].toLowerCase(Locale.ROOT);
            if (mode.equals("stop") && target!=null) totems.cancel(target);
            s.sendMessage(mode.equals("totem")?totems.watch(target):monitor.watch(target,mode));
            return true;
        }
        if (!admin && !allowed(s,"review") && !allowed(s,"progress")) {
            s.sendMessage("Sentinel | Staff permission required."); return true;
        }
        if(sub.equals("flight") && args.length==2) {
            Player target=Bukkit.getPlayerExact(args[1]);
            s.sendMessage(target==null?"Choose an online player.":monitor.progress(target));
            return true;
        }
        if(sub.equals("status")) {
            s.sendMessage(monitor.status());
            s.sendMessage(String.format(Locale.ROOT,"TPS %.1f • online %d • Discord %s",Bukkit.getTPS()[0],Bukkit.getOnlinePlayers().size(),discord.ready()?"ready":"off"));
            return true;
        }
        if(sub.equals("alerts") && s instanceof Player staff) {
            if(!muted.add(staff.getUniqueId())) muted.remove(staff.getUniqueId());
            s.sendMessage(muted.contains(staff.getUniqueId())?"Alerts muted":"Alerts enabled");
            return true;
        }
        if(sub.equals("gui") && s instanceof Player staff) {
            panel.open(staff,data.getStringList("recent")); return true;
        }
        if(sub.equals("grim") && admin) {
            s.sendMessage(grim.prepare()); return true;
        }
        if (args.length==2 && List.of("stats","inspect","logs").contains(sub)) {
            Player p = Bukkit.getPlayerExact(args[1]);
            String id = p!=null ? p.getUniqueId().toString() : data.getKeys(false).stream()
                .filter(k -> args[1].equalsIgnoreCase(data.getString(k+".name"))).findFirst().orElse(null);
            if (id==null) { s.sendMessage("No stored player with that name."); return true; }
            s.sendMessage("§bSentinel • "+args[1]+combat.context(p));
            if (!sub.equals("stats")) data.getStringList(id+".history").stream().limit(8).forEach(s::sendMessage);
            if (sub.equals("logs")) return true;
            for (Kind k:Kind.values()) s.sendMessage(k+" "+count(id+"."+k)+"/"+targets.get(k)
                    +" • reviews "+data.getLong(id+".reviews."+k));
            return true;
        }
        if (!admin) { s.sendMessage("/sentinel stats <player>"); return true; }
        String action = args.length>0 ? args[0].toLowerCase(Locale.ROOT) : "setup";
        try {
            switch(action) {
                case "reload" -> { reloadConfig(); configure(); s.sendMessage("Sentinel settings loaded."); }
                case "test" -> s.sendMessage(discord.send("Test from Sentinel. No violation recorded.")
                        ?"Test queued. Check Discord and console.":"Webhook disabled, missing or queue full.");
                case "target" -> {
                    if (args.length!=3) return false;
                    Kind k = Kind.valueOf(args[1].toUpperCase(Locale.ROOT));
                    int target = Integer.parseInt(args[2]);
                    if (target<1) throw new IllegalArgumentException();
                    targets.put(k,target);
                    getConfig().set("targets."+k,target);
                    saveConfig();
                    s.sendMessage(k+" review target set to "+target);
                }
                case "role" -> {
                    if (args.length!=4 || !List.of("progress","review","admin").contains(args[1])
                            || !List.of("add","remove").contains(args[2]) || !args[3].matches("[a-zA-Z0-9._-]+")) return false;
                    String path = "roles."+args[1];
                    var nodes = new LinkedHashSet<>(getConfig().getStringList(path));
                    if (args[2].equals("add")) nodes.add(args[3]); else nodes.remove(args[3]);
                    getConfig().set(path,new ArrayList<>(nodes)); saveConfig();
                    s.sendMessage(path+" "+nodes);
                }
                default -> {
                    s.sendMessage("§bSentinel • Paper 1.21.11 §f"+targets+" • crystal ≤ "+limit+" ms");
                    for (String role : List.of("progress","review","admin"))
                        s.sendMessage(role+" "+getConfig().getStringList("roles."+role));
                    s.sendMessage(monitor.status());
                    s.sendMessage("/sentinel status • flight <player> • check <player> [movement|combat|inventory|packets|all|stop]");
                    s.sendMessage("GrimAC "+(Bukkit.getPluginManager().isPluginEnabled("GrimAC")?"installed":"absent")+" • /sentinel grim prepares routing");
                    s.sendMessage("Totems "+(totems.external()?"handled by TotemGuard":"active")+" • /sentinel check <player>");
                    s.sendMessage("/sentinel gui • alerts • inspect <player> • logs <player>");
                    s.sendMessage("/sentinel target <check> <number>");
                    s.sendMessage("/sentinel role <progress|review|admin> <add|remove> <permission>");
                    s.sendMessage("Discord "+(discord.ready()?"configured":"off")+" • Save URL in plugins/Sentinel/webhook.txt");
                    s.sendMessage("/sentinel reload • /sentinel test • /sentinel stats <player>");
                    if (s instanceof Player player) {
                        var menu = net.kyori.adventure.text.Component.empty();
                        for (String option : List.of("role review add ", "target ANCHOR3TICK ", "test", "stats ")) {
                            menu = menu.append(net.kyori.adventure.text.Component.text(" ["+option.split(" ")[0]+"] ",
                                    net.kyori.adventure.text.format.NamedTextColor.AQUA)
                                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.suggestCommand("/sentinel "+option)));
                        }
                        player.sendMessage(menu);
                    }
                }
            }
        } catch (Exception ex) { s.sendMessage("Invalid settings. Check config.yml and webhook.txt."); }
        return true;
    }
}
