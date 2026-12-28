package dev.sentinel;

import java.util.*;

// One frame per client tick. No Bukkit access or retained packet objects.
final class Trace {
    record Frame(long time,int hits,int targets,int places,int uses,int swaps,int clicks,
                 int moves,int invalid,int cancelled,String order) {}
    final ArrayDeque<Frame> frames=new ArrayDeque<>();
    final LinkedHashMap<Integer,Long> pending=new LinkedHashMap<>();
    final ArrayDeque<Long> latency=new ArrayDeque<>();
    private int hits,first,targets,places,uses,swaps,clicks,moves,invalid,cancelled;
    private StringBuilder order=new StringBuilder();
    private long previous;
    String protocol="?";
    int unmatched,errors;
    void ping(int id,long time){
        if(pending.size()>=128)pending.remove(pending.keySet().iterator().next());
        pending.put(id,time);
    }
    void pong(int id,long time){
        Long start=pending.remove(id);
        if(start==null){unmatched++;return;}
        long ms=(time-start)/1000000;
        if(ms<0||ms>10000)return;
        if(latency.size()==64)latency.removeFirst();
        latency.add(ms);
    }
    void action(char code,int entity,boolean blocked,long now){
        if(previous!=0&&now-previous>250000000L){clear();frames.clear();}
        previous=now;
        if(blocked){cancelled++;return;}
        if(code=='T'){
            if(frames.size()==240)frames.removeFirst();
            frames.add(new Frame(now,hits,targets,places,uses,swaps,clicks,moves,invalid,cancelled,order.toString()));
            clear();return;
        }
        if(order.length()<32)order.append(code);
        switch(code){
            case 'A' -> {if(attacks.size()==256)attacks.removeFirst();attacks.add(now);if(hits++==0){first=entity;targets=1;}else if(entity!=first)targets=2;}
            case 'P' -> places++;
            case 'U' -> uses++;
            case 'S' -> swaps++;
            case 'C' -> clicks++;
            case 'M' -> moves++;
            case '!' -> invalid++;
        }
    }
    private void clear(){
        hits=targets=places=uses=swaps=clicks=moves=invalid=cancelled=0;
        order.setLength(0);
    }
    record Summary(int size,double rate,int multi,int chain,int rapid,int inventory,int invalid,int repeated,int gaps){
        String review(){
            if(size<200||gaps>2)return "";
            if(invalid>=3)return "Invalid coordinate/rotation";
            if(rate>22.5)return "High client tick rate";
            if(multi>=10)return "Multiple attack targets per tick";
            if(chain>=16&&repeated>=12)return "Repeated attack/placement sequence";
            if(rapid>=36)return "Repeated placement bursts";
            if(inventory>=12)return "Inventory/attack overlap";
            return "";
        }
        public String toString(){
            return String.format(Locale.ROOT,"%d ticks %.2f/s multi=%d chain=%d repeated=%d burst=%d inventory=%d invalid=%d gaps=%d",
                size,rate,multi,chain,repeated,rapid,inventory,invalid,gaps);
        }
    }
    Summary summary(long now){
        long start=0,last=0;
        int n=0,multi=0,chain=0,rapid=0,inv=0,bad=0,repeat=0,gaps=0;
        Map<String,Integer> patterns=new HashMap<>();
        for(Frame f:frames){
            if(now-f.time>15000000000L)continue;
            if(n++==0)start=f.time;
            else if(f.time-last>125000000L||f.time<=last)gaps++;
            last=f.time;
            if(f.cancelled>0){gaps++;continue;}
            if(f.targets>1)multi++;
            if(f.hits>0&&f.places>0){
                chain++;
                repeat=Math.max(repeat,patterns.merge(f.order,1,Integer::sum));
            }
            if(f.places>=2)rapid++;
            if(f.clicks>0&&f.hits>0)inv++;
            bad+=f.invalid;
        }
        if(now-last>250000000L)return new Summary(0,0,0,0,0,0,0,0,0);
        return new Summary(n,n>1&&last>start?(n-1)*1e9/(last-start):0,multi,chain,rapid,inv,bad,repeat,gaps);
    }
    static boolean valid(double x,double y,double z,float yaw,float pitch){
        return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z)&&Float.isFinite(yaw)&&Math.abs(pitch)<=90;
    }
    final ArrayDeque<Long> attacks=new ArrayDeque<>();
    String clicks(long now){
        int count=0,burst=0,n=0;
        long last=0;
        double[] gaps=new double[attacks.size()];
        for(long at:attacks){
            if(now-at>15000000000L)continue;
            if(now-at<1000000000L)count++;
            if(last!=0&&at>=last&&at-last<=1000000000L){
                double ms=(at-last)/1e6;
                gaps[n++]=ms;
                if(ms<5)burst++;
            }
            last=at;
        }
        String out="Attack packets/s "+count+" • gaps "+n+" • under 5ms "+burst;
        if(n>=8){
            var stats=BehaviourAnalysis.stats(Arrays.copyOf(gaps,n));
            out+=String.format(Locale.ROOT," • median %.1fms MAD %.1fms",stats.median(),stats.mad());
        }
        return out;
    }
}
