package dev.sentinel;
import java.util.UUID;
import static dev.sentinel.Counter.*;
public class CounterTest {
    public static void main(String[] args) {
        UUID p = UUID.randomUUID(), other = UUID.randomUUID();
        Anchor a = new Anchor(p,100,false,false);
        assert a.interact(other,true,0)==null;
        assert a.interact(p,false,1)==null;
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
        System.out.println("Sentinel timing and review counter tests passed");
    }
}
