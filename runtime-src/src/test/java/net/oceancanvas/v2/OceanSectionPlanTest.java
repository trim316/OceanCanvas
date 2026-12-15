package net.oceancanvas.v2;

public final class OceanSectionPlanTest {
    private static void require(boolean ok) {
        if (!ok) throw new AssertionError("Ocean section regression");
    }
    private static void invalid(Runnable r) {
        try { r.run(); } catch (IllegalArgumentException | IndexOutOfBoundsException expected) { return; }
        throw new AssertionError("Invalid geometry accepted");
    }
    public static void main(String[] args) {
        for (int floor = -63; floor < 80; floor++) {
            for (int sea = floor + 1; sea < 96; sea++) {
                var plan = new OceanSectionPlan(-64, 96, floor, sea);
                for (int bottom = -64; bottom < 96; bottom += 16) {
                    OceanSectionPlan.Material first = null;
                    boolean mixed = false;
                    for (int y = bottom; y < bottom + 16; y++) {
                        var expected = y == -64 ? OceanSectionPlan.Material.BEDROCK :
                            y < floor ? OceanSectionPlan.Material.STONE :
                            y == floor ? OceanSectionPlan.Material.FLOOR :
                            y <= sea ? OceanSectionPlan.Material.WATER : OceanSectionPlan.Material.AIR;
                        require(plan.at(y) == expected);
                        if (first == null) first = expected;
                        else if (first != expected) mixed = true;
                    }
                    require(plan.section(bottom) == (mixed ? OceanSectionPlan.Section.MIXED :
                        OceanSectionPlan.Section.valueOf(first.name())));
                }
            }
        }
        var p = new OceanSectionPlan(-64, 320, 20, 63);
        invalid(() -> p.at(-65));
        invalid(() -> p.at(320));
        invalid(() -> p.section(-63));
        invalid(() -> p.section(320));
        invalid(() -> new OceanSectionPlan(-63, 320, 20, 63));
        invalid(() -> new OceanSectionPlan(-64, 320, 63, 63));
        invalid(() -> new OceanSectionPlan(-64, 320, 20, 320));
        System.out.println("OceanSectionPlanTest PASS");
    }
}
