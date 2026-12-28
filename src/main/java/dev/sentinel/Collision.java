package dev.sentinel;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import java.util.*;

// Current-world block sweep. Never loads chunks or alters player movement.
final class Collision {
    record Travel(Vector allowed,double difference,boolean stepped){}
    private static final double EPS=1e-7;
    private static double low(BoundingBox b,int axis){
        return axis==0?b.getMinX():axis==1?b.getMinY():b.getMinZ();
    }
    private static double high(BoundingBox b,int axis){
        return axis==0?b.getMaxX():axis==1?b.getMaxY():b.getMaxZ();
    }
    private static boolean overlaps(BoundingBox a,BoundingBox b,int axis){
        return high(a,axis)>low(b,axis)+EPS&&low(a,axis)<high(b,axis)-EPS;
    }
    private static double clip(BoundingBox box,List<BoundingBox> shapes,int axis,double amount){
        for(var obstacle:shapes){
            if(!overlaps(box,obstacle,(axis+1)%3)||!overlaps(box,obstacle,(axis+2)%3))continue;
            if(amount>0){
                double gap=low(obstacle,axis)-high(box,axis);
                if(gap>=-EPS)amount=Math.min(amount,Math.max(0,gap));
            }else{
                double gap=high(obstacle,axis)-low(box,axis);
                if(gap<=EPS)amount=Math.max(amount,Math.min(0,gap));
            }
        }
        box.shift(axis==0?amount:0,axis==1?amount:0,axis==2?amount:0);
        return amount;
    }
    private static Vector path(BoundingBox start,List<BoundingBox> shapes,Vector d,double step){
        var box=start.clone();
        double y=clip(box,shapes,1,step>0?step:d.getY());
        double x=d.getX(),z=d.getZ();
        if(Math.abs(x)<Math.abs(z)){
            z=clip(box,shapes,2,z);x=clip(box,shapes,0,x);
        }else{
            x=clip(box,shapes,0,x);z=clip(box,shapes,2,z);
        }
        if(step>0)y+=clip(box,shapes,1,d.getY()-y);
        return new Vector(x,y,z);
    }
    static Travel sweep(Player p,Location from,Vector d,boolean grounded){
        World w=from.getWorld();
        var box=p.getBoundingBox().shift(from.toVector().subtract(p.getLocation().toVector()));
        var step=p.getAttribute(org.bukkit.attribute.Attribute.STEP_HEIGHT);
        double height=step==null?.6:step.getValue();
        if(height<0||height>1.5)return null;
        var area=box.clone().expandDirectional(d).expandDirectional(0,height,0);
        if(area.getMinY()<w.getMinHeight()||area.getMaxY()>=w.getMaxHeight())return null;
        List<BoundingBox> shapes=new ArrayList<>();
        for(int x=(int)Math.floor(area.getMinX());x<=area.getMaxX();x++)
            for(int z=(int)Math.floor(area.getMinZ());z<=area.getMaxZ();z++){
                if(!w.isChunkLoaded(x>>4,z>>4))return null;
                for(int y=Math.max(w.getMinHeight(),(int)Math.floor(area.getMinY())-1);y<=area.getMaxY();y++){
                    var block=w.getBlockAt(x,y,z);
                    if(block.getType().isAir())continue;
                    if(block.isLiquid()||block.getType()==Material.COBWEB||block.getType()==Material.POWDER_SNOW
                        ||block.getType()==Material.MOVING_PISTON||block.getType()==Material.SCAFFOLDING)return null;
                    for(var part:block.getCollisionShape().getBoundingBoxes()){
                        var shape=part.clone().shift(x,y,z);
                        if(!shape.overlaps(area))continue;
                        if(shapes.size()>=96||shape.overlaps(box.clone().expand(-EPS)))return null;
                        shapes.add(shape);
                    }
                }
            }
        Vector best=path(box,shapes,d,0);
        boolean stepped=false;
        if(height>0&&(grounded||best.getY()>d.getY()+EPS)
            &&Math.hypot(best.getX()-d.getX(),best.getZ()-d.getZ())>EPS){
            var alt=path(box,shapes,d,height);
            if(alt.distanceSquared(d)<best.distanceSquared(d)){best=alt;stepped=true;}
        }
        return new Travel(best,best.distance(d),stepped);
    }
}
