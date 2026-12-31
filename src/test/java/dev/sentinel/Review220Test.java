package dev.sentinel;

import java.util.*;
import java.net.*;

final class Review220Test {
    static void run(){
        var baseRanges=new NetworkPolicy.Ranges(List.of("192.0.2.0/24","2001:db8::/32"));
        var partial=new NetworkPolicy.Ranges(List.of("192.0.2.0/26","192.0.2.128/26","2001:db8::/33"));
        assert partial.retainsHalf(baseRanges)&&partial.overlap(baseRanges,false).intValue()==128;
        assert baseRanges.overlap(partial,false).intValue()==128;
        assert !new NetworkPolicy.Ranges(List.of("192.0.2.0/24","2001:db9::/32")).retainsHalf(baseRanges);
        var phases=new FightSeries();
        for(int i=0;i<6;i++)phases.add(new FightSeries.Point(i,1,"pair",12000+i,23000-i));
        assert phases.audit(6,100,"cyclecost").contains("6/6");
        assert phases.audit(6,100,"phasegrid").contains("first 0/6");
        for(int i=6;i<9;i++)phases.add(new FightSeries.Point(i,2,"pair",50000,13000));
        assert phases.aligned(9);
        assert LinkHistory.compare(List.of("a 86400000"),List.of("a 172800000"),0,1).latestDay()==-1;
        var mixed=List.of("x 86400000","y 172800000","x 345600000");
        assert LinkHistory.compare(mixed,mixed,0,1).consecutiveDays()==1;
        var cycles=new FightSeries();
        for(int i=0;i<6;i++)cycles.add(new FightSeries.Point(i,1,"switch",30000+i,20000-i));
        assert cycles.audit(6,100,"totalgrid").contains("6/6");
        assert cycles.audit(6,100,"handoff").contains("6/6");
        assert cycles.aligned(6);
        assert cycles.audit(6,5,"handoff").contains("Need 6");
        var changed=new NetworkPolicy.Ranges(List.of("192.0.2.0/25","198.51.100.0/24","2001:db8::/32"));
        assert changed.retainsHalf(baseRanges)&&!baseRanges.retainsHalf(changed);
        var runs=new FightSeries();
        for(int i=0;i<10;i++)runs.add(new FightSeries.Point(i,i<7?1:2,i==7?"other":"same",11200));
        assert runs.audit(10,100,"runs").contains("7 actions");
        assert runs.audit(10,100,"balance").contains("7/10");
        var boundary=new FightSeries();
        for(int i=0;i<10;i++)boundary.add(new FightSeries.Point(i,i<7?1:2,"same",11200));
        assert boundary.report(10,100,10,90,500).streak()==3;
        var rows=List.of("token 172800000 1 2","token 172800000 1 2","bad x");
        assert LinkHistory.compare(rows,rows,0,2).equals(new LinkHistory.Comparison(1,2,1,2,2));
        try{
            new NetworkPolicy.Ranges(List.of("::ffff:c000:201/24"));
            throw new AssertionError("Mapped IPv4 accepted");
        }catch(IllegalArgumentException expected){}
        var series=new FightSeries();
        for(int i=0;i<90;i++)series.add(new FightSeries.Point(i,1,"phase",13100,22500));
        for(int i=90;i<100;i++)series.add(new FightSeries.Point(i,2,i<96?"different":"phase",13100,22500));
        var report=series.report(100,12000,20,90,2000);
        assert report.matches()==94&&report.fights()==1&&!report.qualifies();
        for(int i=100;i<110;i++)series.add(new FightSeries.Point(i,3,"phase",13100,22500));
        assert series.report(110,12000,20,90,2000).qualifies();
        assert series.audit(110,12000,"phasepairs").contains("22.50 / 13.10");
        assert !series.aligned(110);
        var grid=new FightSeries();
        for(int i=0;i<16;i++)grid.add(new FightSeries.Point(i*3,1,"pair",i<8?12000:18000,50000));
        assert grid.aligned(50);
        assert grid.audit(50,90,"spacing").contains("14/14");
        assert grid.audit(50,90,"drift").contains("+6.00ms");
        assert grid.audit(50,15,"drift").contains("Need 12");
        long day=LinkHistory.DAY;
        var links=List.of("token1 "+12*day+" 10 11 12","token2 "+13*day);
        var comparison=LinkHistory.compare(links,List.of("token1 "+12*day+" 11 12","token2 "+13*day),9*day,2);
        assert comparison.networks()==2&&comparison.dates()==3&&comparison.repeatedNetworks()==1;
        assert LinkHistory.compare(links,links,14*day,1).networks()==0;
        var base=new NetworkPolicy.Ranges(List.of("192.0.2.0/24","2001:db8::/40"));
        var merged=new NetworkPolicy.Ranges(List.of("192.0.2.0/24","192.0.2.0/25","2001:db8::/40"));
        assert merged.similarSize(base)&&merged.intervals(false)==1;
        assert !new NetworkPolicy.Ranges(List.of("192.0.0.0/16","2001:db8::/40")).similarSize(base);
        assert !new NetworkPolicy.Ranges(List.of("192.0.2.0/24","2001:db8::/48")).similarSize(base);
        UUID id=UUID.randomUUID();
        var list=Suspects.rank(List.of(new FlagLog.Row(5,id,"Alex","CrystalPhasePair","review"),
            new FlagLog.Row(10,id,"Alex","Grim","review"),new FlagLog.Row(6000,id,"Alex","AnchorPhasePair","progress"),
            new FlagLog.Row(11000,id,"Alex","AutoTotemF","review")),Set.of(),Set.of(id),false,12000,13000,3);
        assert list.size()==1&&list.getFirst().priority()&&list.getFirst().bursts()==2;
        assert list.getFirst().families().equals(List.of("anchor","crystal"));
        assert list.getFirst().explanation().contains("2 bursts");
        System.out.println("Independent fights, phase pairs, queue reasons, network comparisons and update bounds passed");
    }
}
