package dev.sentinel;
import java.util.UUID;
import static dev.sentinel.Counter.*;
public class CounterTest {
    private static Trace stream(String actions,int frames,int ms){
        Trace t=new Trace();
        for(int i=1;i<=frames;i++){
            long now=(long)i*ms*1000000;
            for(int j=0;j<actions.length();j++)t.action(actions.charAt(j),j,false,now);
            t.action('T',0,false,now);
        }
        return t;
    }
    private static void diagnostics(){
        long end=12000000000L;
        Trace normal=stream("MWA",240,50);
        assert normal.summary(end).review().isEmpty();
        assert normal.clicks(end).contains("packets/s 20 ");
        assert normal.clicks(end).contains("median 50.0ms");
        assert stream("AAP",240,50).summary(end).review().startsWith("Multiple");
        assert stream("AP",240,50).summary(end).review().startsWith("Repeated attack");
        assert stream("PP",240,50).summary(end).review().startsWith("Repeated placement");
        assert stream("AC",240,50).summary(end).review().startsWith("Inventory");
        assert stream("!",240,50).summary(end).review().startsWith("Invalid");
        assert stream("M",240,40).summary(9600000000L).review().startsWith("High");
        assert stream("A",100,40).summary(4000000000L).review().isEmpty();
        Trace busy=stream("AA",500,50);
        assert busy.frames.size()==240&&busy.attacks.size()==256;
        assert busy.summary(26000000000L).review().isEmpty();
        busy.action('T',0,false,27000000000L);
        assert busy.frames.size()==1;
        Trace blocked=new Trace();
        for(int i=1;i<=240;i++){
            long now=i*50000000L;
            blocked.action('A',1,false,now);blocked.action('A',2,true,now);
            blocked.action('T',0,false,now);
        }
        assert blocked.summary(end).review().isEmpty()&&blocked.frames.getLast().hits()==1;
        for(int i=0;i<200;i++)blocked.ping(i,0);
        assert blocked.pending.size()==128;
        blocked.pong(0,1);
        assert blocked.unmatched==1;
        for(int i=100;i<200;i++)blocked.pong(i,50000000);
        assert blocked.latency.size()==64&&blocked.latency.getLast()==50;
        assert Trace.valid(1,2,3,360,90)&&!Trace.valid(1,2,3,0,91);
        assert !Trace.valid(Double.NaN,0,0,0,0);
        assert !Physics.predict(0,0,0,0,-.0784,.026,false,.13,0,1,0).outside();
        assert Physics.predict(0,-.5,0,0,0,0,false,.13,0,1,0).outside();
        var walk=Physics.predict(0,0,.1,0,0,.1846,true,.13,0,1,0);
        assert !walk.outside()&&walk.inputError()<1e-6;
        assert Physics.predict(0,0,0,1,0,0,true,.13,0,0,0).outside();
    }
    public static void main(String[] args) {
        for(int slow=0;slow<=3;slow++){
            FightSlice boundary=new FightSlice();
            for(int i=0;i<20;i++) boundary.add(new FightSlice.Point(20*i,i,10,200,i>=slow));
            assert boundary.review(380)==(slow<=2);
        }
        FightSlice single=new FightSlice();
        for(int i=0;i<20;i++) single.add(new FightSlice.Point(i,1,40,199,true));
        assert !single.review(19);
        FightSlice slice=new FightSlice();
        for(int i=0;i<12;i++) {
            var point=new FightSlice.Point(i*20,2,40,199,true);
            assert slice.add(point);
            assert !slice.add(point);
        }
        assert slice.summary(220).contains("12/12");
        assert slice.review(220);
        assert !slice.review(220);
        assert slice.rows(220).size()==12;
        assert !slice.review(221);
        assert slice.rows(221).get(0).duration()==2;
        assert slice.add(new FightSlice.Point(221,1,40,200,true));
        assert !slice.add(new FightSlice.Point(222,1,40,180,true));
        assert slice.rows(222).isEmpty();
        for(int i=0;i<12;i++) slice.add(new FightSlice.Point(2000+i*20,1,i==5?120:25,200,true));
        assert !slice.review(2220);
        assert slice.rows(2820).isEmpty();
        diagnostics();
        Review220Test.run();
        var fresh=new FightSeries();
        for(int i=0;i<20;i++)fresh.add(new FightSeries.Point(i,i/10,"pair",12345));
        assert fresh.report(20,12000,20,90,500).qualifies();
        fresh.add(new FightSeries.Point(30,3,"pair",12345));
        assert !fresh.report(31,12000,20,90,500).qualifies();
        fresh.add(new FightSeries.Point(32,3,"pair",12345));
        fresh.add(new FightSeries.Point(33,3,"pair",12345));
        assert fresh.report(34,12000,20,90,500).qualifies();
        assert fresh.audit(34,10,"spread").contains("n=3");
        assert fresh.audit(34,10,"fightcheck").contains("latest 3");
        assert fresh.audit(34,10,"tickgrid").contains("0/3");
        assert fresh.audit(44,5,"tickgrid").isEmpty();
        long day=LinkHistory.DAY;
        var firstVisit=java.util.List.of("a "+(day*30+1));
        var sameDay=java.util.List.of(LinkHistory.record("a",day*30+3,day*10,firstVisit));
        var later=java.util.List.of(LinkHistory.record("a",day*31+5,day*10,sameDay));
        assert LinkHistory.sharedDays(sameDay,later,day*21)==1;
        assert LinkHistory.sharedDays(later,later,day*21)==2;
        assert LinkHistory.sharedDays(later,later,day*30+50)==1;
        assert LinkHistory.sharedDays(later,java.util.List.of("b "+day*31),day*20)==0;
        System.out.println("Fresh fight evidence, timing audits and distinct shared days passed");
        UUID onlineId=UUID.randomUUID(),offlineId=UUID.randomUUID();
        var visibleIds=java.util.Set.of(onlineId);
        var queue=new FlagLog();
        queue.add(new FlagLog.Row(1,onlineId,"Before","Expired","review"));
        queue.add(new FlagLog.Row(20000,onlineId,"Alex","VPN","login denied"));
        for(int i=0;i<20;i++)queue.add(new FlagLog.Row(12000+i,onlineId,"Alex","Crystal","progress"));
        queue.add(new FlagLog.Row(17000,onlineId,"Alex","Crystal","progress"));
        assert Suspects.rank(queue.select(0,""),java.util.Set.of(),visibleIds,false,30000,20000,3).isEmpty();
        queue.add(new FlagLog.Row(22000,onlineId,"Alex","Anchor","progress"));
        queue.add(new FlagLog.Row(20000,offlineId,"Sam","Crystal","review"));
        var suspects=Suspects.rank(queue.select(0,""),java.util.Set.of(),visibleIds,false,30000,20000,3);
        assert suspects.size()==1&&suspects.getFirst().rule().equals("Anchor")&&suspects.getFirst().events()==22;
        var everyone=Suspects.rank(queue.select(0,""),java.util.Set.of(),visibleIds,true,30000,20000,3);
        assert everyone.size()==2&&everyone.getFirst().id().equals(onlineId);
        assert everyone.getFirst().priority()&&!everyone.getLast().priority();
        var excluded=new FlagLog();
        excluded.add(new FlagLog.Row(21000,onlineId,"Alex","Grim","review"));
        excluded.add(new FlagLog.Row(22000,onlineId,"Alex","AutoTotemF 10K","review"));
        excluded.add(new FlagLog.Row(23000,onlineId,"Alex","CrystalPredictC","held"));
        assert Suspects.rank(excluded.select(0,""),java.util.Set.of(),visibleIds,true,30000,20000,3).isEmpty();
        excluded.add(new FlagLog.Row(24000,onlineId,"Alex","CrystalReplace","review"));
        excluded.add(new FlagLog.Row(24100,onlineId,"Alex","AnchorMacroC","review"));
        assert Suspects.rank(excluded.select(0,""),java.util.Set.of(),visibleIds,true,30000,20000,3).getFirst().reviews()==1;
        assert !Suspects.rank(excluded.select(0,""),java.util.Set.of(),visibleIds,true,30000,20000,3).getFirst().priority();
        var timeline=new CombatLog(180,4);
        timeline.record(0,1,"start");
        assert timeline.snapshot(150000000000L,180).size()==1&&timeline.snapshot(150000000000L,120).isEmpty();
        assert timeline.empty(180000000000L);
        for(String invalid:java.util.List.of("1.2.3.4/1","localhost","::/0","127.0.0.1/32")){
            try{VpnFeed.validate(java.util.List.of(invalid));throw new AssertionError("accepted invalid feed");}
            catch(IllegalArgumentException expected){}
        }
        try(var input=NetworkPolicy.class.getResourceAsStream("/vpn-networks.txt")){
            var snapshot=new String(input.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
            VpnFeed.validate(snapshot.lines().filter(x->!x.isBlank()&&!x.startsWith("#")).toList());
        }catch(java.io.IOException e){throw new AssertionError(e);}
        assert Suspects.rank(queue.select(0,""),visibleIds,visibleIds,true,30000,20000,3).size()==1;
        System.out.println("Suspect ranking, visibility, burst grouping and expiry passed");
        try{
            var vpn=NetworkPolicy.bundled();
            var v4=java.net.InetAddress.getByName("2.26.8.1");
            var v6=java.net.InetAddress.getByName("2001:550:1d05::1");
            var clean=java.net.InetAddress.getByName("192.0.2.11");
            var local=java.net.InetAddress.getByName("10.0.0.3");
            var empty=new NetworkPolicy.Ranges(java.util.List.of());
            var ranges=new NetworkPolicy.Ranges(java.util.List.of("192.0.2.8/30","192.0.2.0/28","10.0.0.0/8"));
            UUID user=UUID.randomUUID(),other=UUID.randomUUID();
            var gate=new NetworkPolicy.Gate(true,vpn,ranges,new NetworkPolicy.Ranges(java.util.List.of("192.0.2.10")),java.util.Set.of(other),"test");
            assert gate.block(user,v4)&&gate.block(user,v6)&&!gate.block(other,v6);
            assert gate.block(user,clean)&&!gate.block(user,local);
            assert !gate.block(user,java.net.InetAddress.getByName("192.0.2.10"));
            assert !ranges.contains(java.net.InetAddress.getByName("192.0.2.16"));
            assert !new NetworkPolicy.Gate(false,vpn,empty,empty,java.util.Set.of(),"").block(user,v4);
            byte[] secret=new byte[32];String token=NetworkPolicy.token(secret,v4);
            assert token.equals(NetworkPolicy.token(secret,v4))&&!token.equals(NetworkPolicy.token(secret,clean));
            secret[0]=5;assert !token.equals(NetworkPolicy.token(secret,v4));
            assert NetworkPolicy.shared(java.util.List.of(token+" 10"),java.util.List.of(token+" 20",token+" 30"))==1;
            assert NetworkPolicy.shared(java.util.List.of(token+" 10"),java.util.List.of("other 20"))==0;
            FlagLog log=new FlagLog();
            for(int i=0;i<2010;i++)log.add(new FlagLog.Row(i,user,"Alex","AnchorMacroC","review"));
            log.load(log.save());assert log.select(0,"").size()==2000;
            assert log.select(2000,"alex").size()==10&&log.select(2000,"Other").isEmpty();
            assert log.select(0,"").getFirst().time()==2009;
            assert FlagLog.counts(log.select(2000,"Alex")).containsValue(10);
            assert FlagLog.rule("CrystalReplaceB • example").equals("CrystalReplaceB");
            assert log.prune(2009)&&log.save().size()==1;
            System.out.println("VPN, exemptions, network tokens and flag retention passed");
        }catch(java.io.IOException e){throw new AssertionError(e);}
        assert ShadowRules.NEW.size()==23;
        assert ShadowRules.KEYS.containsAll(ShadowRules.NEW);
        assert ReviewPolicy.noisy(5,5)&&!ReviewPolicy.noisy(4,5)&&!ReviewPolicy.noisy(6,4);
        assert ReviewPolicy.fresh(1,0,1,0);
        assert !ReviewPolicy.fresh(2,2,2000,1);
        assert !ReviewPolicy.fresh(3,2,1200,1);
        assert ReviewPolicy.fresh(3,2,1201,1);
        assert !ReviewPolicy.eligible(120,100,true,"AnchorMacroC");
        assert !ReviewPolicy.eligible(120,100,false,"CrystalRecoveryB");
        assert ReviewPolicy.eligible(100,100,false,"SafeAnchorB");
        assert ReviewPolicy.next("paused").equals("shadow");
        FightSeries grid=new FightSeries();
        for(int i=0;i<30;i++)assert grid.add(new FightSeries.Point(i,i/10,"grid",50000+i));
        assert grid.aligned(30)&&!grid.aligned(13000);
        CombatLog longLog=new CombatLog(120,2);
        longLog.record(1,1,"first");longLog.record(2,2,"second");longLog.record(3,3,"third");
        assert longLog.snapshot(61000000000L,60).isEmpty();
        assert longLog.snapshot(61000000000L,120).size()==2;
        assert longLog.empty(121000000000L);
        System.out.println("Shadow Mode 2.0 policy and timeline tests passed");
        assert ShadowRules.KEYS.size()==38 && ShadowRules.HELP.size()==38;
        assert new java.util.HashSet<>(ShadowRules.KEYS).size()==38;
        assert ShadowRules.bar(0,0).equals("no data");
        FightSeries trial=new FightSeries();
        for(int i=1;i<=100;i++){
            assert trial.add(new FightSeries.Point(i,i<=95?1:2,"swap",12340));
            assert !trial.add(new FightSeries.Point(i,2,"swap",12340));
            var r=trial.report(i,12000,20,90,500);
            assert !ShadowRules.release(true,100,r);
            assert ShadowRules.release(false,100,r)==(i==100);
            if(i<=95)assert !ShadowRules.release(false,20,r);
        }
        assert !ShadowRules.release(false,100,trial.report(12101,12000,20,90,500));
        assert CombatLog.bar(0,0).startsWith("Waiting");
        assert CombatLog.bar(18,20).endsWith("18/20 (90%)");
        CombatLog events=new CombatLog();
        events.record(0,1,"place");events.record(1000000,2,"charge");
        var snap=events.snapshot(29999999999L);
        assert snap.size()==2&&snap.getFirst().endsWith("place")&&snap.getLast().endsWith("charge");
        assert events.snapshot(30000000000L).size()==1;
        assert events.empty(30001000000L)&&snap.size()==2;
        for(int n=0;n<1100;n++)events.record(n,n,"event");
        assert events.snapshot(1101).size()==1024;
        double[] recent214={50,50,51,49,51,49,51,50};
        assert CombatLog.comparable(recent214,recent214);
        assert !CombatLog.comparable(recent214,new double[]{50,50});
        assert !CombatLog.comparable(recent214,new double[]{80,80,80,80,80,80,80,80});
        assert !CombatLog.comparable(recent214,new double[]{5,5,20,30,70,80,90,110});
        assert CombatLog.context("lobby",java.util.Map.of("lobby","spawn")).equals("spawn");
        assert CombatLog.context("wild",java.util.Map.of()).equals("survival");
        var adaptive214=new FightSeries();
        for(int i=0;i<20;i++)adaptive214.add(new FightSeries.Point(i,1,"charge",50000));
        assert !adaptive214.adaptive(20,20);
        for(int i=0;i<10;i++)adaptive214.add(new FightSeries.Point(250+i,2,"charge",50000));
        assert adaptive214.adaptive(260,20);
        assert !adaptive214.adaptive(12200,20);
        assert FightSeries.groups(java.util.List.of(java.util.Map.entry("combat",5),java.util.Map.entry("utility",6)))==1;
        assert FightSeries.groups(java.util.List.of(java.util.Map.entry("combat",5),java.util.Map.entry("combat",8),java.util.Map.entry("inventory",20)))==2;
        FightSeries f213=new FightSeries();
        for(int i=0;i<20;i++){
            assert f213.add(new FightSeries.Point(i,1,"blast",50000+i%2*2000));
            assert !f213.add(new FightSeries.Point(i,1,"blast",50000));
        }
        assert !f213.report(21,12000,20,90,2000).qualifies();
        for(int i=0;i<3;i++)f213.add(new FightSeries.Point(250+i,2,"blast",51000));
        var report213=f213.report(255,12000,20,90,2000);
        assert report213.qualifies()&&report213.matches()==23&&report213.fights()==2&&report213.streak()==3;
        assert !f213.report(255,12000,20,90,1999).qualifies();
        assert !f213.report(255,12000,30,90,2000).qualifies();
        f213.add(new FightSeries.Point(256,2,"different",51000));
        assert !f213.report(257,12000,20,90,2000).qualifies();
        assert f213.report(257,10,20,90,2000).count()==4;
        assert f213.report(12256,12000,20,90,2000).count()==0;
        assert FightSeries.required(20,24,119,19.5)==20;
        assert FightSeries.required(20,25,119,19.5)==30;
        assert FightSeries.required(20,0,120,20)==30;
        assert FightSeries.required(20,0,10,19.4)==30;
        for(int i=0;i<250;i++)f213.add(new FightSeries.Point(i,1,"a",0));
        assert f213.report(250,12000,20,90,2000).count()==160;
        var timed=new PrecisionSeries();
        for(int i=0;i<30;i++){
            assert timed.add(i,i*100000000L,i<3?72000000:50000000+i%2*500000,null);
            assert !timed.add(i,i*100000000L,1,null);
        }
        var r212=timed.report(3000000000L,30,90,500000);
        assert r212.matches()==27&&r212.strong()&&r212.count()==30;
        assert !timed.report(3000000000L,30,90,499999).strong();
        assert !timed.report(3000000000L,31,90,500000).strong();
        assert timed.report(304000000000L,30,90,500000).count()==0;
        var paths=new PrecisionSeries();
        for(int i=0;i<15;i++)paths.add(i,i,0,i<2?"other":"C9>H1");
        assert paths.report(16,15,85,500000).strong();
        paths.add(16,16,0,"other");
        assert !paths.report(17,15,60,500000).strong();
        var clean=new Trace.Frame(60000000,1,1,0,0,0,1,1,0,0,"A");
        assert !PrecisionSeries.grouped(clean,10000000);
        assert PrecisionSeries.grouped(clean,59000000);
        assert PrecisionSeries.grouped(new Trace.Frame(60000000,1,1,0,0,0,1,1,0,1,"A"),10000000);
        assert PrecisionSeries.grouped(new Trace.Frame(60000000,2,1,0,0,0,1,1,0,0,"AA"),10000000);
        AnchorPrecision precision=new AnchorPrecision();
        for(int i=0;i<20;i++){
            assert precision.add(i,i*1000000000L, i<3?74000000:49900000+i%2*500000L,i>=3);
            assert !precision.add(i,i*1000000000L,1,true);
        }
        var band=precision.band(20000000000L,false,500000);
        assert band.matches()==17&&band.total()==20&&band.streak()==17&&band.rate()==20;
        assert band.strong(49900000,20,85)&&!band.strong(74000000,20,85);
        assert !band.strong(49900000,20,86);
        assert precision.band(20000000000L,true,500000).total()==17;
        assert precision.band(20000000000L,false,499999).matches()==9;
        assert precision.band(80000000000L,false,500000).rate()==0;
        assert precision.band(320000000000L,false,500000).total()==0;
        for(int i=0;i<250;i++)precision.add(i,i,12345,true);
        assert precision.rows.size()==200;
        var distribution=BehaviourAnalysis.stats(new double[]{1,2,3,4,90});
        assert distribution.median()==3&&distribution.mad()==1&&distribution.outliers()==1;
        assert distribution.mean()==20&&distribution.p10()==1.4;
        assert Double.isNaN(BehaviourAnalysis.stats(new double[]{1,1}).lag());
        assert BehaviourAnalysis.correlation(new double[]{1,2,3},new double[]{3,2,1})==-1;
        assert BehaviourAnalysis.repeats(java.util.List.of("a","b","c","d","a","b","c","d"))==1;
        assert BehaviourAnalysis.level(false,3,4)==0;
        assert BehaviourAnalysis.level(true,1,4)==1;
        assert BehaviourAnalysis.level(true,2,1)==2;
        assert BehaviourAnalysis.level(true,2,2)==3;
        assert Trend.share(19,20).equals("19/20 (95.0%)");
        assert Trend.share(0,0).equals("no samples");
        assert Trend.share(2,3).equals("2/3 (66.7%)");
        BurstWindow sampleWindow=new BurstWindow();
        for(int i=0;i<3;i++)sampleWindow.add(i,i!=1,3,10);
        assert sampleWindow.share().equals("2/3 (66.7%)");
        sampleWindow.add(12,true,3,10);
        assert sampleWindow.share().equals("1/1 (100.0%)");
        BurstWindow overlap=new BurstWindow();
        for(int i=0;i<6;i++)overlap.add(i,true,3,40);
        assert overlap.share().equals("6/6 (100.0%)");
        var strong=new LongPattern.Result(60,60,1,3,3);
        var weak=new LongPattern.Result(60,40,1,2,3);
        assert LongPattern.combined(strong,strong,100,500,1300);
        assert !LongPattern.combined(strong,weak,100,500,1300);
        assert !LongPattern.combined(strong,strong,null,500,1300);
        assert !LongPattern.combined(strong,strong,99,500,1300);
        long width=LongPattern.WIDTH,base=100*width;
        LongPattern history=new LongPattern(3,java.util.List.of("broken"),base);
        for(int window:new int[]{0,1,3}){
            long time=base+window*width;
            for(int i=0;i<20;i++)history.add(time,i==0?0:2);
            history=new LongPattern(3,history.save(),time);
            assert history.result(time,15,95).strong()==(window==3);
            assert !history.result(time,15,96).strong();
        }
        assert history.result(base+3*width,15,95).signature()==2;
        assert history.result(base+15*width,15,95).total()==0;
        assert UpdateFeed.newer("1.9.2","1.9.3");
        assert UpdateFeed.newer("1.9.0","1.9.2");
        assert UpdateFeed.newer("1.9.1","1.9.2");
        assert !UpdateFeed.newer("1.9.2","1.9.2");
        for(String key:new String[]{"AnchorBurst","CrystalBurst","ClosePlace","DoubleHand"})
            assert Calibration.check(key+" sample").equals(key);
        for(int[] rule:new int[][]{{6,20},{4,40},{5,200},{3,300}}){
            int need=rule[0],span=rule[1];
            BurstWindow quick=new BurstWindow(),slow=new BurstWindow(),expired=new BurstWindow();
            for(int i=0;i<need;i++){
                assert !quick.add(i,true,need,span);
                assert !quick.add(i,true,need,span);
                assert !expired.add(i,true,need,span);
            }
            for(int i=0;i<need;i++){
                assert quick.add(i+20,true,need,span)==(i==need-1);
                assert !expired.add(i+700,true,need,span);
            }
            for(int i=0;i<100;i++){
                assert !slow.add(i*span,true,need,span);
                assert !quick.add(i+100,false,need,span);
            }
        }
        var series=new TimingSeries();
        for(int i=1;i<=4;i++) {
            boolean due=series.add(new TimingSeries.Point(i,i*10,1,i<4),20,3,80,10);
            assert due==(i==3);
            assert !series.add(new TimingSeries.Point(i,999,1,true),20,3,80,10);
        }
        var stats=series.stats();
        assert stats.n()==4 && stats.fastest()==10 && stats.mean()==25 && stats.median()==25 && stats.matches()==3;
        assert Math.abs(stats.spread()-Math.sqrt(125))<1e-8;
        series.trim(21,20);assert series.stats().median()==30;
        series.trim(24,20);assert series.stats()==null;
        for(int i=0;i<5000;i++)assert !series.add(new TimingSeries.Point(i,i,i,true),6000,20,80,1200);
        assert series.stats().n()==2048;
        assert Calibration.check("CrystalK | timing").equals("CrystalK");
        var sustained=new TimingSeries();
        for(int tick=1;tick<=20;tick++)assert !sustained.addSustained(new TimingSeries.Point(tick,5,1,true),600,20,80,100);
        assert !sustained.addSustained(new TimingSeries.Point(150,5,1,true),600,20,80,100);
        assert sustained.addSustained(new TimingSeries.Point(151,5,1,true),600,20,80,100);
        assert !sustained.addSustained(new TimingSeries.Point(152,5,1,true),600,20,80,100);
        assert UpdateFeed.newer("1.9.0","1.10.0");
        assert !UpdateFeed.newer("1.9.0","1.9.0") && !UpdateFeed.newer("1.9.0","2.0.0");
        assert !UpdateFeed.newer("1.9.0","1.8.9");
        try {UpdateFeed.version("1.9.1-beta");throw new AssertionError();}catch(IllegalArgumentException expected){}
        precisionScenarios();
        var w = new WeaknessWindow();
        assert !w.trigger(1) && !w.trigger(1) && !w.trigger(202) && w.trigger(402);
        assert !w.trigger(403) && !w.trigger(1601) && !w.trigger(1602) && w.trigger(1603);
        w.select(1,2,true); assert w.consume(1,2)==0 && w.consume(1,2)==-1;
        w.select(2,3,true); assert w.consume(3,3)==1;
        w.select(4,2,true); assert w.consume(6,2)==-1;
        w.select(7,2,true); assert w.consume(7,1)==-1;
        w.select(9,1,true); w.select(9,2,false); assert w.consume(9,2)==-1;
        UUID p = UUID.randomUUID(), other = UUID.randomUUID();
        var punches=new PunchWindow();
        for(int tick=0;tick<7;tick++) { assert !punches.punch(p,tick); assert !punches.punch(p,tick); }
        assert punches.punch(p,19); assert !punches.punch(other,19);
        for(int tick=20;tick<26;tick++) assert !punches.punch(other,tick);
        assert !punches.punch(other,39); assert !punches.punch(other,40); 
        Anchor a = new Anchor(p,100,false,false);
        Trend rapid=new Trend();
        for(int i=0;i<10;i++)rapid.add(0,600,0,true);
        assert !rapid.recent(0).rapid();
        for(int i=1;i<10;i++)rapid.add(i,600,0,i<=7);
        assert rapid.recent(9).equals(new Trend.Recent(8,10));
        assert rapid.recent(9).rapid()&&!rapid.recent(600).rapid();
        rapid.add(10,600,0,false);assert !rapid.recent(10).rapid();
        assert a.interact(p,false,0)==a;
        assert a.interact(p,true,0).interact(p,true,1).interact(p,true,4).explosion(101)==Kind.ANCHOR2TICK;
        assert a.interact(other,true,0)==null;
        assert a.interact(p,false,1)==null;
        assert a.interact(p,true,0,101).interact(p,false,1,102).chargedAt()==101;
        var b = a.interact(p,true,0);
        assert b.explosion(100)==null;
        assert b.interact(other,false,1)==null;
        var armed = b.interact(p,false,1);
        assert armed.explosion(100)==Kind.ANCHOR1TICK;
        assert armed.explosion(101)==Kind.ANCHOR2TICK;
        assert armed.explosion(102)==Kind.ANCHOR3TICK;
        assert armed.explosion(103)==null;
        Crystal c = new Crystal(p,100);
        assert !c.fast(other,110,5);
        assert c.fast(p,200,0.0001);
        assert !c.fast(p,201,0.0001);
        assert c.fast(p,5000100,5);
        assert !c.fast(p,5000101,5);
        for (int target:new int[]{1,10,50,1000}) {
            int n=0;
            for(int i=1;i<=target*2;i++) {
                var step=add(n,target);
                assert step.review()==(i%target==0);
                n=step.review()?0:step.count();
            }
            assert n==0;
        }
        assert Review.fast(2,2,180,18.5);
        assert !Review.fast(3,2,80,20);
        assert !Review.fast(1,2,181,20);
        assert !Review.fast(1,2,20,18);
        assert !Review.fast(0,2,20,20);
        assert Review.current(7,1000,61000,1)==0;
        assert Review.current(7,1000,61000,0)==7;
        var actions=java.util.List.of("1:1 [log]","5:5 [alert]","20:20 [webhook]","20:20 [proxy]");
        assert Review.routes(actions).equals(java.util.List.of("1:1 [log]","5:5 sentinel grimflag %player% %vl% %check_name%"));
        for (String invalid:java.util.List.of("1:1 kick player","1:1 [alert]","1:1 sentinel grimflag")) {
            try { Review.routes(java.util.List.of("2:2 [alert]",invalid)); throw new AssertionError(); }
            catch (IllegalArgumentException expected) {}
        }
        FlightWindow window=new FlightWindow();
        for(int tick=0;tick<49;tick++) {
            assert !window.record(tick,300,50);
            assert !window.record(tick,300,50);
        }
        assert window.size(48,300)==49;
        assert window.record(49,300,50);
        assert window.size(300,300)==49;
        assert window.size(349,300)==0;
        assert !window.record(350,300,50);
        Trend t=new Trend();
        for(int i=0;i<19;i++) t.add(i,100,i<16?3:6,i<16);
        assert !t.frequent(t.hits,20,80);
        t.add(19,100,7,false);
        assert t.frequent(t.count(3),20,80);
        assert !t.frequent(t.hits,20,81);
        assert t.due(19,20) && !t.due(38,20) && t.due(39,20);
        t.trim(100,100);
        assert t.count(3)==15 && t.hits==15 && t.total()==19;
        t.trim(120,100);
        assert t.total()==0 && t.hits==0 && t.frequencies.isEmpty();
        for(int i=0;i<3000;i++)t.add(i,6000,i,true);
        assert t.total()==2048 && t.hits==2048 && t.count(0)==0 && t.count(2999)==1;
        assert !Accuracy.warnF(0,9999);
        assert Accuracy.warnF(9999,10000);
        assert Accuracy.warnF(0,10200);
        assert !Accuracy.warnF(10000,10001);
        var net=new Accuracy.Network();
        net.sample(40);net.sample(120);
        assert net.jitter()==80;
        for(int i=0;i<10;i++)net.sample(42);
        assert net.jitter()==0;
        assert Accuracy.priority(2,true).equals("INCONCLUSIVE");
        assert Accuracy.priority(1,false).equals("REVIEW");
        assert Accuracy.priority(2,false).startsWith("HIGH");
        var sequence=new Accuracy.Sequence();
        for(int i=0;i<4;i++)assert sequence.record(i,"a")==null;
        assert sequence.record(4,"b")==null;
        assert sequence.record(5,"c")!=null;
        assert sequence.record(99,"a")==null;
        Trend mixed=new Trend();
        for(int i=0;i<20;i++)mixed.add(i,100,4,i<15);
        assert mixed.count(4)==20 && mixed.matching(4)==15;
        assert !mixed.frequent(mixed.matching(4),20,80);
        mixed.trim(119,100);
        assert mixed.matching(4)==0 && mixed.total()==0;
        System.out.println("Sentinel timing and review counter tests passed");
    }

    private static void precisionScenarios() {
        var cycles=new CrystalCycles();
        var phases=new AnchorPhases();
        var layouts=new LayoutRefills();
        var natural=new java.util.Random(1700);
        int tick=0;
        for(int i=0;i<500;i++){
            tick+=2+natural.nextInt(8);
            assert cycles.record(tick,5+natural.nextDouble()*70,6000,20,80,1200).isEmpty();
            phases.damage(tick);
            assert phases.record(tick,3,1,6000,20,80,1200).isEmpty();
            assert layouts.record(tick,1L<<(i%2),1,true,6000,20,80,1200).isEmpty();
        }
        cycles=new CrystalCycles();
        layouts=new LayoutRefills();
        phases=new AnchorPhases();
        int crystal=0,anchor=0,totem=0;
        for(int i=0;i<40;i++) {
            int now=i*4+(i>=10?250:0);
            phases.damage(now);
            if(!phases.record(now,3,1,6000,20,80,1200).isEmpty())anchor++;
            if(!cycles.record(i*4,5,6000,20,80,1200).isEmpty())crystal++;
            if(!layouts.record(now,1L<<(i%3),1,true,6000,20,80,1200).isEmpty())totem++;
        }
        assert crystal==1 && anchor==1 && totem==1;
        var window=new WeaknessWindow();
        assert !window.repeated(0) && !window.repeated(0) && !window.repeated(1);
        assert !window.repeated(200) && !window.repeated(201) && window.repeated(202) && !window.repeated(203);
        window.discardEvidence();
        assert !window.repeated(1500);
        var net=new Accuracy.Network();
        for(int ping:new int[]{39,40,41,42})net.sample(ping);
        assert !net.spike(50,55) && net.spike(80,55);
        assert Review.decay(8,100,900100,15)==4 && Review.decay(8,100,1800100,15)==2;
        assert Review.decay(8,100,1800100,0)==8 && Review.decay(7,100,Long.MAX_VALUE,1)==0;
        assert Calibration.check("Grim | CrystalH test").isEmpty();
        assert Calibration.check("CRYSTAL | 1/1000 | CrystalH • cycle").equals("CrystalH");
        assert Calibration.summary(5,3,1).contains("75.0%");
        assert Calibration.summary(0,0,0).contains("unknown");
        System.out.println("Precision scenarios passed: 500 variable samples, repeated cycles, lag, decay and labels");
    }
}
