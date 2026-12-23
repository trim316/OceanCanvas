package net.oceancanvas.v2;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GenerationForecastTest {
    @Test void avoidsFalsePrecision() {
        assertEquals("ETA sampling",GenerationForecast.describe(List.of(1d,2d,3d),300));
        assertEquals("ETA unstable",GenerationForecast.describe(List.of(0d,0d,0d,100d),300));
        assertEquals("ETA sampling",GenerationForecast.describe(List.of(1d,2d,Double.NaN,1d),300));
    }
    @Test void finiteWindow() {
        assertEquals("ETA 0 min",GenerationForecast.describe(List.of(),0));
        assertEquals("ETA 2-2 min",GenerationForecast.describe(List.of(1d,1d,1d,1d),120));
        assertEquals("ETA 8-15 min",GenerationForecast.describe(List.of(8d,9d,11d,12d),6000));
    }
}
