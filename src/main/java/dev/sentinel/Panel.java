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
        int tab,page,filter,family;boolean newest,unassignedOnly; List<String> rows=List.of();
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
        if(canCheck(p))v.inventory.setItem(48,item(Material.CHEST,"Review queue","Shadow Mode 2.0",true));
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
    private void live(View v,Player staff,Player target){
        String priority=app.fights.verdict(target);
        Material status=priority.startsWith("Priority")?Material.RED_CONCRETE:priority.startsWith("Observe")?Material.ORANGE_CONCRETE:
            priority.startsWith("Timing")?Material.GRAY_CONCRETE:Material.CYAN_CONCRETE;
        v.inventory.setItem(4,item(status,target.getName()+" • "+app.desk.context(target),priority+" | "+app.quality.describe(target)+" | "+app.fights.remaining(staff,target),true));
        v.inventory.setItem(10,item(Material.END_CRYSTAL,"Crystal precision",app.precision.graph(target,"CrystalPrecision"),true));
        v.inventory.setItem(11,item(Material.RESPAWN_ANCHOR,"Anchor precision",app.recorder.graph(target)+" | Click for saved cycles",true));
        v.inventory.setItem(12,item(Material.TOTEM_OF_UNDYING,"Totem precision",app.totems.external()?"Paused by TotemGuard":app.precision.graph(target,"TotemPrecision"),true));
        var bars=app.fights.graph(target);
        v.inventory.setItem(17,item(Material.COMPARATOR,"Consistency",bars.isEmpty()?"Waiting for samples":String.join(" | ",bars),true));
        v.inventory.setItem(14,item(Material.CLOCK,"Network",app.quality.describe(target),true));
        v.inventory.setItem(34,item(Material.BARRIER,"Stop sample",app.fights.remaining(staff,target),false));
    }
    void sus(Player staff,String search,int page){
        if(!app.staffWatch.access(staff))return;
        View v=new View();v.tab=107;v.target=staff.getUniqueId();v.page=page;v.confirm=search;
        drawSus(staff,v);staff.openInventory(v.inventory);
    }
    private static final List<String> FILTERS=List.of("All","Priority","Watched","Mine","Unassigned","Stable connection","Multiple review bursts","Single evidence group","Active in last minute","Crystal and anchor","Multiple reviews with anchor evidence","Multiple reviews with crystal evidence");
    private static final List<String> FAMILIES=List.of("all","crystal","anchor","utility");
    private void drawSus(Player staff,View v){
        v.inventory.clear();v.names.clear();
        String query=v.confirm.toLowerCase(Locale.ROOT);
        var list=new ArrayList<>(app.staffWatch.queue(staff,false).stream().filter(r->r.name().toLowerCase(Locale.ROOT).contains(query))
            .filter(r->!v.unassignedOnly||!app.data.contains(r.id()+".owner"))
            .filter(r->v.family==0||r.families().contains(FAMILIES.get(v.family)))
            .filter(r->switch(v.filter){
                case 1 -> r.priority();
                case 2 -> app.data.contains("watchlist."+r.id());
                case 3 -> staff.getName().equalsIgnoreCase(app.data.getString(r.id()+".owner"));
                case 4 -> !app.data.contains(r.id()+".owner");
                case 6 -> r.reviews()>=2;
                case 7 -> r.groups()==1;
                case 8 -> r.latest()>=System.currentTimeMillis()-60000;
                case 10 -> r.reviews()>=2&&r.families().contains("anchor");
                case 11 -> r.reviews()>=2&&r.families().contains("crystal");
                case 9 -> r.families().contains("crystal")&&r.families().contains("anchor");
                case 5 -> {Player p=Bukkit.getPlayer(r.id());yield p!=null&&app.quality.reason(p).isEmpty()&&!app.lab.busy&&!app.diagnostics.grouped(r.id());}
                default -> true;
            }).toList());
        if(v.newest)list.sort(Comparator.comparingLong(Suspects.Entry::latest).reversed());
        button(v,5,Material.BELL,"Staff alerts",app.alertStatus(staff)+" | Left click for status | Right click for all","alerts");
        button(v,3,Material.NAME_TAG,v.unassignedOnly?"Unassigned only":"Any assignment","Click to combine with evidence and queue filters","assignments");
        button(v,2,Material.SPYGLASS,"Evidence • "+FAMILIES.get(v.family),"Cycle combat groups | Combines with the hopper filter","groups");
        button(v,6,Material.PAPER,"Admission criteria",app.staffWatch.window()+" | Separate bursts contribute one group each | Shift left click to explain a player | Shift right click to claim or release","criteria");
        button(v,0,Material.HOPPER,FILTERS.get(v.filter),"Click to cycle filters | Right click to go back","filter");
        button(v,1,Material.CLOCK,v.newest?"Newest first":"Priority first","Click to change order","sort");
        if(app.staffWatch.networkAccess(staff))button(v,7,Material.MAP,"VPN list changes","Compare active and packaged ranges","vpnfeed");
        if(app.staffWatch.networkAccess(staff))button(v,8,Material.SHIELD,"VPN audit","Check current policy without disconnecting players","vpnaudit");
        v.page=Math.min(v.page,Math.max(0,(list.size()-1)/36));
        button(v,4,Material.COMPASS,"Suspects • "+list.size()+" • page "+(v.page+1)+"/"+Math.max(1,(list.size()+35)/36),"/sus gui <name> | Left click to inspect | Right click for history",null);
        int offset=v.page*36;
        for(int i=offset;i<Math.min(list.size(),offset+36);i++){
            var row=list.get(i);Player p=Bukkit.getPlayer(row.id());if(p==null)continue;
            long age=Math.max(0,(System.currentTimeMillis()-row.latest())/1000);
            String lore=row.rule()+" • "+age+"s ago | "+row.events()+" flags | "+row.explanation()+" | "+app.quality.describe(p)+
                " | Assigned to "+app.data.getString(row.id()+".owner","nobody")+" | Watchlist "+app.data.contains("watchlist."+row.id())+
                " | "+String.join(" | ",app.desk.timing(row.id()));
            button(v,9+i-offset,row.priority()?Material.RED_CONCRETE:Material.ORANGE_CONCRETE,p.getName(),lore,row.id().toString());
        }
        if(list.isEmpty())button(v,22,Material.PAPER,"No matching players","Queue updates automatically",null);
        if(offset>0)button(v,45,Material.ARROW,"Earlier","Previous page",null);
        if(offset+36<list.size())button(v,53,Material.ARROW,"More","Next page",null);
        button(v,49,Material.SUNFLOWER,"Reset filters","Show all online suspects",null);
        if(app.allowed(staff,"admin")||staff.hasPermission("sentinel.moderate"))button(v,48,Material.COMPARATOR,"Feedback","Staff-confirmed results","accuracy");
        if(canCheck(staff))button(v,47,Material.BOOK,"Staff assignments","Active observations","staff");
        if(app.staffWatch.networkAccess(staff))button(v,51,Material.NAME_TAG,"Shared networks","Private lookup","alts");
    }
    private void clickSus(Player staff,View v,int slot,boolean right,boolean shift){
        if(!app.staffWatch.access(staff)){staff.closeInventory();return;}
        if(slot==6)return;
        if(slot==5){staff.performCommand("sentinel:sentinel alerts "+(right?"all":"status"));drawSus(staff,v);return;}
        if(slot==3){v.unassignedOnly=!v.unassignedOnly;v.page=0;drawSus(staff,v);return;}
        if(slot==2){v.family=Math.floorMod(v.family+(right?-1:1),FAMILIES.size());v.page=0;drawSus(staff,v);return;}
        if(slot==0||slot==1){
            if(slot==0)v.filter=Math.floorMod(v.filter+(right?-1:1),FILTERS.size());else v.newest=!v.newest;
            v.page=0;drawSus(staff,v);return;
        }
        if(slot==7&&app.staffWatch.networkAccess(staff)){staff.closeInventory();app.staffWatch.feed(staff);return;}
        if(slot==8&&app.staffWatch.networkAccess(staff)){staff.closeInventory();app.staffWatch.vpnAudit(staff);return;}
        if(slot==49){v.confirm="";v.filter=v.family=v.page=0;v.newest=v.unassignedOnly=false;drawSus(staff,v);return;}
        if((slot==45||slot==53)&&v.inventory.getItem(slot)!=null){v.page+=slot==45?-1:1;drawSus(staff,v);return;}
        String id=v.names.get(slot);if(id==null)return;
        if(slot==47||slot==48||slot==51){staff.closeInventory();staff.performCommand(slot==48?"sentinel accuracy":slot==47?"sentinel staff":"sentinel:alts");return;}
        Player p=Bukkit.getPlayer(UUID.fromString(id));if(p==null||!staff.canSee(p))return;
        if(shift&&!right){staff.closeInventory();app.staffWatch.explain(staff,p);return;}
        if(shift){
            if(!canCheck(staff)||!(staff.hasPermission("sentinel.moderate")||app.allowed(staff,"admin"))){
                staff.sendMessage("Requires check and moderator access.");return;
            }
            String path=p.getUniqueId()+".owner";
            String owner=app.data.getString(path);
            if(owner!=null&&!owner.equalsIgnoreCase(staff.getName())){staff.sendMessage("Already assigned to "+owner);return;}
            app.data.set(path,owner==null?staff.getName():null);app.dirty=true;
            staff.sendMessage((owner==null?"Claimed ":"Released ")+p.getName());drawSus(staff,v);return;
        }
        if(!right&&canCheck(staff))investigate(staff,p,null);
        else{staff.closeInventory();app.staffWatch.sus(staff,new String[]{"history",p.getName()});}
    }
    void refresh(){
        for(Player staff:Bukkit.getOnlinePlayers()){
            if(!(staff.getOpenInventory().getTopInventory().getHolder() instanceof View v)||v.tab<100)continue;
            if(v.tab==107){
                if(!app.staffWatch.access(staff))staff.closeInventory();else drawSus(staff,v);
                continue;
            }
            Player target=Bukkit.getPlayer(v.target);
            if(!canCheck(staff)||target==null||!staff.canSee(target)){staff.closeInventory();continue;}
            if(v.tab==100)live(v,staff,target);
        }
    }
    private void button(View v,int slot,Material type,String title,String lore,String command){
        v.inventory.setItem(slot,item(type,title,lore,true));
        if(command!=null)v.names.put(slot,command);
    }
    void lab(Player staff){subpage(staff,staff,104,0,null,null);}
    void replay(Player staff,Player target,int seconds){subpage(staff,target,101,0,""+seconds,null);}
    private void subpage(Player staff,Player target,int tab,int page,String pending,List<String> saved){
        View v=new View();v.target=target.getUniqueId();v.tab=tab;v.page=page;v.confirm=pending;
        String name=target.getName();
        button(v,45,Material.ARROW,"Back to "+name,"Investigation dashboard",null);
        if(tab==104){
            button(v,0,Material.CLOCK,"Performance",app.lab.performance(),"performance");
            button(v,1,Material.COMPARATOR,"Simulate alerts","Retained case sample thresholds","shadow simulate");
            button(v,2,Material.BOOK,"Weekly report","Seven days of primary cases","shadow weekly");
            button(v,3,Material.WRITABLE_BOOK,"Export statistics","Aggregate counts only","shadow export");
            button(v,4,Material.REDSTONE,"Rule settings","Review modes and feedback",null);
            button(v,5,Material.SHIELD,"Compatibility",String.join(" | ",app.desk.compatibility()),"compatibility");
            if(app.allowed(staff,"admin"))button(v,6,Material.BELL,"Test webhook","Send one Discord test message","test");
            List<Player> online=Bukkit.getOnlinePlayers().stream().filter(staff::canSee).map(x->(Player)x)
                .sorted(Comparator.comparingInt(x->app.fights.verdict(x).startsWith("Priority")?0:1)).toList();
            int begin=page*36;
            for(int i=begin;i<Math.min(begin+36,online.size());i++){
                Player subject=online.get(i);
                var ids=app.lab.cases(subject);
                long pendingCount=ids.stream().filter(x->!app.data.contains("labCases."+x+".label")).count();
                button(v,9+i-begin,pendingCount>0?Material.ORANGE_CONCRETE:Material.PLAYER_HEAD,subject.getName(),
                    app.fights.verdict(subject)+" | Pending "+pendingCount+" | Owner "+app.data.getString(subject.getUniqueId()+".owner","unassigned"),"investigate "+subject.getName());
            }
            if(page>0)button(v,47,Material.ARROW,"Previous","Players",null);
            if(begin+36<online.size())button(v,51,Material.ARROW,"Next","Players",null);
        }else if(tab==105){
            for(int i=0;i<ShadowRules.KEYS.size();i++){
                String k=ShadowRules.KEYS.get(i),mode=app.lab.mode(k);
                boolean suppressed=k.equals("CrystalInventorySync")&&app.totems.external();
                String path="labRatings."+k+".";
                button(v,i<36?9+i:i-36,mode.equals("review")?Material.ORANGE_DYE:mode.equals("shadow")?Material.CYAN_DYE:Material.GRAY_DYE,
                    k+" • "+(suppressed?"TotemGuard":!app.enabled(k)?"off":mode),ShadowRules.HELP.get(i)+
                    " | Valid "+app.data.getLong(path+"valid")+" • dismissed "+app.data.getLong(path+"false")+
                    " | Admin right click twice for "+ReviewPolicy.next(mode),"explain "+k);
            }
            if(pending!=null)button(v,4,Material.REDSTONE,"Confirm "+pending,"Right click the same rule again",null);
        }else if(tab==106){
            var list=app.lab.cases(target);int offset=page*36;
            for(int i=offset;i<Math.min(list.size(),offset+36);i++){
                String id=list.get(i);
                button(v,9+i-offset,Material.BOOK,id,app.lab.describe(id),"shadow case "+id);
            }
            if(page>0)button(v,47,Material.ARROW,"Previous","Cases",null);
            if(offset+36<list.size())button(v,51,Material.ARROW,"Next","Cases",null);
            if(!list.isEmpty()&&(app.allowed(staff,"admin")||staff.hasPermission("sentinel.moderate"))){
                String id=list.getFirst();
                button(v,48,Material.LIME_DYE,"Valid "+id,"Confirm with a second click","shadow case "+id+" valid");
                button(v,50,Material.RED_DYE,"Dismiss "+id,"Confirm with a second click","shadow case "+id+" false");
                if(pending!=null)button(v,4,Material.REDSTONE,"Confirm","Click the same label again",null);
            }
            if(list.isEmpty())button(v,4,Material.PAPER,"No retained cases","Waiting for qualifying observations",null);
        }else if(tab==103){
            button(v,26,Material.SPYGLASS,"Timing audits","Seven passive 90-second checks",null);
            button(v,22,Material.CLOCK,"180 seconds","Extended timeline","replay "+name+" 180");
            if(app.staffWatch.access(staff))button(v,23,Material.COMPASS,"Suspicion queue","Browse online players","sus gui");
            if(app.staffWatch.networkAccess(staff)){
                button(v,24,Material.NAME_TAG,"Shared networks","Staff only","alt "+name);
                button(v,25,Material.SHIELD,"VPN classification","Current connection","vpncheck "+name);
            }
            button(v,19,Material.PAPER,"Compare rules","Previous and current observations","shadow versions "+name);
            button(v,20,Material.DIAMOND_SWORD,"Defensive","Shield, pearl and item reactions","check "+name+" defensive");
            button(v,21,Material.RESPAWN_ANCHOR,"Safe anchor","Covered cycle timing","check "+name+" safeanchor");
            button(v,7,Material.CHEST,"Case archive","Inspect saved evidence",null);
            button(v,8,Material.REDSTONE,"All rule modes","Inspect or configure checks",null);
            button(v,46,Material.CLOCK,"30 seconds","Timeline","replay "+name+" 30");
            button(v,47,Material.CLOCK,"60 seconds","Timeline","replay "+name+" 60");
            button(v,48,Material.CLOCK,"120 seconds","Timeline","replay "+name+" 120");
            button(v,50,Material.COMPASS,"Staff queue","Pending cases and assignments","shadow dashboard");
            button(v,51,Material.BOOK,"Compare sessions","Current and previous","compare "+name);
            button(v,52,Material.WRITABLE_BOOK,"Export report","Includes recent case summaries","report "+name);
            for(int i=0;i<ShadowRules.DEEP.size();i++){
                String m=ShadowRules.DEEP.get(i);
                button(v,27+i,Material.SPYGLASS,m,m.equals("session")?"30 minutes":"60 seconds","check "+name+" "+m);
            }
            button(v,0,Material.COMPARATOR,"Confidence",app.shadow.stats(target,7)+" | "+app.shadow.stats(target,30),"confidence "+name);
            button(v,1,Material.CLOCK,"Reconstruct","Before and after last alert","reconstruct "+name);
            button(v,2,Material.WRITABLE_BOOK,"Bookmark","Replace saved timeline","bookmark "+name);
            button(v,3,Material.NAME_TAG,"Assign to me",app.data.getString(v.target+".owner","Unassigned"),"assign "+name+" "+staff.getName());
            button(v,4,Material.REDSTONE,"Server health","Minimum "+app.shadow.minimum(),"health");
            button(v,5,Material.BOOK,"Search history","/sentinel search "+name+" <text> | Click for crystal events","search "+name+" crystal");
            button(v,6,Material.SPYGLASS,"Shadow mode "+app.shadow.silent(),"Read latest results","shadow "+name);
            for(int i=0;i<ShadowRules.MODES.size();i++){
                String m=ShadowRules.MODES.get(i);
                button(v,9+i,Material.SPYGLASS,m,m.equals("forensic")?"10 minutes":"15 seconds","check "+name+" "+m);
            }
            for(int i=0;i<9;i++){
                String k=ShadowRules.KEYS.get(i),path="labRatings."+k+".";
                boolean paused=app.totems.external()&&k.equals("CrystalInventorySync");
                button(v,36+i,paused||!app.enabled(k)?Material.GRAY_DYE:Material.PAPER,k,ShadowRules.HELP.get(i)+
                    " | Valid "+app.data.getLong(path+"valid")+" • false "+app.data.getLong(path+"false")+
                    (paused?" | TotemGuard pause":""),"explain "+k);
            }
            button(v,49,Material.BARRIER,"Stop observation","End current sample","check "+name+" stop");
        }else if(tab==108){
            String[] labels={"Tick alignment","Independent fights","Timing spread","Quality holds","Paired phases","Median drift","Tick spacing","Same-action runs","Fight balance","Cycle totals","Phase tick alignment","Anchor and crystal switches","Full cycle alignment","Live PvP chat"};
            String[] tips={"Share near 50ms tick boundaries","Count fights with repeated samples","Median and middle half of timings","Reasons timing was excluded","Two stages of confirmed cycles","Early and late timing medians","Repeated action gaps within fights","Adjacent timings within 0.5 ms","Share from the largest fight","Combined median and matches within 0.5 ms","Check both stages against 50 ms ticks","Compare switch and finish medians","Complete cycles near server ticks","Confirmed anchors, crystals and rapid holds"};
            for(int i=0;i<FightReview.AUDITS.size();i++)
                button(v,i<7?19+i:28+i-7,Material.SPYGLASS,labels[i],tips[i]+" | 90 seconds at 20 TPS","check "+name+" "+FightReview.AUDITS.get(i));
            button(v,49,Material.BARRIER,"Stop sample","End observation","check "+name+" stop");
        }else if(tab==101){
            int seconds=pending==null?30:Integer.parseInt(pending);
            v.rows=saved==null?app.desk.timeline(target,seconds):saved;
            int start=page*36;
            for(int i=start;i<Math.min(start+36,v.rows.size());i++){
                var row=v.rows.get(i);
                String[] parts=row.split(" • ",2);
                button(v,9+i-start,Material.PAPER,parts[0],parts.length>1?parts[1]:row,null);
            }
            button(v,4,Material.CLOCK,seconds+" seconds • "+v.rows.size()+" rows","Frozen view, oldest to newest | Page "+(page+1),null);
            if(page>0)button(v,47,Material.ARROW,"Earlier","Previous page",null);
            if(start+36<v.rows.size())button(v,51,Material.ARROW,"Later","Next page",null);
            button(v,49,Material.SUNFLOWER,"Refresh","Read the selected interval again",null);
            button(v,53,Material.BOOK,"Saved alert","Show the latest review in chat","timeline "+name+" last");
        }else{
            int slot=9;
            for(var e:app.desk.help.entrySet()){
                String k=e.getKey();
                boolean suppressed=app.totems.external()&&k.equals("TotemPrecision");
                boolean enabled=app.enabled(k);
                button(v,slot++,suppressed?Material.GRAY_DYE:enabled?Material.LIME_DYE:Material.RED_DYE,k,
                    e.getValue()+" | "+app.desk.calibration(k)+" | "+(suppressed?"Paused by TotemGuard":enabled?"Enabled":"Disabled")+
                    " | Left click to explain"+(app.allowed(staff,"admin")&&!suppressed?" | Right click twice to "+(enabled?"disable":"enable"):""),"explain "+k);
            }
            if(pending!=null)button(v,4,Material.REDSTONE,"Confirm "+pending,"Right click the same rule again",null);
            button(v,49,Material.COMPARATOR,"Compatibility",String.join(" | ",app.desk.compatibility()),"compatibility");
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
        for(int i=0;i<FightReview.EXTRA.size();i++){
            String mode=FightReview.EXTRA.get(i);
            button(v,36+i,Material.SPYGLASS,mode,mode.equals("extended")?"5 minutes at 20 TPS":"15 seconds at 20 TPS","check "+name+" "+mode);
        }
        if(app.allowed(staff,"admin")||app.allowed(staff,"review")||app.allowed(staff,"progress"))button(v,8,Material.ARROW,"Back","Online players",null);
        var head=item(Material.PLAYER_HEAD,name,"Open shadow reviews",true);
        var meta=(org.bukkit.inventory.meta.SkullMeta)head.getItemMeta();meta.setOwningPlayer(target);head.setItemMeta(meta);
        v.inventory.setItem(3,head);
        button(v,5,Material.SPYGLASS,"Shadow reviews","Manual checks and evidence",null);
        button(v,0,Material.CLOCK,"30-second timeline","Open recent events",null);
        button(v,1,Material.COMPARATOR,"Checks and compatibility","Inspect rules and false-positive warnings",null);
        button(v,2,Material.WRITTEN_BOOK,"Sessions","Compare previous means","compare "+name+" sessions");
        button(v,6,Material.SPYGLASS,"Priority","Read current evidence groups","verdict "+name);
        button(v,7,Material.REDSTONE,"Compatibility",String.join(" | ",app.desk.compatibility()),"compatibility");
        if(app.allowed(staff,"admin")||staff.hasPermission("sentinel.moderate")){
            boolean listed=app.data.contains("watchlist."+v.target);
            button(v,46,Material.ENDER_EYE,"Spectate","Use /sentinel return to leave","spectate "+name);
            button(v,47,Material.NAME_TAG,listed?"Remove from watchlist":"Add to watchlist","Change watchlist membership","watchlist "+name+(listed?" remove":" add"));
            button(v,48,Material.WRITABLE_BOOK,"Staff notes","Add with /sentinel notes "+name+" <text>","notes "+name);
        }
        live(v,staff,target);
        staff.openInventory(v.inventory);
    }
    private boolean canCheck(Player p){return app.allowed(p,"admin")||p.hasPermission("sentinel.check");}
    private void action(Player staff,View v,int slot,boolean right){
        Player target=Bukkit.getPlayer(v.target);
        if(!canCheck(staff)||target==null||!staff.canSee(target)){staff.closeInventory();return;}
        if(v.tab==100&&(slot==3||slot==5)){subpage(staff,target,103,0,null,null);return;}
        if(v.tab==100&&slot==8){show(staff,0,0);return;}
        if(v.tab==100&&(slot==0||slot==1)){subpage(staff,target,101+slot,0,null,null);return;}
        if(v.tab>100){
            if((v.tab==104||v.tab==106)&&(slot==47||slot==51)&&v.inventory.getItem(slot)!=null){
                subpage(staff,target,v.tab,v.page+(slot==47?-1:1),null,null);return;
            }
            if(v.tab==103&&slot==26){subpage(staff,target,108,0,null,null);return;}
            if(v.tab==103&&slot==7){subpage(staff,target,106,0,null,null);return;}
            if(v.tab==104&&slot==4||v.tab==103&&slot==8){subpage(staff,target,105,0,null,null);return;}
            if(slot==45){investigate(staff,target,null);return;}
            if(v.tab==101&&(slot==47||slot==49||slot==51)&&v.inventory.getItem(slot)!=null){
                subpage(staff,target,101,slot==49?0:v.page+(slot==47?-1:1),v.confirm,slot==49?null:v.rows);return;
            }
            String cmd=v.names.get(slot);if(cmd==null)return;
            if(v.tab==106&&(slot==48||slot==50)&&!cmd.equals(v.confirm)){
                subpage(staff,target,106,v.page,cmd,null);return;
            }
            if(v.tab==105&&right&&app.allowed(staff,"admin")&&cmd.startsWith("explain ")){
                String key=cmd.substring(8);
                if(key.equals("CrystalInventorySync")&&app.totems.external())return;
                String change=key+" "+ReviewPolicy.next(app.lab.mode(key));
                if(!change.equals(v.confirm)){subpage(staff,target,105,0,change,null);return;}
                app.lab.cycle(key);subpage(staff,target,105,0,null,null);return;
            }
            if(v.tab==102&&right&&cmd.startsWith("explain ")&&app.allowed(staff,"admin")){
                String k=cmd.substring(8);
                if(k.equals("TotemPrecision")&&app.totems.external())return;
                String change=k+(app.enabled(k)?" off":" on");
                if(!change.equals(v.confirm)){subpage(staff,target,102,0,change,null);return;}
                staff.performCommand("sentinel checks "+change);subpage(staff,target,102,0,null,null);return;
            }
            staff.closeInventory();staff.performCommand("sentinel "+cmd);return;
        }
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
        String clicked=v.names.get(slot);
        Bukkit.getScheduler().runTask(app,()->{
            if(!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder()!=v)return;
            if(v.tab==107){
                if(Objects.equals(clicked,v.names.get(slot)))clickSus(p,v,slot,event.isRightClick(),event.isShiftClick());
                else p.sendMessage("Queue changed. Select the player again.");
                return;
            }
            if(v.tab>=100){action(p,v,slot,event.isRightClick());return;}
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
            if(slot==48&&canCheck(p)){lab(p);return;}
            if(slot<9)show(p,slot,0);
            else if(v.names.containsKey(slot)){Player target=Bukkit.getPlayerExact(v.names.get(slot));if(target!=null && p.canSee(target))profile(p,target,false);}
            else if(v.tab==7 && slot==9){p.closeInventory();p.performCommand("sentinel setup");}
            else if(slot==49 || ((slot==45||slot==53)&&v.inventory.getItem(slot)!=null))
                show(p,v.tab,v.page+(slot==45?-1:slot==53?1:0));
        });
    }
    @EventHandler public void drag(InventoryDragEvent event){if(isPanel(event.getView()))event.setCancelled(true);}
}
