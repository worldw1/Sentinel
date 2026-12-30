package dev.sentinel;

final class ReviewPolicy {
    static boolean noisy(long valid,long dismissed){
        return valid+dismissed>=10 && dismissed*2>=valid+dismissed;
    }
    static boolean eligible(int count,int minimum,boolean aligned,String key){
        return count>=minimum&&!aligned&&!key.contains("Recovery");
    }
    static boolean fresh(int fight,int prior,int tick,int last){
        return fight!=prior&&(prior==0||tick-last>=1200);
    }
    static String next(String mode){
        return switch(mode){case "shadow" -> "review";case "review" -> "disabled";default -> "shadow";};
    }
}
