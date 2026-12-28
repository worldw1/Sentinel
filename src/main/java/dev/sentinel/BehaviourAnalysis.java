package dev.sentinel;

import java.util.*;

final class BehaviourAnalysis {
    record Stats(double mean,double median,double sd,double cv,double mad,double p10,double p90,double lag,double entropy,int outliers){
        String display(){
            return String.format(Locale.ROOT,"mean %.2f median %.2f SD %.2f CV %s MAD %.2f p10–90 %.2f–%.2f lag1 %s entropy %.2f bits outliers %d",
                mean,median,sd,num(cv),mad,p10,p90,num(lag),entropy,outliers);
        }
    }
    static String num(double v){return Double.isFinite(v)?String.format(Locale.ROOT,"%.2f",v):"n/a";}
    static double q(double[] x,double p){
        double i=p*(x.length-1);int a=(int)i;
        return x[a]+(x[(int)Math.ceil(i)]-x[a])*(i-a);
    }
    static Stats stats(double[] values){
        if(values.length==0)throw new IllegalArgumentException();
        double[] x=values.clone();Arrays.sort(x);
        double mean=Arrays.stream(x).average().orElseThrow(),median=q(x,.5),variance=0,lag=0,entropy=0;
        var bins=new HashMap<Long,Integer>();
        double[] abs=new double[x.length];
        for(int i=0;i<x.length;i++){
            double d=values[i]-mean;
            variance+=d*d;
            if(i>0)lag+=d*(values[i-1]-mean);
            abs[i]=Math.abs(x[i]-median);
            bins.merge(Math.round(x[i]),1,Integer::sum);
        }
        Arrays.sort(abs);double mad=q(abs,.5),sd=Math.sqrt(variance/x.length);
        for(int n:bins.values()){double p=n/(double)x.length;entropy-=p*Math.log(p)/Math.log(2);}
        int outliers=mad==0?0:(int)Arrays.stream(abs).filter(a->a>5.19*mad).count();
        return new Stats(mean,median,sd,mean==0?Double.NaN:sd/Math.abs(mean),mad,q(x,.1),q(x,.9),
            variance==0?Double.NaN:lag/variance,entropy,outliers);
    }
    static double correlation(double[] a,double[] b){
        if(a.length!=b.length||a.length<3)return Double.NaN;
        double x=Arrays.stream(a).average().orElseThrow(),y=Arrays.stream(b).average().orElseThrow(),ab=0,aa=0,bb=0;
        for(int i=0;i<a.length;i++){double u=a[i]-x,v=b[i]-y;ab+=u*v;aa+=u*u;bb+=v*v;}
        return aa==0||bb==0?Double.NaN:ab/Math.sqrt(aa*bb);
    }
    static int repeats(List<String> actions){
        Set<List<String>> seen=new HashSet<>();int repeats=0;
        for(int i=4;i<=actions.size();i++){
            List<String> seq=actions.subList(i-4,i);
            if(new HashSet<>(seq).size()>=3&&!seen.add(seq))repeats++;
        }
        return repeats;
    }
    static int level(boolean healthy,int families,int encounters){
        if(!healthy)return 0;
        if(families==0)return 0;
        if(families==1)return 1;
        return encounters>=2?3:2;
    }
}
