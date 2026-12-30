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
        int tab,page;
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
        staff.openInventory(v.inventory);
    }
    private boolean canCheck(Player p){return app.allowed(p,"admin")||p.hasPermission("sentinel.check");}
    private void action(Player staff,View v,int slot){
        Player target=Bukkit.getPlayer(v.target);
        if(!canCheck(staff)||target==null||!staff.canSee(target)){staff.closeInventory();return;}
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
            if(v.tab==100){action(p,v,slot);return;}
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
