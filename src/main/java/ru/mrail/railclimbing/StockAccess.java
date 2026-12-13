package ru.mrail.railclimbing;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;

/**
 * Reads rolling stock geometry from Immersive Railroading by reflection.
 * IR 1.10 is built on Universal Mod Core: the Minecraft entity is cam72cam.mod.entity.ModdedEntity,
 * and the stock itself (CustomEntity) is behind ModdedEntity.getSelf(). Neither jar is needed to compile.
 *
 * Car frame (verified in IR bytecode, RealBB): forward = (-sin yaw, cos yaw), lateral = (-cos yaw, -sin yaw),
 * the box spans [rear, front] along forward and +-width/2 along lateral around (centerX, centerZ).
 */
public final class StockAccess {
    private static final String MODDED = "cam72cam.mod.entity.ModdedEntity";
    private static final String STOCK = "cam72cam.immersiverailroading.entity.EntityRollingStock";

    private static Method getSelf;
    private static Field selfField;
    private static Method getCollision;
    private static Field fFront, fRear, fWidth, fHeight, fYaw, fCx, fCy, fCz;
    private static boolean warned;

    public static final class Geom {
        public double cx, cz, floorY, roofY, front, rear, halfWidth, yaw;
        public double fx, fz, rx, rz;

        void finish() {
            double a = Math.toRadians(yaw);
            fx = -Math.sin(a);
            fz = Math.cos(a);
            rx = -Math.cos(a);
            rz = -Math.sin(a);
            if (rear > front) {
                double t = rear;
                rear = front;
                front = t;
            }
        }

        /** Returns {u, v} of a world point in the car frame. */
        public double[] toLocal(double x, double z) {
            double dx = x - cx, dz = z - cz;
            return new double[] {dx * fx + dz * fz, dx * rx + dz * rz};
        }
    }

    private StockAccess() {}

    private static boolean hasName(Class<?> c, String name) {
        while (c != null) {
            if (c.getName().equals(name)) return true;
            c = c.getSuperclass();
        }
        return false;
    }

    private static void warnOnce(Throwable t) {
        if (!warned) {
            warned = true;
            RailClimbing.LOG.error("Cannot read Immersive Railroading stock (version mismatch?)", t);
        }
    }

    /** The IR rolling stock object behind a Minecraft entity, or null. Finds it without relying on member names. */
    private static Object self(Entity e) {
        if (e == null || !hasName(e.getClass(), MODDED)) return null;
        try {
            Object o = null;
            if (selfField != null) o = selfField.get(e);
            else if (getSelf != null) o = getSelf.invoke(e);
            if (o == null) {
                try {
                    Method m = e.getClass().getMethod("getSelf");
                    Object v = m.invoke(e);
                    if (v != null && hasName(v.getClass(), STOCK)) {
                        getSelf = m;
                        o = v;
                    }
                } catch (NoSuchMethodException ignored) {
                }
            }
            if (o == null) {
                for (Class<?> c = e.getClass(); c != null && o == null && !c.getName().startsWith("net.minecraft");
                     c = c.getSuperclass()) {
                    for (Field f : c.getDeclaredFields()) {
                        if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
                        f.setAccessible(true);
                        Object v = f.get(e);
                        if (v != null && hasName(v.getClass(), STOCK)) {
                            selfField = f;
                            o = v;
                            break;
                        }
                    }
                }
            }
            return o != null && hasName(o.getClass(), STOCK) ? o : null;
        } catch (Throwable t) {
            warnOnce(t);
            return null;
        }
    }

    public static boolean isStock(Entity e) {
        return self(e) != null;
    }

    private static double d(Field f, Object o) throws IllegalAccessException {
        return f.getDouble(o);
    }

    private static Field field(Class<?> c, String n) throws NoSuchFieldException {
        Field f = c.getDeclaredField(n);
        f.setAccessible(true);
        return f;
    }

    /** Geometry of the stock entity, or null if it is not a stock. */
    public static Geom geom(Entity e) {
        Object s = self(e);
        if (s == null) return null;
        Geom g = new Geom();
        try {
            if (getCollision == null) {
                for (Method m : s.getClass().getMethods()) {
                    if (m.getName().equals("getCollision") && m.getParameterCount() == 0
                            && m.getReturnType().getName().endsWith("RealBB")) {
                        getCollision = m;
                    }
                }
            }
            Object bb = getCollision == null ? null : getCollision.invoke(s);
            if (bb != null) {
                if (fFront == null) {
                    Class<?> c = bb.getClass();
                    fFront = field(c, "front");
                    fRear = field(c, "rear");
                    fWidth = field(c, "width");
                    fHeight = field(c, "height");
                    fYaw = field(c, "yaw");
                    fCx = field(c, "centerX");
                    fCy = field(c, "centerY");
                    fCz = field(c, "centerZ");
                }
                g.front = d(fFront, bb);
                g.rear = d(fRear, bb);
                g.halfWidth = d(fWidth, bb) / 2.0;
                g.cx = d(fCx, bb);
                g.cz = d(fCz, bb);
                g.floorY = d(fCy, bb);
                g.roofY = g.floorY + d(fHeight, bb);
                g.yaw = fYaw.getFloat(bb);
                g.finish();
                return g;
            }
        } catch (Throwable t) {
            warnOnce(t);
        }
        // Fallback: world-aligned bounding box of the entity.
        AxisAlignedBB b = e.getEntityBoundingBox();
        double dx = b.maxX - b.minX, dz = b.maxZ - b.minZ;
        g.cx = (b.minX + b.maxX) / 2.0;
        g.cz = (b.minZ + b.maxZ) / 2.0;
        g.floorY = b.minY;
        g.roofY = b.maxY;
        g.front = Math.max(dx, dz) / 2.0;
        g.rear = -g.front;
        g.halfWidth = Math.min(dx, dz) / 2.0;
        g.yaw = dz >= dx ? 0.0 : 90.0;
        g.finish();
        return g;
    }
    /** Nearest rolling stock whose box is within `reach` blocks (horizontally) of the entity, or null. */
    public static Entity findNearest(World w, Entity from, double reach) {
        AxisAlignedBB box = from.getEntityBoundingBox().grow(reach + 40.0, 12.0, reach + 40.0);
        List<Entity> list = w.getEntitiesWithinAABB(Entity.class, box);
        Entity best = null;
        double bd = Double.MAX_VALUE;
        for (Entity e : list) {
            if (e == from) continue;
            Geom g = geom(e);
            if (g == null) continue;
            double[] l = g.toLocal(from.posX, from.posZ);
            double du = Math.max(0.0, Math.max(g.rear - l[0], l[0] - g.front));
            double dv = Math.max(0.0, Math.abs(l[1]) - g.halfWidth);
            double dist = Math.hypot(du, dv);
            if (from.posY > g.roofY + 2.0 || from.posY < g.floorY - 3.0) continue;
            if (dist < bd) {
                bd = dist;
                best = e;
            }
        }
        return bd <= reach ? best : null;
    }

    /** Human-readable summary of what is around, for debugging. */
    public static String diagnose(World w, Entity from) {
        Map<String, Integer> counts = new TreeMap<String, Integer>();
        int modded = 0, stocks = 0;
        for (Entity e : w.getEntitiesWithinAABB(Entity.class, from.getEntityBoundingBox().grow(40.0, 12.0, 40.0))) {
            if (e == from) continue;
            if (hasName(e.getClass(), MODDED)) {
                modded++;
                if (self(e) != null) stocks++;
            }
            String n = e.getClass().getName();
            Integer c = counts.get(n);
            counts.put(n, c == null ? 1 : c + 1);
        }
        return "entities within 40 blocks: " + counts + "; UMC entities=" + modded + ", recognised stock=" + stocks;
    }
}
