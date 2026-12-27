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
            rows.add(online.getName()+" | "+online.getPing()+"ms | "+app.analysis.summary(online.getUniqueId())+" | Click for inspection");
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
    @EventHandler public void click(InventoryClickEvent event){
        if(!(event.getView().getTopInventory().getHolder() instanceof View v))return;
        event.setCancelled(true);
        if(!(event.getWhoClicked() instanceof Player p))return;
        int slot=event.getRawSlot();if(slot<0 || slot>=54)return;
        Bukkit.getScheduler().runTask(app,()->{
            if(!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder()!=v)return;
            if(slot<9)show(p,slot,0);
            else if(v.names.containsKey(slot)){p.closeInventory();p.performCommand("sentinel inspect "+v.names.get(slot));}
            else if(v.tab==7 && slot==9){p.closeInventory();p.performCommand("sentinel setup");}
            else if(slot==49 || ((slot==45||slot==53)&&v.inventory.getItem(slot)!=null))
                show(p,v.tab,v.page+(slot==45?-1:slot==53?1:0));
        });
    }
    @EventHandler public void drag(InventoryDragEvent event){if(isPanel(event.getView()))event.setCancelled(true);}
}
