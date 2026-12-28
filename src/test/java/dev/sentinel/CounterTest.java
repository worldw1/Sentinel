package dev.sentinel;
import java.util.UUID;
import static dev.sentinel.Counter.*;
public class CounterTest {
    public static void main(String[] args) {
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
}
