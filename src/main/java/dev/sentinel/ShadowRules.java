package dev.sentinel;

import java.util.*;

final class ShadowRules {
    static final List<String> MODES=List.of("prediction","replacement","macro","swap","pearl","shield","itemuse","interruption","consistency","forensic");
    static final List<String> KEYS=List.of("CrystalPredictionB","CrystalReplace","CrystalBurstC","CrystalInventorySync","CrystalDamageResponse","AnchorMacroB","AnchorSwapBack","AnchorChain","SafeAnchorAdaptive","AutoObsidianB","AutoWebB","AutoPearlCatch","AutoShieldB","AutoToolB","CombatSequenceB");
    static final List<String> HELP=List.of("Confirmed placement to attack by slot","Explosion to same-base replacement","Time across four confirmed blasts","Inventory click to placement","Incoming melee to crystal placement","Charge, swap and trigger order","Return to pre-trigger slot","Trigger to next placement","Covered cycles by health band","Base to blast through placement","Movement to web by opponent stance","Opponent pearl to follow-up throw","Shield input by incoming weapon","Tool selection to block damage","Three consecutive action types");
    static boolean release(boolean shadow,int minimum,FightSeries.Report r){
        return !shadow && r.qualifies() && r.count()>=Math.max(12,minimum);
    }
    static String bar(long hits,long total){
        if(total==0)return "no data";
        int n=(int)(10*hits/total);
        return "▰".repeat(n)+"▱".repeat(10-n)+" "+hits+"/"+total;
    }
}
