package ru.mrail.railclimbing;

import net.minecraft.entity.Entity;

/** Pure math shared by server and client: where a climbing player stands. */
public final class ClimbPlacement {
    public static final int FLIP_TICKS = 10;
    public static final double GAP = 0.02;
    /** Distance of the body centre from the car wall when hanging. */
    public static final double SIDE_OFFSET = 0.32;
    /** How far below the roof the feet hang (hands reach the roof edge). */
    public static final double HANG_DROP = 1.72;
    public static final double EDGE_MARGIN = 0.35;
    /** A flip to the side is allowed within this distance of the roof edge. */
    public static final double EDGE_REACH = 0.9;

    public static final class Result {
        public double x, y, z;
        /** 1 = lying on the roof, 0 = hanging vertically. */
        public double prone;
        /** Yaw (Minecraft convention) that makes the player face the car wall. */
        public double wallYaw;
        /** Smoothed blend, 0 = roof, 1 = side. */
        public double smooth;
    }

    private ClimbPlacement() {}

    public static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static double clampU(double u, StockAccess.Geom g) {
        double lo = g.rear + 0.4, hi = g.front - 0.4;
        if (lo > hi) return (g.rear + g.front) / 2.0;
        return clamp(u, lo, hi);
    }

    public static double clampV(double v, StockAccess.Geom g) {
        double m = Math.max(0.0, g.halfWidth - 0.25);
        return clamp(v, -m, m);
    }

    /** 0 = roof pose, 1 = side pose, in between while flipping. */
    public static double blend(ClimbState s, float partial) {
        double f = s.flipping ? clamp((s.flipTicks + partial) / FLIP_TICKS, 0.0, 1.0) : 0.0;
        if (s.pose == 0) return s.flipping ? f : 0.0;
        return s.flipping ? 1.0 - f : 1.0;
    }

    public static void compute(ClimbState s, StockAccess.Geom g, float partial, Result out) {
        double b = blend(s, partial);
        double e = b * b * (3.0 - 2.0 * b);
        double side = s.side >= 0 ? 1.0 : -1.0;
        double u = clampU(s.u, g);
        double vRoof = clampV(s.v, g);
        double vSide = side * (g.halfWidth + SIDE_OFFSET);
        double v = vRoof + (vSide - vRoof) * e + Math.sin(Math.PI * e) * side * 0.15;
        double yRoof = g.roofY + GAP;
        double ySide = g.roofY - HANG_DROP;
        out.x = g.cx + g.fx * u + g.rx * v;
        out.z = g.cz + g.fz * u + g.rz * v;
        out.y = yRoof + (ySide - yRoof) * e;
        out.smooth = e;
        out.prone = 1.0 - e;
        // Face the car: direction = -side * lateral = side * (cos a, sin a)
        double a = Math.toRadians(g.yaw);
        double dx = side * Math.cos(a), dz = side * Math.sin(a);
        out.wallYaw = Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** Applies position, zero motion and the prone hitbox. Runs at the end of the player tick. */
    public static void apply(Entity p, Result r) {
        Util.setSize(p, 0.6F, r.prone > 0.5 ? 0.6F : 1.8F);
        p.setPosition(r.x, r.y, r.z);
        p.motionX = 0.0;
        p.motionY = 0.0;
        p.motionZ = 0.0;
        p.fallDistance = 0.0F;
        p.onGround = true;
    }
}
