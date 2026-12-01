package net.oceancanvas.v2;

import net.oceancanvas.v2.nativegen.NativeOceanSection;

/** Verifies the detached adapter rejects invalid section coordinates before touching palettes. */
public final class NativeOceanSectionAdmissionTest {
    public static void main(String[] args) {
        var plan = new OceanSectionPlan(-64, 320, 40, 63);
        for (int y : new int[]{-80, -63, 1, 320, Integer.MAX_VALUE}) {
            try {
                NativeOceanSection.build(plan, y, null, null, null, null, null, null, null);
                throw new AssertionError("accepted invalid section " + y);
            } catch (IllegalArgumentException expected) { }
        }
        System.out.println("NativeOceanSectionAdmissionTest PASS");
    }
}
