package net.oceancanvas.v2;

import net.minecraft.server.level.WorldGenRegion;

public final class SculkScope {
    private SculkScope(){}
    public static final ThreadLocal<WorldGenRegion> CURRENT=new ThreadLocal<>();
}
