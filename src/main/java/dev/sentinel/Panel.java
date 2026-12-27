package dev.sentinel;

import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import java.util.*;

final class Panel implements Listener {
    private static final class View implements InventoryHolder {
        final Inventory inventory=Bukkit.createInventory(this,27,Component.text("Sentinel • Recent evidence"));
        public Inventory getInventory(){return inventory;}
    }
    void open(Player player,List<String> history) {
        View view=new View();
        for (String row : history.stream().limit(27).toList()) {
            ItemStack item=new ItemStack(Material.PAPER);
            var meta=item.getItemMeta();
            String[] details=row.split(" \\| ",2);
            meta.displayName(Component.text(details[0]));
            if(details.length==2) meta.lore(Arrays.stream(details[1].split(" \\| ")).map(s->(Component)Component.text(s)).toList());
            item.setItemMeta(meta);
            view.inventory.addItem(item);
        }
        if(history.isEmpty()) player.sendMessage("No events recorded yet.");
        player.openInventory(view.inventory);
    }
    @EventHandler public void click(InventoryClickEvent event) {
        if(event.getView().getTopInventory().getHolder() instanceof View) event.setCancelled(true);
    }
    @EventHandler public void drag(InventoryDragEvent event) {
        if(event.getView().getTopInventory().getHolder() instanceof View) event.setCancelled(true);
    }
}
