package net.oceancanvas.v2;

import java.util.Collection;
import net.oceancanvas.mod.performance.OceanCanvasIoPressureGovernor;
import net.oceancanvas.mod.performance.OceanCanvasResourceBudgetGovernor;

/** Server-thread ticket admission. Existing work always continues draining. */
final class Admission {
    private final int limit;
    private int rate=16;
    private String limiter="NONE";

    Admission(String profile) {
        limit=switch(profile) {
            case "quiet" -> 32;
            case "balanced" -> 96;
            case "overnight" -> 128;
            case "custom" -> Integer.parseInt(System.getProperty("oceancanvas.maxPending","96"));
            default -> throw new IllegalArgumentException("Unknown pregen profile "+profile);
        };
        if(limit<2 || limit>128) throw new IllegalArgumentException("maxPending must be 2..128");
        rate=Math.min(rate,limit);
    }

    int next(double tickMs,double heap,long now,Collection<Long> tickets) {
        int pending=tickets.size(), stale=0;
        long oldest=0;
        for(long start:tickets) {
            long age=(now-start)/1_000_000L;
            oldest=Math.max(age,oldest);
            if(age>=5000) stale++;
        }
        var io=OceanCanvasIoPressureGovernor.evaluate(rate,pending,pending,stale,oldest);
        var budget=OceanCanvasResourceBudgetGovernor.evaluate(rate,tickMs,heap,io,pending,limit*3/4,limit);
        limiter=budget.limiter().name();
        int allowed=Math.max(0,Math.min(limit-pending,budget.admissionCap()));
        if(heap>=0.76 || tickMs>=45 || stale>0) rate=Math.max(2,rate/2);
        else if(pending<limit*3/4) rate=Math.min(limit,rate+2);
        return allowed;
    }

    public String toString() { return "limit="+limit+" rate="+rate+" limiter="+limiter; }
}
