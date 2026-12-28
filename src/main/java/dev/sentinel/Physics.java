package dev.sentinel;

// One-tick vanilla travel candidates. Only applicable to ordinary full-block surfaces and free air.
final class Physics {
    record Result(double horizontal,double vertical,double inputError) {
        boolean outside(){return horizontal>.055||vertical>.055;}
    }
    static Result predict(double vx,double vy,double vz,double dx,double dy,double dz,
                          boolean grounded,double speed,double yaw,int forward,int left){
        double friction=grounded?.91*.6:.91;
        double ax=dx-friction*vx,az=dz-friction*vz;
        double acceleration=grounded?speed:.026;
        double envelope=Math.max(0,Math.hypot(ax,az)-acceleration-.006);
        double vertical=grounded?Math.abs(dy):Math.abs(dy-(vy-.08)*.98);
        double norm=Math.max(1,Math.hypot(forward,left));
        double theta=Math.toRadians(yaw);
        double x=(left*Math.cos(theta)-forward*Math.sin(theta))/norm;
        double z=(forward*Math.cos(theta)+left*Math.sin(theta))/norm;
        // Input is client-reported and can lag the movement by a tick.
        double best=Double.POSITIVE_INFINITY;
        for(double scale:new double[]{0,.2,.3,.77,1})
            best=Math.min(best,Math.hypot(ax-x*scale*acceleration,az-z*scale*acceleration));
        return new Result(envelope,vertical,best);
    }
}
