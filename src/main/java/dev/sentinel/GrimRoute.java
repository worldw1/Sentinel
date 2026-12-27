package dev.sentinel;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import java.io.File;
import java.util.*;

final class GrimRoute {
    private final Sentinel plugin;
    private final Map<String,Integer> recent = new HashMap<>();
    GrimRoute(Sentinel plugin) {this.plugin=plugin;}
    Plugin grim() {return Bukkit.getPluginManager().getPlugin("GrimAC");}
    String prepare() {
        Plugin g=grim();
        if (g==null || !g.isEnabled()) return "Install GrimAC Bukkit first. Sentinel works independently.";
        try {
            var yaml=new YamlConfiguration();
            yaml.load(new File(g.getDataFolder(),"punishments.yml"));
            var groups=yaml.getConfigurationSection("Punishments");
            if (groups==null || groups.getKeys(false).isEmpty()) return "Missing Grim groups.";
            for (String name:groups.getKeys(false)) {
                String key=name+".commands";
                groups.set(key,Review.routes(groups.getStringList(key)));
            }
            yaml.save(new File(plugin.getDataFolder(),"grim-preview.yml"));
            return "Created plugins/Sentinel/grim-preview.yml. Review it and back up Grim before replacing its punishments.yml while stopped.";
        } catch (Exception ex) {
            return "No changes. Already routed, custom rules or unreadable Grim config. See README.";
        }
    }
    void receive(String[] args) {
        if (args.length<4 || grim()==null || !grim().isEnabled() || !args[2].matches("[0-9]{1,9}")) return;
        Player player=Bukkit.getPlayerExact(args[1]);
        if (player==null) return;
        String check=String.join(" ",Arrays.copyOfRange(args,3,args.length)).replaceAll("[^a-zA-Z0-9 ._()/-]","");
        if (check.isBlank() || check.length()>90) return;
        int now=Bukkit.getCurrentTick();
        String key=player.getUniqueId()+"/"+check;
        if (recent.size()>4096) recent.entrySet().removeIf(e->now-e.getValue()>40);
        if (recent.containsKey(key) && now-recent.get(key)<40) return;
        recent.put(key,now);
        plugin.notice(player,"Grim • "+check+" • VL "+args[2]+plugin.combat.context(player),true);
    }
}
