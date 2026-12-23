package net.oceancanvas.v2;

import java.util.Collection;
import java.util.Locale;

/** A descriptive estimate only. Never used for admission, writes or deadlines. */
final class GenerationForecast {
    // Two-sided Student t critical values for 95%, df 1..11 (12-sample window).
    private static final double[] T = {0,12.706,4.303,3.182,2.776,2.571,2.447,2.365,2.306,2.262,2.228,2.201};

    static String describe(Collection<Double> rates, int left) {
        if (left <= 0) return "ETA 0 min";
        int n = rates.size();
        if (n < 4 || n > T.length || rates.stream().anyMatch(r -> !Double.isFinite(r) || r < 0))
            return "ETA sampling";
        double mean = rates.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
        double sum = 0;
        for (double r : rates) sum += (r-mean)*(r-mean);
        double margin = T[n-1]*Math.sqrt(sum/(n*(n-1.0)));
        if (mean <= margin || !Double.isFinite(mean+margin)) return "ETA unstable";
        long low = (long)Math.ceil(left/(mean+margin)/60);
        long high = (long)Math.ceil(left/(mean-margin)/60);
        if (high > 99999) return "ETA unstable";
        return String.format(Locale.ROOT, "ETA %d-%d min", Math.max(1,low), Math.max(1,high));
    }
}
