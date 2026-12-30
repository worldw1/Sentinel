package dev.sentinel;

import java.util.*;

final class FlagLog {
    record Row(long time,UUID id,String player,String rule,String type){
        String encode(){return time+"|"+id+"|"+player+"|"+rule+"|"+type;}
    }
    private final Deque<Row> rows=new ArrayDeque<>();
    static String rule(String detail){
        String label=detail.split(" [|•] ",2)[0].replaceAll("[^a-zA-Z0-9 _-]","").strip();
        if(label.isBlank())return "Observation";
        return label.substring(0,Math.min(48,label.length()));
    }
    void load(List<String> records){
        rows.clear();
        for(String line:records){
            try{
                String[] a=line.split("[|]",-1);
                if(a.length==5&&rows.size()<2000)rows.addLast(new Row(Long.parseLong(a[0]),UUID.fromString(a[1]),a[2],a[3],a[4]));
            }catch(IllegalArgumentException ignored){}
        }
    }
    List<String> save(){return rows.stream().map(Row::encode).toList();}
    void add(Row row){rows.addFirst(row);if(rows.size()>2000)rows.removeLast();}
    boolean prune(long cutoff){return rows.removeIf(x->x.time()<cutoff);}
    List<Row> select(long since,String name){
        return rows.stream().sorted(Comparator.comparingLong(Row::time).reversed()).filter(r->r.time()>=since&&(name.isEmpty()||name.equalsIgnoreCase(r.player()))).toList();
    }
    static Map<String,Integer> counts(List<Row> list){
        Map<String,Integer> totals=new LinkedHashMap<>();
        for(Row r:list)totals.merge(r.player()+" • "+r.rule()+" ["+r.type()+"]",1,Integer::sum);
        return totals;
    }
}
