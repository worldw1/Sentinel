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
    final YamlConfiguration data = new YamlConfiguration();
    final FightDesk fightDesk=new FightDesk(this);
    final Discord discord = new Discord(getLogger());
    final Totems totems = new Totems(this);
    private final GrimRoute grim = new GrimRoute(this);
    final Combat combat=new Combat();
    final Monitor monitor=new Monitor(this);
    final Diagnostics diagnostics=new Diagnostics(this);
    final ReviewDesk desk=new ReviewDesk(this);
    final FightReview fights=new FightReview(this);
    final CombatPrecision precision=new CombatPrecision(this);
    final AnchorRecorder recorder=new AnchorRecorder(this);
    final Investigation investigation=new Investigation(this);
    final SessionReview sessions=new SessionReview(this);
    final CombatBursts bursts=new CombatBursts(this);
    final ManualWeakness manualWeakness=new ManualWeakness(this);
    final AntiWeakness weakness = new AntiWeakness(this);
    private final ServerServices services=new ServerServices(this);
    Path runningJar(){return getFile().toPath();}
    final TimingLab timing=new TimingLab(this);
    final Quality quality=new Quality(this);
    final Casebook cases=new Casebook(this);
    final TotemBridge tg=new TotemBridge(this);
    final Patterns patterns=new Patterns(this);
    boolean enabled(String check){return !analysis.disabled.contains(check);}
    final Tools tools=new Tools(this);
    final Analysis analysis=new Analysis(this);
    final Panel panel = new Panel(this);
    private final Map<UUID,Float> directions=new HashMap<>();
    final CaseLab lab=new CaseLab(this);
    final StaffWatch staffWatch=new StaffWatch(this);
    final ShadowDesk shadow=new ShadowDesk(this);
    final Set<UUID> muted = new HashSet<>();
    final Set<UUID> allChat=new HashSet<>();
    boolean progressChat(Player staff){
        return allowed(staff,"progress")||allowed(staff,"admin")||
            (allChat.contains(staff.getUniqueId())&&allowed(staff,"review"));
    }
    @EventHandler public void clearChat(org.bukkit.event.player.PlayerQuitEvent event){
        allChat.remove(event.getPlayer().getUniqueId());
    }
    String alertStatus(Player staff){
        return "Sentinel chat • "+(muted.contains(staff.getUniqueId())?"muted":progressChat(staff)?"progress + reviews":
            allowed(staff,"review")?"reviews only":"no automatic alerts")+" • /sentinel alerts all | off | status";
    }
    private File file;
    boolean dirty;
    private double limit;

    public void onEnable() {
        getServer().getPluginManager().registerEvents(fightDesk,this);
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
        diagnostics.start();
        for(Listener listener:List.of(staffWatch,fights,precision,recorder,investigation,sessions,bursts,quality,tg,patterns,weakness,manualWeakness,timing))getServer().getPluginManager().registerEvents(listener,this);
        tg.start();
        getServer().getPluginManager().registerEvents(tools,this);
        getServer().getPluginManager().registerEvents(analysis,this);
        daily();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(totems,this);
        getServer().getPluginManager().registerEvents(panel,this);
        getServer().getPluginManager().registerEvents(combat,this);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            int tick = Bukkit.getCurrentTick();
            if(tick%1200==0){staffWatch.expire();staffWatch.refresh();}
            if(tick%20==0)fightDesk.audit();
            if(tick%100==0)staffWatch.tick();
            quality.tick(tick);
            bursts.tick(tick);
            timing.tick(tick);
            manualWeakness.tick(tick);
            tools.tick(tick);
            totems.tick(tick);
            combat.tick(tick);
            monitor.tick(tick);
            recorder.expire(tick);
            precision.tick(tick);
            lab.begin(tick);fights.tick(tick);lab.end();
            if(tick%20==0){panel.refresh();desk.expire();}
            anchors.values().removeIf(a -> tick - a.placed() > 200);
            hits.values().removeIf(h -> h.tick() != tick);
        }, 1, 1);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            long now = System.nanoTime();
            crystals.values().removeIf(c -> now - c.start() > 10_000_000_000L);
            directions.keySet().retainAll(crystals.keySet());
            daily();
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
        monitor.configure();timing.reset();
        quality.configure();
        sessions.configure();
        investigation.configure();
        recorder.configure();
        precision.configure();
        desk.configure();
        fights.configure();
        staffWatch.configure();
        bursts.clear();
        manualWeakness.reset();
        weakness.reset();
        analysis.configure();
        discord.configure(getDataFolder().toPath(),getConfig());
        services.start();
        limit = ms;
        targets.putAll(next);
    }

    void save() {
        staffWatch.flush();sessions.flush();
        if (!dirty) return;
        try {
            Path temp = file.toPath().resolveSibling("counts.tmp");
            Files.writeString(temp, data.saveToString());
            Files.move(temp, file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            dirty = false;
        } catch (IOException e) { getLogger().severe("Could not save counts.yml. Check disk access."); }
    }
    public void onDisable() { desk.flush(); precision.shutdown(); diagnostics.stop(); investigation.flush();services.close(); manualWeakness.reset(); if(file!=null)for(Player p:Bukkit.getOnlinePlayers())cases.baseline(p); tools.close();save(); discord.close(); }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void place(BlockPlaceEvent e) {
        long received=System.nanoTime();
        if(!e.canBuild())return;
        boolean fresh=e.getBlockPlaced().getBlockData() instanceof RespawnAnchor a && a.getCharges()==0;
        recorder.placed(e.getPlayer(),e.getBlockPlaced(),fresh,received);
        if(fresh){
            bursts.place(e.getPlayer(),"anchor");
            timing.anchorStart(e.getPlayer(),e.getBlockPlaced().getLocation());
            anchors.put(Pos.of(e.getBlockPlaced()), new Anchor(e.getPlayer().getUniqueId(), Bukkit.getCurrentTick(), false, false));
        }
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void broken(BlockBreakEvent e) { recorder.broken(e.getBlock()); anchors.remove(Pos.of(e.getBlock())); }

    @EventHandler(priority=EventPriority.MONITOR)
    public void interact(PlayerInteractEvent e) {
        long received=System.nanoTime();
        Block b = e.getClickedBlock();
        if (e.getAction()!=Action.RIGHT_CLICK_BLOCK || b==null || e.useInteractedBlock()==Event.Result.DENY
                || !(b.getBlockData() instanceof RespawnAnchor a)) return;
        recorder.interact(e.getPlayer(),b,e.getMaterial()==Material.GLOWSTONE,a.getCharges(),received);
        if(e.getMaterial()==Material.GLOWSTONE && a.getCharges()==0){timing.charge(e.getPlayer(),b.getLocation());investigation.event(e.getPlayer(),"anchor","charge interaction");}
        anchors.computeIfPresent(Pos.of(b), (key, value) -> value.interact(e.getPlayer().getUniqueId(),
                e.getMaterial()==Material.GLOWSTONE, a.getCharges(),Bukkit.getCurrentTick()));
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void blast(BlockExplodeEvent e) {
        var state = e.getExplodedBlockState();
        if (state==null || state.getType()!=Material.RESPAWN_ANCHOR) return;
        Anchor a = anchors.remove(Pos.of(state.getBlock()));
        if (a==null) return;
        if(a.armed())recorder.blast(Bukkit.getPlayer(a.owner()),state.getBlock().getLocation());
        if(a.armed())timing.blast(Bukkit.getPlayer(a.owner()),state.getBlock().getLocation());
        Kind kind = a.explosion(Bukkit.getCurrentTick());
        if(a.armed())investigation.event(Bukkit.getPlayer(a.owner()),"anchor","confirmed blast "+(Bukkit.getCurrentTick()-a.placed()+1)+"t");
        if(a.armed())sessions.anchor(Bukkit.getPlayer(a.owner()),state.getLocation(),Bukkit.getCurrentTick()-a.placed()+1);
        if(a.armed()){
            int duration=Bukkit.getCurrentTick()-a.placed()+1;
            fightDesk.record(Bukkit.getPlayer(a.owner()),"anchor-ticks",duration,duration>=1 && duration<=2);
        }
        if(kind!=null)bursts.anchor(Bukkit.getPlayer(a.owner()),Bukkit.getCurrentTick()-a.placed()+1);
        if(a.armed())analysis.anchor(Bukkit.getPlayer(a.owner()),Bukkit.getCurrentTick()-a.placed()+1,kind,a.armed()?Bukkit.getCurrentTick()-a.chargedAt():-1);
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void crystal(EntityPlaceEvent e) {
        if (e.getEntity() instanceof EnderCrystal && e.getPlayer()!=null) {
            long placed=System.nanoTime();
            fights.placement(e.getPlayer(),e.getEntity().getUniqueId(),e.getEntity().getLocation(),placed);
            precision.place(e.getPlayer(),e.getEntity().getUniqueId(),placed);
            bursts.place(e.getPlayer(),"crystal");
            timing.placement(e.getPlayer());
            directions.put(e.getEntity().getUniqueId(),e.getPlayer().getLocation().getYaw());
            crystals.put(e.getEntity().getUniqueId(), new Crystal(e.getPlayer().getUniqueId(), placed));
        }
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void attack(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof EnderCrystal) || !(e.getDamager() instanceof Player p)
            || e.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        UUID id = e.getEntity().getUniqueId();
        Crystal c = crystals.get(id);
        long now = System.nanoTime();
        if (c!=null && c.fast(p.getUniqueId(), now, 10000))
            hits.put(id, new Hit(p.getUniqueId(), Bukkit.getCurrentTick(), now-c.start()));
    }
    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void explode(EntityExplodeEvent e) {
        if (!(e.getEntity() instanceof EnderCrystal)) return;
        UUID id = e.getEntity().getUniqueId();
        Hit h = hits.remove(id);
        Float yaw=directions.remove(id);
        Crystal tracked=crystals.remove(id);
        if (tracked!=null && h!=null && h.tick()==Bukkit.getCurrentTick()){
            Player player=Bukkit.getPlayer(h.owner());
            if(player!=null)fights.crystal(player,id,h.nanos());
            if(player!=null)precision.confirmed(player,id,h.nanos());
            if(player!=null)investigation.broken(player,h.nanos());
            if(player!=null)sessions.crystal(player,h.nanos());
            if(player!=null && h.nanos()>=0)fightDesk.record(player,"crystal-ms",
                (int)Math.min(Integer.MAX_VALUE,h.nanos()/1000000L),h.nanos()<=50000000L);
            if(player!=null)bursts.crystal(player,h.nanos());
            if(player!=null)timing.crystal(player,tracked.start(),h.nanos());
            if(player!=null && yaw!=null) analysis.crystal(player,e.getLocation(),h.nanos(),
                limit,Math.abs(org.bukkit.Location.normalizeYaw(player.getLocation().getYaw()-yaw)));
        }
    }

    private void daily(){
        String date=java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString();
        String old=data.getString("daily.date","");
        if(date.equals(old))return;
        if(!old.isEmpty() && getConfig().getBoolean("discord.daily"))
            discord.send("UTC "+old+" | combat reviews "+data.getInt("daily.combat")+" | movement reviews "+
                data.getInt("daily.movement")+" | kick requests "+data.getInt("daily.punishment"));
        data.set("daily",null);data.set("daily.date",date);dirty=true;
    }

    boolean allowed(CommandSender s, String role) {
        return s.isOp() || getConfig().getStringList("roles."+role).stream().anyMatch(s::hasPermission);
    }
    private int count(String key) {
        long now=System.currentTimeMillis(), last=data.getLong(key+"-last");
        int raw=Review.current(data.getInt(key),last,now,getConfig().getInt("idle-minutes"));
        return Review.decay(raw,last,now,getConfig().getInt("decay-minutes",15));
    }
    void flag(UUID id, Kind kind, String details,String pattern) {
        Player p = Bukkit.getPlayer(id);
        if (p==null) return;
        int target = targets.get(kind);
        String key = id+"."+kind;
        Step step = Counter.add(count(key),target);
        data.set(key+"-last",System.currentTimeMillis());
        data.set(key, step.review()?0:step.count());
        data.set(id+".name", p.getName());
        dirty = true;
        boolean promote=step.review() && analysis.promote(id,kind);
        if(step.review() && !promote) details+=" • low sample or ratio";
        if (promote) data.set(id+".reviews."+kind, data.getLong(id+".reviews."+kind)+1);
        notice(p,kind+" | "+step.count()+"/"+target+" | "+details+(pattern.isEmpty()?"":" | "+pattern),promote || !pattern.isEmpty());
    }
    void report(Player player,String message) { notice(player,message,false); }
    void notice(Player p,String detail,boolean review) {
        if(!detail.startsWith("Manual"))staffWatch.flag(p,detail,review?"review":"progress");
        String id=p.getUniqueId().toString();
        String line=p.getName()+" | "+detail+" | "+quality.describe(p)+" • avg ping "+quality.average(p)+" ms";
        String lower=detail.toLowerCase(Locale.ROOT);

        if(review && !detail.startsWith("Manual"))fightDesk.remember(p,detail);
        if(review)precision.existingReview(p,lower);
        String route=lower.contains("kick requested")?"punishment":
            (lower.startsWith("airborne") || lower.startsWith("manual movement") ||
             (lower.startsWith("grim") && !lower.matches(".*(reach|hitbox|aim|interact|combat).*")))?"movement":"combat";
        if(data.contains("watchlist."+id))line="[WATCH] "+line;
        if(review) line="STAFF REVIEW • "+line;
        if(review||!detail.startsWith("Manual"))line+=" | "+investigation.describe(p,detail,review);
        String row=java.time.Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)+" "+line;
        data.set(id+".name",p.getName());
        Set<String> buckets=new LinkedHashSet<>(List.of(id+".history","recent",route.equals("punishment")?"movement":route));
        if(lower.contains("crystal")||lower.contains("anchor"))buckets.add("crystal");
        if(lower.contains("totem")||lower.contains("refill in"))buckets.add("totem");
        if(review){
            desk.freeze(p,detail);
            services.review();
            timing.reviewed(p.getUniqueId());
            cases.review(p,detail);
            daily();
            buckets.add("reviews");
            for(String path:List.of(id+".requests","daily."+route))data.set(path,data.getInt(path)+1);
        }
        for(String path:buckets) {
            var list=new ArrayList<>(data.getStringList(path));
            list.add(0,row);
            data.set(path,new ArrayList<>(list.subList(0,Math.min(27,list.size()))));
        }
        dirty=true;
        for(Player staff:Bukkit.getOnlinePlayers()) {
            boolean manual=detail.contains("Manual");
            if(staff.canSee(p)&&!muted.contains(staff.getUniqueId()) && (progressChat(staff) || (review && allowed(staff,"review"))
                    || (manual && ((detail.contains("AntiWeakness") && staff.hasPermission("sentinel.check.weakness")) || staff.hasPermission("sentinel.check") || allowed(staff,"admin")))))
                staff.sendMessage(net.kyori.adventure.text.Component.text("Sentinel » "+line,review?
                    net.kyori.adventure.text.format.NamedTextColor.RED:net.kyori.adventure.text.format.NamedTextColor.AQUA)
                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/sentinel inspect "+p.getName())));
        }
        if(review || detail.contains("Manual")) getLogger().info(line);
        if(review && discord.configured(route)){
            String extended=line+timing.evidence(p,detail);
            List<String> report=new ArrayList<>();
            report.add(extended);
            report.addAll(data.getStringList(id+".history"));
            discord.send(route,p.getUniqueId(),extended,report,id+"/"+route+"/"+detail.split(" [|•] ")[0]);
        }
    }

    @Override public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        boolean admin = allowed(s,"admin");
        String sub=args.length==0?"setup":args[0].toLowerCase(Locale.ROOT);
        if(cmd.getName().equalsIgnoreCase("sentinel") && sub.equals("session")){
            fightDesk.command(s,args,admin);return true;
        }
        if(cmd.getName().equalsIgnoreCase("alts")){staffWatch.allLinks(s,args);return true;}
        if(cmd.getName().equalsIgnoreCase("sentinel")&&sub.equals("alerts")&&s instanceof Player staff){
            if(!admin&&!allowed(s,"review")&&!allowed(s,"progress")){
                s.sendMessage("Requires sentinel.progress, sentinel.review or admin");return true;
            }
            UUID id=staff.getUniqueId();
            String option=args.length==1?"toggle":args[1].toLowerCase(Locale.ROOT);
            switch(option){
                case "status" -> {}
                case "off" -> muted.add(id);
                case "all" -> {allChat.add(id);muted.remove(id);}
                case "on" -> {allChat.remove(id);muted.remove(id);}
                case "toggle" -> {if(!muted.add(id))muted.remove(id);}
                default -> {s.sendMessage("/sentinel alerts [status|all|on|off]");return true;}
            }
            s.sendMessage(alertStatus(staff));
            s.sendMessage("All lasts until logout. Shadow observations stay silent. /flags newest shows logged alerts.");
            return true;
        }
        if(sub.equals("vpnfeed")){staffWatch.feed(s);return true;}
        if(sub.equals("vpnaudit")){staffWatch.vpnAudit(s);return true;}
        if(sub.equals("vpncheck")){staffWatch.vpncheck(s,args);return true;}
        if(sub.equals("accuracy")){staffWatch.feedback(s);return true;}
        if(sub.equals("staff")){staffWatch.assignments(s);return true;}
        if(cmd.getName().equalsIgnoreCase("sus")){staffWatch.sus(s,args);return true;}
        if(sub.equals("sus")){staffWatch.sus(s,Arrays.copyOfRange(args,1,args.length));return true;}
        if(cmd.getName().equalsIgnoreCase("flags")){staffWatch.show(s,args);return true;}
        if(sub.equals("flags")){staffWatch.show(s,Arrays.copyOfRange(args,1,args.length));return true;}
        if(sub.equals("alt")||sub.equals("alts")){staffWatch.linked(s,args);return true;}
        if(sub.equals("vpn")){staffWatch.vpn(s);return true;}
        if(sub.equals("evidence")&&args.length==3&&args[2].equalsIgnoreCase("export")){
            if(!admin&&!s.hasPermission("sentinel.moderate")){s.sendMessage("Moderator access required.");return true;}
            sub="export";
        }
        if(lab.command(s,sub,args,admin))return true;
        if(shadow.command(s,sub,args,admin))return true;
        if(desk.command(s,sub,args,admin))return true;
        if(fights.command(s,sub,args))return true;
        if(precision.command(s,sub,args,admin))return true;
        if(investigation.command(s,sub,args,admin))return true;
        if(services.command(s,sub,args,admin))return true;
        if(sessions.command(s,sub,args,admin))return true;
        if(bursts.command(s,sub,args,admin))return true;
        if(sub.equals("check")&&args.length==3&&Set.of("timinghotbar","timingreaction").contains(args[2].toLowerCase(Locale.ROOT))){
            return timing.command(s,sub,new String[]{args[0],args[1],args[2].substring(6)});
        }
        if(timing.command(s,sub,args))return true;
        if(cases.command(s,sub,args,admin))return true;
        if(tools.run(s,sub,args,admin))return true;
        if(sub.equals("grimflag")) {
            if(s==Bukkit.getConsoleSender()) grim.receive(args);
            return true;
        }
        if(sub.equals("check") && args.length==3) {
            boolean active=admin || s.hasPermission("sentinel.check.weakness");
            Player p=Bukkit.getPlayerExact(args[1]);
            if(args[2].equalsIgnoreCase("weakness")) {
                s.sendMessage(active?manualWeakness.start(s,p):"Requires sentinel.check.weakness.");
                return true;
            }
            if(args[2].equalsIgnoreCase("stop") && p!=null && manualWeakness.running(p) && active) {
                manualWeakness.end(p,"stopped by "+s.getName(),true);
                s.sendMessage("Manual Weakness test stopped.");
                return true;
            }
        }
        if(sub.equals("check") && (admin || s.hasPermission("sentinel.check"))) {
            if (args.length<2 || args.length>3) {
                s.sendMessage("/sentinel check <player> [totem|movement|combat|inventory|packets|crystal|weakness|anchor|aim|all|ms|hotbar|refill|reaction|consistency|full|stop]");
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

        if(sub.equals("gui") && s instanceof Player staff) {
            panel.open(staff); return true;
        }
        if(sub.equals("grim") && admin) {
            s.sendMessage(grim.prepare()); return true;
        }
        if (args.length==2 && List.of("stats","inspect","logs").contains(sub)) {
            Player p = Bukkit.getPlayerExact(args[1]);
            String id = p!=null ? p.getUniqueId().toString() : data.getKeys(false).stream()
                .filter(k -> args[1].equalsIgnoreCase(data.getString(k+".name"))).findFirst().orElse(null);
            if (id==null||p!=null&&s instanceof Player v&&!v.canSee(p)) { s.sendMessage("No stored player with that name."); return true; }
            s.sendMessage("§bSentinel • "+args[1]+combat.context(p));
            s.sendMessage(analysis.summary(UUID.fromString(id)));
            if(sub.equals("inspect")&&staffWatch.access(s)){
                staffWatch.profile(s,UUID.fromString(id));
                if(p!=null)s.sendMessage(quality.describe(p));
            }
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
                    s.sendMessage("/sentinel clicks <player> • aim <player> • history <player> • coverage");
                    s.sendMessage("/sentinel status • flight <player> • check <player> [movement|combat|inventory|packets|crystal|weakness|anchor|aim|all|stop]");
                    s.sendMessage("GrimAC "+(Bukkit.getPluginManager().isPluginEnabled("GrimAC")?"installed":"absent")+" • /sentinel grim prepares routing");
                    s.sendMessage("Totems "+(totems.external()?"handled by TotemGuard":"active")+" • /sentinel check <player>");
                    s.sendMessage("/sentinel diagnose • connection • timeline • compare • falsepositive • report • compatibility • checks • totemresult");
                    s.sendMessage("/sentinel top • watchlist • evidence • export • spectate • return • freeze • unfreeze • reset");
                    s.sendMessage("/sentinel investigate <player> • case • verdict");
                    s.sendMessage("/sentinel gui • alerts [status|all|on|off] • inspect <player> • logs <player>");
                    s.sendMessage("/sentinel target <check> <number>");
                    s.sendMessage("/sentinel role <progress|review|admin> <add|remove> <permission>");
                    s.sendMessage("Discord "+(discord.ready()?"configured":"off")+" • Save URL in plugins/Sentinel/webhook.txt");
                    s.sendMessage("/sentinel profile <player> • /sentinel replay <player>");
                    s.sendMessage("/sentinel updates • /sentinel partners • check <player> network|explosives|consumables|swapback|burst|recent");
                    s.sendMessage("/sentinel ms <player> • live <player|stop> • check <player> full");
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
