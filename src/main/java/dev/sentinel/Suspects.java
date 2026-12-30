package dev.sentinel;

import java.util.*;

final class Suspects {
    record Entry(UUID id,String name,int reviews,int events,String rule,long latest,int bursts,List<String> families){
        int groups(){return families.size();}
        String explanation(){
            return bursts+" bursts • "+reviews+" with reviews • groups "+(families.isEmpty()?"none":String.join(", ",families));
        }
        boolean priority(){return groups()>=2;}
    }
    static String family(String rule){
        String r=rule.toLowerCase(Locale.ROOT);
        if(r.contains("grim")||r.contains("totem")||r.startsWith("airborne simulation")||r.startsWith("doublehand")||r.startsWith("inventoryclose")||r.startsWith("manual"))return "";
        if(r.contains("anchor"))return "anchor";
        if(r.contains("crystal")||r.contains("obsidian")||r.contains("weakness"))return "crystal";
        if(r.startsWith("auto")||r.contains("shield"))return "utility";
        return "other";
    }
    private static final class Summary {
        int reviews,events,bursts;boolean reviewed;
        final Set<String> evidence=new HashSet<>();
        long lastBurst=Long.MIN_VALUE;
        FlagLog.Row latest;
        void accept(FlagLog.Row row){
            if(latest==null||row.time()>latest.time())latest=row;
            events++;

            if(lastBurst==Long.MIN_VALUE||row.time()-lastBurst>=5000){
                bursts++;reviewed=false;
                String group=family(row.rule());
                if(!group.equals("other"))evidence.add(group);
                lastBurst=row.time();
            }
            if(!reviewed&&row.type().equals("review")){reviews++;reviewed=true;}
        }
    }
    static List<Entry> rank(List<FlagLog.Row> rows,Set<UUID> hidden,Set<UUID> online,boolean all,long now,long window,int minimum){
        Map<UUID,Summary> groups=new HashMap<>();
        rows.stream().filter(r->r.time()<=now&&r.time()>now-window)
            .filter(r->!hidden.contains(r.id())&&(all||online.contains(r.id())))
            .filter(r->!family(r.rule()).isEmpty())
            .filter(r->r.type().equals("review")||r.type().equals("progress"))
            .sorted(Comparator.comparingLong(FlagLog.Row::time))
            .forEach(r->groups.computeIfAbsent(r.id(),ignored->new Summary()).accept(r));
        List<Entry> result=new ArrayList<>();
        groups.forEach((id,g)->{
            if(g.reviews>0||g.bursts>=minimum)
                result.add(new Entry(id,g.latest.player(),g.reviews,g.events,g.latest.rule(),g.latest.time(),g.bursts,g.evidence.stream().sorted().toList()));
        });
        result.sort(Comparator.comparing(Entry::priority).reversed().thenComparing(Comparator.comparingInt(Entry::reviews).reversed())
            .thenComparing(Comparator.comparingLong(Entry::latest).reversed()).thenComparing(Entry::name));
        return result;
    }
}
