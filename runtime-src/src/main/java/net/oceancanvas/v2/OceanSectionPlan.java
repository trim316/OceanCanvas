package net.oceancanvas.v2;

/** Pure flat-ocean prototype. No world writes or Minecraft dependencies. */
public record OceanSectionPlan(int minY, int maxYExclusive, int floorY, int seaY) {
    public enum Material { BEDROCK, STONE, FLOOR, WATER, AIR }
    public enum Section { BEDROCK, STONE, FLOOR, WATER, AIR, MIXED }
    public OceanSectionPlan {
        if (minY >= floorY || floorY >= seaY || seaY >= maxYExclusive ||
            Math.floorMod(minY,16)!=0 || Math.floorMod(maxYExclusive,16)!=0)
            throw new IllegalArgumentException("Invalid ocean vertical geometry");
    }
    public Material at(int y) {
        if (y < minY || y >= maxYExclusive) throw new IndexOutOfBoundsException();
        if (y == minY) return Material.BEDROCK;
        if (y < floorY) return Material.STONE;
        if (y == floorY) return Material.FLOOR;
        if (y <= seaY) return Material.WATER;
        return Material.AIR;
    }
    public Section section(int bottomY) {
        if (Math.floorMod(bottomY,16)!=0 || bottomY < minY ||
            (long)bottomY+16 > maxYExclusive) throw new IllegalArgumentException("Invalid section");
        Material first=at(bottomY), last=at(bottomY+15);
        return first==last ? Section.valueOf(first.name()) : Section.MIXED;
    }
}
