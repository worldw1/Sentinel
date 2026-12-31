package dev.sentinel;

import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import java.util.*;
import java.time.Instant;
import java.nio.file.*;
import java.io.IOException;

final class Casebook {
    private final Sentinel app;
    static final List<String> checks=List.of("ANCHOR1TICK","ANCHOR2TICK","ANCHOR3TICK","AnchorConsistency",
        "AnchorD","AnchorE","CrystalA","CrystalB","CrystalC","CrystalD","CrystalE","AutoTotem","AutoTotemB",
        "AutoTotemC","AutoTotemD","AutoTotemF","AutoRefill","AutoXP","AutoPot","AutoGap","AutoMend","AutoPearl",
        "AnchorF","CrystalF","CrystalG","AutoTotemG","AutoPotB","AutoRefillB","MacroA","InventoryMove","AntiWeakness","AnchorG","CrystalH","AntiWeaknessB","AutoTotemH","CrystalI","CrystalJ","CrystalK","AnchorH","AnchorI","AutoTotemI","AutoTotemJ","AutoGapB","AutoPotC","AutoPearlB","AutoMendB","AutoToolA","CrystalBurst","AnchorBurst","DoubleHand","ClosePlace","CrystalPhasePair","CrystalBasePhasePair","AnchorToCrystalPhasePair","CrystalToAnchorPhasePair","AnchorPhasePair","SafeAnchorPhasePair","AnchorToCrystal","CrystalToAnchor","CrystalPredictC","CrystalReplaceB","CrystalChainC","CrystalRecoveryB","CrystalTargetSync","AnchorMacroC","AnchorChainB","SafeAnchorB","AnchorRecoveryB","AutoObsidianC","AutoWebC","AutoGapC","AutoShieldC","CombatSequenceC","HotbarPatternB","CrystalPredictionB","CrystalReplace","CrystalBurstC","CrystalInventorySync","CrystalDamageResponse","AnchorMacroB","AnchorSwapBack","AnchorChain","SafeAnchorAdaptive","AutoObsidianB","AutoWebB","AutoPearlCatch","AutoShieldB","AutoToolB","CombatSequenceB","CrystalAdaptive","CrystalChainAdvanced","CrystalInterrupt","CrystalDamageSync","AnchorAdaptive","AnchorChargePrecision","AnchorDetonatePrecision","SafeAnchorGeometry","SafeAnchorSequence","CombatSwapPrecision","AutoTrapPrecision","AutoObsidian","AutoMendPrecision","AutoPotionPrecision","AutoShield","CombatRecovery","CrystalRhythm","CrystalRecovery","CrystalSwapBack","CrystalMultiTarget","AnchorRecovery","AnchorSequence","SafeAnchorAdvanced","HotbarMacro","InventoryRhythm","AutoPearlPrecision","AutoGapPrecision","AutoWebPrecision","CombatTransitions","ReactionPrecision","CrystalPrecision","CrystalChain","CrystalSwitch","CrystalBurstB","CrystalRotation","CrystalTarget","CrystalPredict","TotemPrecision","DoubleHandPrecision","TotemSlot","TotemReaction","TotemSwapBack","InventoryClosePrecision","TotemSequence","AnchorPrecision","SafeAnchorPrecision","AnchorLong","CrystalZero","FastPlace","SafeAnchor","JumpReset","CombinedMacro");
    Casebook(Sentinel app){this.app=app;}
    private String family(String detail){
        String key=detail.toLowerCase(Locale.ROOT);
        if(key.startsWith("grim")||key.startsWith("airborne"))return "Grim";
        if(key.contains("totem")||key.startsWith("doublehand")||key.startsWith("inventorycloseprecision"))return "Totem";
        if(key.contains("anchor"))return "Anchor";
        if(key.contains("crystal"))return "Crystal";
        return "Items";
    }
    void review(Player p,String detail){
        String check=Calibration.check(detail);
        String key=p.getUniqueId()+".snapshots";
        String path=p.getUniqueId()+".rating";
        app.data.set(path,null);
        if(!check.isEmpty()){
            String total="calibration."+check+".total";
            app.data.set(total,app.data.getLong(total)+1);
            app.data.set(path+".check",check);
            app.data.set(path+".id",UUID.randomUUID().toString().substring(0,8));
        }
        var evidence=new ArrayList<>(app.data.getStringList(key));
        evidence.add(0,Instant.now()+" | "+detail+" | "+app.quality.describe(p)+" | "+app.combat.snapshot(p));
        app.data.set(key,new ArrayList<>(evidence.subList(0,Math.min(10,evidence.size()))));
        if(detail.startsWith("AutoTotemF") || detail.contains("RoutingTest"))return;
        app.data.set(p.getUniqueId()+".signals."+family(detail),System.currentTimeMillis());
    }
    void baseline(Player p){
        String summary=app.analysis.summary(p.getUniqueId());
        if(!summary.startsWith("No recent")){
            app.data.set(p.getUniqueId()+".baseline",Instant.now()+" "+summary);app.dirty=true;
        }
    }
    List<String> diagnosis(Player p){
        String id=p.getUniqueId().toString();
        List<String> families=new ArrayList<>();
        for(String f:List.of("Grim","Totem","Anchor","Crystal","Items")){
            long age=System.currentTimeMillis()-app.data.getLong(id+".signals."+f);
            if(age>=0 && age<300000)families.add(f);
        }
        boolean uncertain=!app.quality.reason(p).isEmpty() || app.data.getLong(id+".disputed")>System.currentTimeMillis()-300000;
        String status=Accuracy.priority(families.size(),uncertain);
        return List.of("Review priority "+status+" • groups in 5 min "+families,
            app.quality.describe(p),app.analysis.summary(p.getUniqueId()),app.patterns.summary(p.getUniqueId()),app.tg.info(p.getUniqueId()),
            "Prior session: "+app.data.getString(id+".baseline","none"),
            "Staff notes: "+app.data.getStringList(id+".notes"));
    }
    boolean command(CommandSender s,String sub,String[] a,boolean admin){
        if(!Set.of("calibration","rate","diagnose","connection","timeline","compare","falsepositive","report","compatibility","checks","totemresult").contains(sub))return false;
        if(!admin && !app.allowed(s,"review") && !app.allowed(s,"progress") && !s.hasPermission("sentinel.moderate")){
            s.sendMessage("Staff permission required.");return true;
        }
        if(sub.equals("calibration")){
            for(String name:Calibration.TRACKED){
                String key="calibration."+name;
                s.sendMessage(name+" • "+Calibration.summary(app.data.getLong(key+".total"),
                    app.data.getLong(key+".valid"),app.data.getLong(key+".false")));
            }
            return true;
        }
        if(sub.equals("compatibility")){
            for(String name:List.of("GrimAC","TotemGuard","Geyser-Spigot","floodgate")){
                var plugin=Bukkit.getPluginManager().getPlugin(name);
                s.sendMessage(name+" • "+(plugin==null?"absent":plugin.getDescription().getVersion()+" enabled="+plugin.isEnabled()));
            }
            s.sendMessage(app.monitor.status());
            s.sendMessage(app.quality.status()+" • F listener "+app.tg.connected+" (requires TotemGuard API enabled)");
            return true;
        }
        if(sub.equals("checks")){
            if(a.length==3 && admin){
                String check=checks.stream().filter(n->n.equalsIgnoreCase(a[1])).findFirst().orElse(null);
                if(check==null || !List.of("on","off").contains(a[2])){s.sendMessage("/sentinel checks <name> on|off");return true;}
                Set<String> disabled=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                disabled.addAll(app.getConfig().getStringList("disabled-checks"));
                if(a[2].equals("on"))disabled.remove(check);else disabled.add(check);
                app.getConfig().set("disabled-checks",new ArrayList<>(disabled));app.saveConfig();
                app.analysis.configure();
            }
            s.sendMessage("Checks: "+checks+" • disabled: "+app.getConfig().getStringList("disabled-checks"));
            return true;
        }
        Player p=a.length>1?Bukkit.getPlayerExact(a[1]):null;
        if(p==null){s.sendMessage("Specify an online player.");return true;}
        UUID id=p.getUniqueId();
        switch(sub){
            case "rate" -> {
                if(!admin && !s.hasPermission("sentinel.moderate")){s.sendMessage("Moderator permission required.");return true;}
                String path=id+".rating";
                String name=app.data.getString(path+".check","");
                String token=app.data.getString(path+".id","");
                if(!Calibration.TRACKED.contains(name) || token.isEmpty()){s.sendMessage("Latest review is not eligible.");return true;}
                if(app.data.contains(path+".label")){s.sendMessage("Already labeled "+app.data.getString(path+".label"));return true;}
                if(a.length!=4 || !a[2].equals(token) || !List.of("valid","false").contains(a[3])){
                    s.sendMessage(app.data.getStringList(id+".snapshots").stream().findFirst().orElse("No evidence"));
                    s.sendMessage("/sentinel rate "+p.getName()+" "+token+" <valid|false>");
                    return true;
                }
                String key="calibration."+name+"."+a[3];
                app.data.set(key,app.data.getLong(key)+1);
                app.data.set(path+".label",a[3]+" by "+s.getName());
                if(a[3].equals("false"))app.data.set(id+".disputed",System.currentTimeMillis());
                app.dirty=true;
                app.getLogger().info(s.getName()+" labeled "+name+" "+token+" "+a[3]);
                s.sendMessage("Recorded "+name+" "+a[3]);
            }
            case "connection" -> s.sendMessage(app.quality.describe(p));
            case "timeline" -> {
                var rows=new ArrayList<>(app.data.getStringList(id+".history"));
                Collections.reverse(rows);
                if(rows.isEmpty())s.sendMessage("No evidence recorded.");
                rows.forEach(s::sendMessage);
                app.data.getStringList(id+".snapshots").forEach(s::sendMessage);
            }
            case "compare" -> {
                s.sendMessage("Now: "+app.analysis.summary(id));
                s.sendMessage("Prior session: "+app.data.getString(id+".baseline","none"));
            }
            case "diagnose" -> {
                diagnosis(p).forEach(s::sendMessage);
                app.data.getStringList(id+".history").stream().limit(3).forEach(s::sendMessage);
            }
            default -> {
                if(!admin && !s.hasPermission("sentinel.moderate")){s.sendMessage("Moderator permission required.");return true;}
                if(sub.equals("report")){
                    var rows=new ArrayList<String>();
                    rows.add("Sentinel • "+Instant.now()+" • "+p.getName()+" • "+id);
                    rows.addAll(diagnosis(p));rows.addAll(app.data.getStringList(id+".snapshots"));rows.addAll(app.data.getStringList(id+".history"));
                    app.lab.cases(p).stream().map(app.lab::describe).forEach(rows::add);
                    app.lab.export(s,id+"-report",rows);
                    return true;
                }
                String note;
                if(sub.equals("totemresult")){
                    if(a.length!=3 || !List.of("pass","fail","inconclusive").contains(a[2])){
                        s.sendMessage("/sentinel totemresult <player> pass|fail|inconclusive");return true;
                    }
                    note=switch(a[2]){
                        case "pass" -> "PASSED • no AutoTotem observed in this test. No punishment from F alone.";
                        case "fail" -> "FAILED • review independent evidence before acting.";
                        default -> "INCONCLUSIVE • retest when stable.";
                    };
                    app.data.set(id+".fResult",a[2]+" recorded by "+s.getName());
                }else{
                    app.data.set(id+".disputed",System.currentTimeMillis());
                    String last=app.data.getStringList(id+".history").stream().findFirst().orElse("No evidence");
                    note="Possible false positive • "+String.join(" ",Arrays.copyOfRange(a,2,a.length))+" • "+last;
                }
                var notes=new ArrayList<>(app.data.getStringList(id+".notes"));
                notes.add(0,Instant.now()+" "+s.getName()+" "+note.substring(0,Math.min(500,note.length())));
                app.data.set(id+".notes",new ArrayList<>(notes.subList(0,Math.min(10,notes.size()))));
                app.dirty=true;
                s.sendMessage("Recorded: "+note);
                app.getLogger().info(s.getName()+" recorded "+sub+" for "+p.getName());
            }
        }
        return true;
    }
}
