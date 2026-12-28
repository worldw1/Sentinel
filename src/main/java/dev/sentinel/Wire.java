package dev.sentinel;

import java.util.*;
import ac.grim.grimac.shaded.com.github.retrooper.packetevents.PacketEvents;
import ac.grim.grimac.shaded.com.github.retrooper.packetevents.event.*;
import ac.grim.grimac.shaded.com.github.retrooper.packetevents.protocol.packettype.PacketType;
import ac.grim.grimac.shaded.com.github.retrooper.packetevents.wrapper.play.client.*;
import ac.grim.grimac.shaded.com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPing;

// Optional bridge isolated from the Paper-only class path.
final class Wire extends PacketListenerAbstract {
    private final Map<UUID,Trace> traces;
    private Wire(Map<UUID,Trace> traces){
        super(PacketListenerPriority.MONITOR);
        this.traces=traces;
    }
    static Runnable attach(Map<UUID,Trace> traces){
        var manager=PacketEvents.getAPI().getEventManager();
        Wire listener=new Wire(traces);
        manager.registerListener(listener);
        return ()->manager.unregisterListener(listener);
    }
    private Trace find(ProtocolPacketEvent e){
        UUID id=e.getUser().getUUID();
        return id==null?null:traces.get(id);
    }
    @Override public void onPacketSend(PacketSendEvent e){
        if(e.getPacketType()!=PacketType.Play.Server.PING||e.isCancelled())return;
        Trace t=find(e);
        if(t==null)return;
        synchronized(t){
            try{t.ping(new WrapperPlayServerPing(e).getId(),System.nanoTime());}
            catch(RuntimeException|LinkageError ex){t.errors++;}
        }
    }
    @Override public void onPacketReceive(PacketReceiveEvent e){
        Trace t=find(e);
        if(t==null)return;
        long now=System.nanoTime();
        synchronized(t){
            try{
                if(!(e.getPacketType() instanceof PacketType.Play.Client type))return;
                if(t.protocol.equals("?"))t.protocol=String.valueOf(e.getClientVersion());
                if(e.isCancelled()){t.action('-',0,true,now);return;}
                int entity=0;
                char code=switch(type){
                    case CLIENT_TICK_END -> 'T';
                    case ANIMATION -> 'W';
                    case CLICK_WINDOW -> 'C';
                    case CLOSE_WINDOW -> 'X';
                    case PLAYER_BLOCK_PLACEMENT -> 'P';
                    case USE_ITEM -> 'U';
                    case HELD_ITEM_CHANGE -> 'S';
                    case PLAYER_DIGGING -> 'D';
                    case ATTACK -> {
                        entity=new WrapperPlayClientAttack(e).getEntityId();
                        yield 'A';
                    }
                    case INTERACT_ENTITY -> {
                        var hit=new WrapperPlayClientInteractEntity(e);
                        entity=hit.getEntityId();
                        yield hit.getAction().name().equals("ATTACK")?'A':'I';
                    }
                    case PLAYER_FLYING,PLAYER_POSITION,PLAYER_POSITION_AND_ROTATION,PLAYER_ROTATION -> {
                        var move=new WrapperPlayClientPlayerFlying(e);
                        var l=move.getLocation();
                        yield Trace.valid(l.getX(),l.getY(),l.getZ(),l.getYaw(),l.getPitch())?'M':'!';
                    }
                    case PONG -> {t.pong(new WrapperPlayClientPong(e).getId(),now);yield 0;}
                    default -> 0;
                };
                if(code!=0)t.action(code,entity,false,now);
            }catch(RuntimeException|LinkageError ex){t.errors++;}
        }
    }
}
