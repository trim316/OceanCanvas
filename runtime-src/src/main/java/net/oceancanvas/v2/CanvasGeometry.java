package net.oceancanvas.v2;

/** Immutable half-open block bounds. Partial chunks must use a masked path. */
public record CanvasGeometry(int minX, int minZ, int maxXExclusive, int maxZExclusive) {
    public CanvasGeometry {
        if (minX >= maxXExclusive || minZ >= maxZExclusive)
            throw new IllegalArgumentException("Empty canvas");
    }

    public int radius(){return Math.max(Math.max(-minX,-minZ),Math.max(maxXExclusive,maxZExclusive));}

    public enum Coverage { OUTSIDE, PARTIAL, FULL }

    public Coverage coverage(int chunkX, int chunkZ) {
        long x = 16L * chunkX, z = 16L * chunkZ;
        if (x >= maxXExclusive || z >= maxZExclusive ||
            x + 16 <= minX || z + 16 <= minZ) return Coverage.OUTSIDE;
        if (x >= minX && z >= minZ &&
            x + 16 <= maxXExclusive && z + 16 <= maxZExclusive) return Coverage.FULL;
        return Coverage.PARTIAL;
    }

    public boolean contains(int x, int z) {
        return x >= minX && x < maxXExclusive && z >= minZ && z < maxZExclusive;
    }

    public long intersectingChunks() {
        long nx = (long)Math.floorDiv(maxXExclusive - 1, 16) - Math.floorDiv(minX, 16) + 1;
        long nz = (long)Math.floorDiv(maxZExclusive - 1, 16) - Math.floorDiv(minZ, 16) + 1;
        return Math.multiplyExact(nx, nz);
    }

    /** Only previously ungenerated, fully contained, unprotected chunks may
     * enter the direct generation fast path. Unknown state must be refused
     * by the caller before invoking this method. */
    public boolean permitsDirectGeneration(int chunkX, int chunkZ,
                                           boolean provenUngenerated, boolean protectedChunk) {
        return provenUngenerated && !protectedChunk && coverage(chunkX, chunkZ) == Coverage.FULL;
    }
}
