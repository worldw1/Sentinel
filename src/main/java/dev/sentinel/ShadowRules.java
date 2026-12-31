package dev.sentinel;

import java.util.*;

final class ShadowRules {
    static final List<String> NEW=List.of("CrystalPhasePair","CrystalBasePhasePair","AnchorToCrystalPhasePair","CrystalToAnchorPhasePair","AnchorPhasePair","SafeAnchorPhasePair","AnchorToCrystal","CrystalToAnchor","CrystalPredictC","CrystalReplaceB","CrystalChainC","CrystalRecoveryB","CrystalTargetSync","AnchorMacroC","AnchorChainB","SafeAnchorB","AnchorRecoveryB","AutoObsidianC","AutoWebC","AutoGapC","AutoShieldC","CombatSequenceC","HotbarPatternB");
    static final List<String> DEEP=List.of("crystaldeep","anchordeep","hotbarpattern","recoverydeep","reactiondeep","consistencydeep","networkdeep","session","compare");
    static final List<String> MODES=List.of("prediction","replacement","macro","swap","pearl","shield","itemuse","interruption","consistency","forensic");
    static final List<String> KEYS=List.of("CrystalPhasePair","CrystalBasePhasePair","AnchorToCrystalPhasePair","CrystalToAnchorPhasePair","AnchorPhasePair","SafeAnchorPhasePair","AnchorToCrystal","CrystalToAnchor","CrystalPredictC","CrystalReplaceB","CrystalChainC","CrystalRecoveryB","CrystalTargetSync","AnchorMacroC","AnchorChainB","SafeAnchorB","AnchorRecoveryB","AutoObsidianC","AutoWebC","AutoGapC","AutoShieldC","CombatSequenceC","HotbarPatternB","CrystalPredictionB","CrystalReplace","CrystalBurstC","CrystalInventorySync","CrystalDamageResponse","AnchorMacroB","AnchorSwapBack","AnchorChain","SafeAnchorAdaptive","AutoObsidianB","AutoWebB","AutoPearlCatch","AutoShieldB","AutoToolB","CombatSequenceB");
    static final List<String> HELP=List.of("Blast to replacement and confirmed hit","Fresh obsidian to crystal placement and confirmed hit","Anchor trigger to crystal placement and hit","Crystal blast to anchor placement and trigger","Placement to charge and detonation","Placement to cover and detonation","Anchor trigger to placement of the next confirmed crystal by hit interval","Crystal explosion to next completed anchor placement by cover order","Placement to confirmed attack by preceding action","Same-base replacement by health band","Explosion to next confirmed hit by placement interval","Denied placement to accepted placement by combat action","Opponent change to placement","Charge and detonation timing by slot","Successive detonations by cover use","Cover placement by side and charge order","Interrupted anchor placement by combat action","Base to placement by attack interval","Movement to web by distance band","Incoming damage to apple consumption by health","Weapon to shield input by health","Four successive combat actions","Four hotbar slots by combat action","Confirmed placement to attack by slot","Explosion to same-base replacement","Time across four confirmed blasts","Inventory click to placement","Incoming melee to crystal placement","Charge, swap and trigger order","Return to pre-trigger slot","Trigger to next placement","Covered cycles by health band","Base to blast through placement","Movement to web by opponent stance","Opponent pearl to follow-up throw","Shield input by incoming weapon","Tool selection to block damage","Three consecutive action types");
    static boolean release(boolean shadow,int minimum,FightSeries.Report r){
        return !shadow && r.qualifies() && r.count()>=Math.max(12,minimum);
    }
    static String bar(long hits,long total){
        if(total==0)return "no data";
        int n=(int)(10*hits/total);
        return "▰".repeat(n)+"▱".repeat(10-n)+" "+hits+"/"+total;
    }
}
