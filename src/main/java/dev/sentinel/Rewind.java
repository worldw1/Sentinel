package dev.sentinel;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

// Same-world, short-lived server samples. A plausible past target cannot establish intent.
final class Rewind {
    private record Sample(long time,UUID world,BoundingBox box){}
    private final Map<UUID,Deque<Sample>> history=new HashMap<>();
    void clear(UUID id){history.remove(id);}
    void sample(){
        long now=System.nanoTime();
        for(Player p:Bukkit.getOnlinePlayers()){
            UUID id=p.getUniqueId();
            if(p.isDead()||p.getGameMode()==GameMode.SPECTATOR||p.isInsideVehicle()){clear(id);continue;}
            var q=history.computeIfAbsent(id,k->new ArrayDeque<>());
            if(q.size()>=16)q.removeFirst();
            q.addLast(new Sample(now,p.getWorld().getUID(),p.getBoundingBox()));
        }
    }
    String describe(Player attacker,Player victim,Vector origin,Vector direction,double reach){
        var q=history.get(victim.getUniqueId());
        int ping=attacker.getPing();
        if(q==null||ping<0||ping>180||Bukkit.getTPS()[0]<18.5)return "rewind unavailable";
        long now=System.nanoTime();
        int n=0,hits=0;
        double nearest=Double.POSITIVE_INFINITY;
        for(var s:q){
            long age=(now-s.time)/1000000;
            if(age<Math.max(0,ping-50)||age>ping+150||!s.world.equals(attacker.getWorld().getUID()))continue;
            var box=s.box.clone().expand(.1);
            n++;
            if(box.contains(origin)){hits++;nearest=0;continue;}
            var ray=box.rayTrace(origin,direction,reach);
            if(ray!=null){
                hits++;nearest=Math.min(nearest,ray.getHitPosition().distance(origin));
            }
        }
        if(n<2)return "rewind insufficient samples";
        return "rewind "+hits+"/"+n+" rays at "+ping+"ms RTT"+(hits==0?"":" nearest "+BehaviourAnalysis.num(nearest)+"m");
    }
}
