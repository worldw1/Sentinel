package dev.sentinel;

import java.util.*;

final class Calibration {
    static final List<String> TRACKED=List.of("CrystalH","AnchorG","AntiWeaknessB","AutoTotemH","CrystalI","CrystalJ","CrystalK","AnchorH","AnchorI","AutoTotemI","AutoTotemJ","AutoGapB","AutoPotC","AutoPearlB","AutoMendB","AutoToolA","CrystalBurst","AnchorBurst","DoubleHand","ClosePlace","CrystalPhasePair","CrystalBasePhasePair","AnchorToCrystalPhasePair","CrystalToAnchorPhasePair","AnchorPhasePair","SafeAnchorPhasePair","AnchorToCrystal","CrystalToAnchor","CrystalPredictC","CrystalReplaceB","CrystalChainC","CrystalRecoveryB","CrystalTargetSync","AnchorMacroC","AnchorChainB","SafeAnchorB","AnchorRecoveryB","AutoObsidianC","AutoWebC","AutoGapC","AutoShieldC","CombatSequenceC","HotbarPatternB","CrystalPredictionB","CrystalReplace","CrystalBurstC","CrystalInventorySync","CrystalDamageResponse","AnchorMacroB","AnchorSwapBack","AnchorChain","SafeAnchorAdaptive","AutoObsidianB","AutoWebB","AutoPearlCatch","AutoShieldB","AutoToolB","CombatSequenceB","CrystalAdaptive","CrystalChainAdvanced","CrystalInterrupt","CrystalDamageSync","AnchorAdaptive","AnchorChargePrecision","AnchorDetonatePrecision","SafeAnchorGeometry","SafeAnchorSequence","CombatSwapPrecision","AutoTrapPrecision","AutoObsidian","AutoMendPrecision","AutoPotionPrecision","AutoShield","CombatRecovery","CrystalRhythm","CrystalRecovery","CrystalSwapBack","CrystalMultiTarget","AnchorRecovery","AnchorSequence","SafeAnchorAdvanced","HotbarMacro","InventoryRhythm","AutoPearlPrecision","AutoGapPrecision","AutoWebPrecision","CombatTransitions","ReactionPrecision","CrystalPrecision","CrystalChain","CrystalSwitch","CrystalBurstB","CrystalRotation","CrystalTarget","CrystalPredict","TotemPrecision","DoubleHandPrecision","TotemSlot","TotemReaction","TotemSwapBack","InventoryClosePrecision","TotemSequence","AnchorPrecision","SafeAnchorPrecision","AnchorLong","CrystalZero","FastPlace","SafeAnchor","JumpReset","CombinedMacro");
    static String check(String detail) {
        if (detail.startsWith("Grim") || detail.startsWith("Manual")) return "";
        for (String name:TRACKED)
            if(detail.startsWith(name+" ") || detail.contains(" | "+name+" "))return name;
        return "";
    }
    static String summary(long total,long valid,long falseFlags) {
        long rated=valid+falseFlags;
        return total+" reviews, "+rated+" labeled, "+falseFlags+" false, "+
            (rated==0?"precision unknown":String.format(Locale.ROOT,"%.1f%% staff-confirmed among labeled",100.0*valid/rated));
    }
}
