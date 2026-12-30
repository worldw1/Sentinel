package dev.sentinel;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import java.util.*;

final class Panel implements Listener {
    private final Sentinel app;
    Panel(Sentinel app){this.app=app;}
    private static final String[] labels={"Online","Reviews","Combat","Crystal & Anchor","Totems","Grim movement","History","Settings","Performance"};
    private static final Material[] icons={Material.PLAYER_HEAD,Material.REDSTONE,Material.DIAMOND_SWORD,Material.END_CRYSTAL,Material.TOTEM_OF_UNDYING,Material.FEATHER,Material.BOOK,Material.COMPARATOR,Material.CLOCK};
    private static final class View implements InventoryHolder {
        final Map<Integer,String> names=new HashMap<>();
        final Inventory inventory=Bukkit.createInventory(this,54,Component.text("Sentinel • Staff dashboard"));
        int tab,page; List<String> rows=List.of();
        UUID target; String evidence,confirm;
        public Inventory getInventory(){return inventory;}
    }
    static boolean isPanel(InventoryView view){return view.getTopInventory().getHolder() instanceof View;}
    private ItemStack item(Material type,String name,String lore,boolean active){
        var item=new ItemStack(type);
        var meta=item.getItemMeta();
        meta.displayName(Component.text(name,active?NamedTextColor.AQUA:NamedTextColor.WHITE));
        meta.lore(Arrays.stream(lore.split(" \\| ")).map(s->(Component)Component.text(s,NamedTextColor.GRAY)).toList());
        item.setItemMeta(meta);return item;
    }
    void open(Player p){show(p,0,0);}
    private void show(Player p,int tab,int page){
        if(!app.allowed(p,"admin")&&!app.allowed(p,"review")&&!app.allowed(p,"progress"))return;
        View v=new View();v.tab=tab;v.page=page;
        for(int i=0;i<9;i++)v.inventory.setItem(i,item(icons[i],labels[i],"Click to open",tab==i));
        List<String> rows=new ArrayList<>();
        if(tab==0)for(Player online:Bukkit.getOnlinePlayers()){
            if(!p.canSee(online))continue;
            rows.add(online.getName()+" | "+online.getPing()+"ms | "+app.analysis.summary(online.getUniqueId())+" | Click for profile");
        }
        else if(tab==7)rows.add("Configuration | Click for /sentinel setup");
        else if(tab==8)rows.add(String.format(Locale.ROOT,"TPS %.1f | %.1f ms per tick | %d online",Bukkit.getTPS()[0],Bukkit.getAverageTickTime(),Bukkit.getOnlinePlayers().size()));
        else {
            String bucket=switch(tab){case 1->"reviews";case 2->"combat";case 3->"crystal";case 4->"totem";case 5->"movement";default->"recent";};
            rows.addAll(app.data.getStringList(bucket));
        }
        for(int i=page*36;i<Math.min(rows.size(),page*36+36);i++){
            String[] fields=rows.get(i).split(" \\| ",2);
            int slot=9+i%36;
            v.inventory.setItem(slot,item(tab==0?Material.PLAYER_HEAD:Material.PAPER,fields[0],fields.length>1?fields[1]:"",true));
            if(tab==0)v.names.put(slot,fields[0]);
        }
        if(rows.isEmpty())v.inventory.setItem(22,item(Material.GRAY_DYE,"No entries","Waiting for observations",false));
        if(page>0)v.inventory.setItem(45,item(Material.ARROW,"Previous","",false));
        v.inventory.setItem(49,item(Material.SPYGLASS,"Refresh • "+rows.size()+" entries","Click to refresh",true));
        if(rows.size()>(page+1)*36)v.inventory.setItem(53,item(Material.ARROW,"Next","",false));
        p.openInventory(v.inventory);
    }
    private void profile(Player staff,Player target,boolean confirm) {
        View v=new View();
        v.target=target.getUniqueId();
        String id=v.target.toString();
        v.evidence=app.data.getStringList(id+".history").stream().findFirst().orElse("");
        v.inventory.setItem(0,item(Material.ARROW,"Back to players","",true));
        v.inventory.setItem(4,item(Material.PLAYER_HEAD,target.getName(),app.quality.describe(target)+" | "+app.analysis.summary(v.target),true));
        var snapshots=app.data.getStringList(id+".snapshots");
        for(int i=0;i<Math.min(10,snapshots.size());i++)
            v.inventory.setItem(9+i,item(Material.WRITABLE_BOOK,"Review "+(i+1),snapshots.get(i),false));
        var rows=app.data.getStringList(id+".history");
        for(int i=0;i<Math.min(18,rows.size());i++)
            v.inventory.setItem(27+i,item(Material.PAPER,"Recent event "+(i+1),rows.get(i),false));
        if(canCheck(staff))v.inventory.setItem(49,item(Material.COMPASS,"Investigate","Player dashboard and passive checks",true));
        v.inventory.setItem(47,item(Material.SPYGLASS,"Inspect in chat","",true));
        if(!v.evidence.isEmpty() && (app.allowed(staff,"admin")||staff.hasPermission("sentinel.moderate"))) {
            v.page=confirm?1:0;
            v.inventory.setItem(51,item(confirm?Material.RED_DYE:Material.ORANGE_DYE,
                confirm?"Confirm possible false positive":"Dispute latest event",v.evidence,true));
        }
        staff.openInventory(v.inventory);
    }
    private void live(View v,Player staff,Player target){
        String priority=app.fights.verdict(target);
        Material status=priority.startsWith("Priority")?Material.RED_CONCRETE:priority.startsWith("Observe")?Material.ORANGE_CONCRETE:
            priority.startsWith("Timing")?Material.GRAY_CONCRETE:Material.CYAN_CONCRETE;
        v.inventory.setItem(4,item(status,target.getName()+" • "+app.desk.context(target),priority+" | "+app.quality.describe(target)+" | "+app.fights.remaining(staff,target),true));
        v.inventory.setItem(10,item(Material.END_CRYSTAL,"Crystal precision",app.precision.graph(target,"CrystalPrecision"),true));
        v.inventory.setItem(11,item(Material.RESPAWN_ANCHOR,"Anchor precision",app.recorder.graph(target)+" | Click for saved cycles",true));
        v.inventory.setItem(12,item(Material.TOTEM_OF_UNDYING,"Totem precision",app.totems.external()?"Paused by TotemGuard":app.precision.graph(target,"TotemPrecision"),true));
        var bars=app.fights.graph(target);
        v.inventory.setItem(17,item(Material.COMPARATOR,"Consistency",bars.isEmpty()?"Waiting for samples":String.join(" | ",bars),true));
        v.inventory.setItem(14,item(Material.CLOCK,"Network",app.quality.describe(target),true));
        v.inventory.setItem(34,item(Material.BARRIER,"Stop sample",app.fights.remaining(staff,target),false));
    }
    void refresh(){
        for(Player staff:Bukkit.getOnlinePlayers()){
            if(!(staff.getOpenInventory().getTopInventory().getHolder() instanceof View v)||v.tab<100)continue;
            Player target=Bukkit.getPlayer(v.target);
            if(!canCheck(staff)||target==null||!staff.canSee(target)){staff.closeInventory();continue;}
            if(v.tab==100)live(v,staff,target);
        }
    }
    private void button(View v,int slot,Material type,String title,String lore,String command){
        v.inventory.setItem(slot,item(type,title,lore,true));
        if(command!=null)v.names.put(slot,command);
    }
    private void subpage(Player staff,Player target,int tab,int page,String pending,List<String> saved){
        View v=new View();v.target=target.getUniqueId();v.tab=tab;v.page=page;v.confirm=pending;
        String name=target.getName();
        button(v,45,Material.ARROW,"Back to "+name,"Investigation dashboard",null);
        if(tab==103){
            button(v,0,Material.COMPARATOR,"Confidence",app.shadow.stats(target,7)+" | "+app.shadow.stats(target,30),"confidence "+name);
            button(v,1,Material.CLOCK,"Reconstruct","Before and after last alert","reconstruct "+name);
            button(v,2,Material.WRITABLE_BOOK,"Bookmark","Replace saved timeline","bookmark "+name);
            button(v,3,Material.NAME_TAG,"Assign to me",app.data.getString(v.target+".owner","Unassigned"),"assign "+name+" "+staff.getName());
            button(v,4,Material.REDSTONE,"Server health","Minimum "+app.shadow.minimum(),"health");
            button(v,5,Material.BOOK,"Search history","/sentinel search "+name+" <text> | Click for crystal events","search "+name+" crystal");
            button(v,6,Material.SPYGLASS,"Shadow mode "+app.shadow.silent(),"Read latest results","shadow "+name);
            for(int i=0;i<ShadowRules.MODES.size();i++){
                String m=ShadowRules.MODES.get(i);
                button(v,9+i,Material.SPYGLASS,m,m.equals("forensic")?"10 minutes":"15 seconds","check "+name+" "+m);
            }
            for(int i=0;i<ShadowRules.KEYS.size();i++){
                String k=ShadowRules.KEYS.get(i),path="labRatings."+k+".";
                boolean paused=app.totems.external()&&k.equals("CrystalInventorySync");
                button(v,27+i,paused||!app.enabled(k)?Material.GRAY_DYE:Material.PAPER,k,ShadowRules.HELP.get(i)+
                    " | Valid "+app.data.getLong(path+"valid")+" • false "+app.data.getLong(path+"false")+
                    (paused?" | TotemGuard pause":""),"explain "+k);
            }
            button(v,49,Material.BARRIER,"Stop observation","End current sample","check "+name+" stop");
        }else if(tab==101){
            v.rows=saved==null?app.desk.timeline(target):saved;
            int start=page*36;
            for(int i=start;i<Math.min(start+36,v.rows.size());i++){
                var row=v.rows.get(i);
                String[] parts=row.split(" • ",2);
                button(v,9+i-start,Material.PAPER,parts[0],parts.length>1?parts[1]:row,null);
            }
            button(v,4,Material.CLOCK,"30 seconds • "+v.rows.size()+" rows","Frozen view, oldest to newest | Page "+(page+1),null);
            if(page>0)button(v,47,Material.ARROW,"Earlier","Previous page",null);
            if(start+36<v.rows.size())button(v,51,Material.ARROW,"Later","Next page",null);
            button(v,49,Material.SUNFLOWER,"Refresh","Read the last 30 seconds again",null);
            button(v,53,Material.BOOK,"Saved alert","Show the latest review in chat","timeline "+name+" last");
        }else{
            int slot=9;
            for(var e:app.desk.help.entrySet()){
                String k=e.getKey();
                boolean suppressed=app.totems.external()&&k.equals("TotemPrecision");
                boolean enabled=app.enabled(k);
                button(v,slot++,suppressed?Material.GRAY_DYE:enabled?Material.LIME_DYE:Material.RED_DYE,k,
                    e.getValue()+" | "+app.desk.calibration(k)+" | "+(suppressed?"Paused by TotemGuard":enabled?"Enabled":"Disabled")+
                    " | Left click to explain"+(app.allowed(staff,"admin")&&!suppressed?" | Right click twice to "+(enabled?"disable":"enable"):""),"explain "+k);
            }
            if(pending!=null)button(v,4,Material.REDSTONE,"Confirm "+pending,"Right click the same rule again",null);
            button(v,49,Material.COMPARATOR,"Compatibility",String.join(" | ",app.desk.compatibility()),"compatibility");
        }
        staff.openInventory(v.inventory);
    }
    void investigate(Player staff,Player target,String confirm){
        if(!staff.canSee(target)||!canCheck(staff))return;
        View v=new View();v.tab=100;v.target=target.getUniqueId();v.confirm=confirm;
        String name=target.getName(),base=v.target+".rating.";
        v.evidence=app.data.getString(base+"id","");
        v.inventory.setItem(4,item(Material.PLAYER_HEAD,name+" • Investigation",app.fights.verdict(target),true));
        String[] actions={"combat","crystal","anchor","totem","inventory","network","history","case","consistency"};
        Material[] symbols={Material.DIAMOND_SWORD,Material.END_CRYSTAL,Material.RESPAWN_ANCHOR,Material.TOTEM_OF_UNDYING,Material.CHEST,Material.CLOCK,Material.BOOK,Material.WRITABLE_BOOK,Material.COMPARATOR};
        for(int i=0;i<actions.length;i++){
            String key=actions[i];
            String lore=switch(key){
                case "consistency" -> String.join(" | ",app.fights.graph(target));
                case "network" -> app.quality.describe(target);
                case "totem" -> app.totems.external()?"TotemGuard owns refill checks":"Review refill actions";
                case "anchor" -> "Saved placements "+app.data.getLong(v.target+".anchorPrecision.placed")+" | Click for history";
                case "history" -> "Previous reviews "+app.data.getInt(v.target+".requests");
                case "case" -> "Combined report and recent reviews";
                default -> "Open "+key+" report";
            };
            if(lore.isEmpty())lore="Waiting for samples";
            v.inventory.setItem(9+i,item(symbols[i],key,lore,true));
            v.names.put(9+i,(key.equals("history")?"violations":key)+" "+name+
                (key.equals("crystal")||key.equals("totem")?" precision":key.equals("anchor")?" history":""));
        }
        for(int i=0;i<FightReview.MODES.size();i++){
            String m=FightReview.MODES.get(i);
            int slot=19+i%5+9*(i/5);
            v.inventory.setItem(slot,item(Material.SPYGLASS,m,"Passive sample • "+(m.equals("deep")||m.equals("silent")?"120":"15")+"s at 20 TPS",false));
            v.names.put(slot,"check "+name+" "+m);
        }
        v.inventory.setItem(34,item(Material.BARRIER,"Stop sample","Cancel your observation",false));
        v.names.put(34,"check "+name+" stop");
        v.inventory.setItem(49,item(Material.SUNFLOWER,"Refresh","Update this dashboard",true));
        if(staff.hasPermission("sentinel.moderate")||app.allowed(staff,"admin")){
            v.inventory.setItem(45,item(Material.PAPER,"Export case","Save to the server exports folder",true));
            v.names.put(45,"evidence "+name+" export");
            if(!v.evidence.isEmpty()&&!app.data.contains(base+"label")){
                for(int slot:new int[]{51,53}){
                    String label=slot==51?"valid":"false";
                    String text=slot==51?"Valid alert":"False positive";
                    String evidence=app.data.getStringList(v.target+".snapshots").stream().findFirst().orElse("");
                    v.inventory.setItem(slot,item(slot==51?Material.LIME_DYE:Material.RED_DYE,
                        (label.equals(confirm)?"Confirm • ":"")+text,app.data.getString(base+"check")+" | "+evidence,true));
                }
            }
        }
        for(int i=0;i<FightReview.EXTRA.size();i++){
            String mode=FightReview.EXTRA.get(i);
            button(v,36+i,Material.SPYGLASS,mode,mode.equals("extended")?"5 minutes at 20 TPS":"15 seconds at 20 TPS","check "+name+" "+mode);
        }
        if(app.allowed(staff,"admin")||app.allowed(staff,"review")||app.allowed(staff,"progress"))button(v,8,Material.ARROW,"Back","Online players",null);
        var head=item(Material.PLAYER_HEAD,name,"Open shadow reviews",true);
        var meta=(org.bukkit.inventory.meta.SkullMeta)head.getItemMeta();meta.setOwningPlayer(target);head.setItemMeta(meta);
        v.inventory.setItem(3,head);
        button(v,5,Material.SPYGLASS,"Shadow reviews","Manual checks and evidence",null);
        button(v,0,Material.CLOCK,"30-second timeline","Open recent events",null);
        button(v,1,Material.COMPARATOR,"Checks and compatibility","Inspect rules and false-positive warnings",null);
        button(v,2,Material.WRITTEN_BOOK,"Sessions","Compare previous means","compare "+name+" sessions");
        button(v,6,Material.SPYGLASS,"Priority","Read current evidence groups","verdict "+name);
        button(v,7,Material.REDSTONE,"Compatibility",String.join(" | ",app.desk.compatibility()),"compatibility");
        if(app.allowed(staff,"admin")||staff.hasPermission("sentinel.moderate")){
            boolean listed=app.data.contains("watchlist."+v.target);
            button(v,46,Material.ENDER_EYE,"Spectate","Use /sentinel return to leave","spectate "+name);
            button(v,47,Material.NAME_TAG,listed?"Remove from watchlist":"Add to watchlist","Change watchlist membership","watchlist "+name+(listed?" remove":" add"));
            button(v,48,Material.WRITABLE_BOOK,"Staff notes","Add with /sentinel notes "+name+" <text>","notes "+name);
        }
        live(v,staff,target);
        staff.openInventory(v.inventory);
    }
    private boolean canCheck(Player p){return app.allowed(p,"admin")||p.hasPermission("sentinel.check");}
    private void action(Player staff,View v,int slot,boolean right){
        Player target=Bukkit.getPlayer(v.target);
        if(!canCheck(staff)||target==null||!staff.canSee(target)){staff.closeInventory();return;}
        if(v.tab==100&&(slot==3||slot==5)){subpage(staff,target,103,0,null,null);return;}
        if(v.tab==100&&slot==8){show(staff,0,0);return;}
        if(v.tab==100&&(slot==0||slot==1)){subpage(staff,target,101+slot,0,null,null);return;}
        if(v.tab>100){
            if(slot==45){investigate(staff,target,null);return;}
            if(v.tab==101&&(slot==47||slot==49||slot==51)&&v.inventory.getItem(slot)!=null){
                subpage(staff,target,101,slot==49?0:v.page+(slot==47?-1:1),null,slot==49?null:v.rows);return;
            }
            String cmd=v.names.get(slot);if(cmd==null)return;
            if(v.tab==102&&right&&cmd.startsWith("explain ")&&app.allowed(staff,"admin")){
                String k=cmd.substring(8);
                if(k.equals("TotemPrecision")&&app.totems.external())return;
                String change=k+(app.enabled(k)?" off":" on");
                if(!change.equals(v.confirm)){subpage(staff,target,102,0,change,null);return;}
                staff.performCommand("sentinel checks "+change);subpage(staff,target,102,0,null,null);return;
            }
            staff.closeInventory();staff.performCommand("sentinel "+cmd);return;
        }
        if(slot==49){investigate(staff,target,null);return;}
        if((slot==51||slot==53)&&v.inventory.getItem(slot)!=null){
            if(!staff.hasPermission("sentinel.moderate")&&!app.allowed(staff,"admin"))return;
            String label=slot==51?"valid":"false";
            if(!v.evidence.equals(app.data.getString(v.target+".rating.id",""))){
                staff.sendMessage("Review changed. Read the new evidence.");investigate(staff,target,null);return;
            }
            if(!label.equals(v.confirm)){investigate(staff,target,label);return;}
            staff.closeInventory();staff.performCommand("sentinel rate "+target.getName()+" "+v.evidence+" "+label);return;
        }
        String cmd=v.names.get(slot);
        if(cmd!=null){staff.closeInventory();staff.performCommand("sentinel "+cmd);}
    }
    @EventHandler public void click(InventoryClickEvent event){
        if(!(event.getView().getTopInventory().getHolder() instanceof View v))return;
        event.setCancelled(true);
        if(!(event.getWhoClicked() instanceof Player p))return;
        int slot=event.getRawSlot();if(slot<0 || slot>=54)return;
        Bukkit.getScheduler().runTask(app,()->{
            if(!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder()!=v)return;
            if(v.tab>=100){action(p,v,slot,event.isRightClick());return;}
            if(!app.allowed(p,"admin")&&!app.allowed(p,"review")&&!app.allowed(p,"progress")){p.closeInventory();return;}
            if(v.target!=null) {
                Player target=Bukkit.getPlayer(v.target);
                if(slot==0 || target==null || !p.canSee(target)){show(p,0,0);return;}
                if(slot==49&&canCheck(p)){investigate(p,target,null);return;}
                if(slot==47){p.closeInventory();p.performCommand("sentinel inspect "+target.getName());}
                if(slot==51 && v.inventory.getItem(slot)!=null && (app.allowed(p,"admin")||p.hasPermission("sentinel.moderate"))){
                    String latest=app.data.getStringList(v.target+".history").stream().findFirst().orElse("");
                    if(!latest.equals(v.evidence)){p.sendMessage("Evidence changed. Check the latest event.");profile(p,target,false);}
                    else if(v.page==0)profile(p,target,true);
                    else {p.closeInventory();p.performCommand("sentinel falsepositive "+target.getName()+" dashboard review");}
                }
                return;
            }
            if(slot<9)show(p,slot,0);
            else if(v.names.containsKey(slot)){Player target=Bukkit.getPlayerExact(v.names.get(slot));if(target!=null && p.canSee(target))profile(p,target,false);}
            else if(v.tab==7 && slot==9){p.closeInventory();p.performCommand("sentinel setup");}
            else if(slot==49 || ((slot==45||slot==53)&&v.inventory.getItem(slot)!=null))
                show(p,v.tab,v.page+(slot==45?-1:slot==53?1:0));
        });
    }
    @EventHandler public void drag(InventoryDragEvent event){if(isPanel(event.getView()))event.setCancelled(true);}
}
