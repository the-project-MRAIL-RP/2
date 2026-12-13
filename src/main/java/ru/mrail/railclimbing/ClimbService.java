package ru.mrail.railclimbing;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;

/** Server-side logic. */
public final class ClimbService {
    public static final int DETACH_SILENT = 0, DETACH_INHERIT = 1, DETACH_JUMP = 2;

    private ClimbService() {}

    public static void handle(EntityPlayerMP p, ClimbMessage m) {
        switch (m.action) {
            case ClimbMessage.RIGHT_DOWN: grip(p, true, m.targetId); break;
            case ClimbMessage.LEFT_DOWN: grip(p, false, m.targetId); break;
            case ClimbMessage.RIGHT_UP: release(p, true); break;
            case ClimbMessage.LEFT_UP: release(p, false); break;
            case ClimbMessage.FLIP: flip(p); break;
            case ClimbMessage.INPUT: input(p, m.forward, m.strafe); break;
            case ClimbMessage.RELEASE: {
                ClimbState s = ClimbState.server(p);
                if (s != null && s.attached) detach(p, DETACH_JUMP);
                break;
            }
            default: break;
        }
    }

    static void reject(EntityPlayerMP p, String why) {
        if (!ClimbConfig.debug) return;
        RailClimbing.LOG.info("[server] grip rejected for {}: {}", p.getName(), why);
        p.sendStatusMessage(new net.minecraft.util.text.TextComponentString("[RailClimbing/server] " + why), false);
    }

    static void sync(EntityPlayerMP p, ClimbState s) {
        StateMessage m = StateMessage.of(p.getEntityId(), s);
        RailClimbing.NET.sendTo(m, p);
        RailClimbing.NET.sendToAllTracking(m, p);
    }

    public static void grip(EntityPlayerMP p, boolean main, int targetId) {
        if (!p.isEntityAlive() || p.isSpectator() || p.isRiding()) {
            reject(p, "dead / spectator / riding");
            return;
        }
        ItemStack held = main ? p.getHeldItemMainhand() : p.getHeldItemOffhand();
        if (!held.isEmpty()) {
            reject(p, "hand is not empty");
            return;
        }
        ClimbState s = ClimbState.server(p);
        if (s == null || !s.attached) {
            Entity e = p.world.getEntityByID(targetId);
            StockAccess.Geom g = StockAccess.geom(e);
            if (g == null) {
                reject(p, "entity " + targetId + " is not recognised as rolling stock");
                return;
            }
            double[] l = g.toLocal(p.posX, p.posZ);
            double du = Math.max(0.0, Math.max(g.rear - l[0], l[0] - g.front));
            double dv = Math.max(0.0, Math.abs(l[1]) - g.halfWidth);
            if (Math.hypot(du, dv) > ClimbConfig.reach + 1.0) {
                reject(p, "too far from the car: " + Math.hypot(du, dv));
                return;
            }
            if (p.posY > g.roofY + 2.0 || p.posY < g.floorY - 3.0) {
                reject(p, "wrong height: player y=" + p.posY + ", car y " + g.floorY + ".." + g.roofY);
                return;
            }
            s = new ClimbState();
            s.attached = true;
            s.stockId = e.getEntityId();
            s.u = ClimbPlacement.clampU(l[0], g);
            s.v = ClimbPlacement.clampV(l[1], g);
            s.side = l[1] >= 0.0 ? 1 : -1;
            ClimbState.SERVER.put(p.getUniqueID(), s);
        }
        if (main) s.mainHand = true;
        else s.offHand = true;
        sync(p, s);
    }

    public static void release(EntityPlayerMP p, boolean main) {
        ClimbState s = ClimbState.server(p);
        if (s == null || !s.attached) return;
        if (main) s.mainHand = false;
        else s.offHand = false;
        if (!s.mainHand && !s.offHand) detach(p, DETACH_INHERIT);
        else sync(p, s);
    }

    public static void input(EntityPlayerMP p, float f, float st) {
        ClimbState s = ClimbState.server(p);
        if (s == null || !s.attached) return;
        s.inForward = Float.isNaN(f) ? 0.0F : Math.max(-1.0F, Math.min(1.0F, f));
        s.inStrafe = Float.isNaN(st) ? 0.0F : Math.max(-1.0F, Math.min(1.0F, st));
    }

    public static void flip(EntityPlayerMP p) {
        ClimbState s = ClimbState.server(p);
        if (s == null || !s.attached || s.flipping) return;
        if (!s.bothHands()) {
            p.sendStatusMessage(new TextComponentTranslation("railclimbing.message.hands"), true);
            return;
        }
        StockAccess.Geom g = StockAccess.geom(p.world.getEntityByID(s.stockId));
        if (g == null) return;
        if (s.pose == 0) {
            if (Math.abs(s.v) < g.halfWidth - ClimbPlacement.EDGE_REACH) {
                p.sendStatusMessage(new TextComponentTranslation("railclimbing.message.edge"), true);
                return;
            }
            s.side = s.v >= 0.0 ? 1 : -1;
        } else {
            s.v = s.side * (g.halfWidth - ClimbPlacement.EDGE_MARGIN);
        }
        s.flipping = true;
        s.flipTicks = 0;
        sync(p, s);
    }

    public static void detach(EntityPlayerMP p, int mode) {
        ClimbState s = ClimbState.SERVER.remove(p.getUniqueID());
        if (s == null || !s.attached) return;
        if (mode != DETACH_SILENT) {
            Entity e = p.world.getEntityByID(s.stockId);
            if (e != null) {
                p.motionX = e.posX - e.prevPosX;
                p.motionZ = e.posZ - e.prevPosZ;
            }
            p.motionY = mode == DETACH_JUMP ? 0.3 : 0.0;
            p.velocityChanged = true;
        }
        s.attached = false;
        sync(p, s);
    }

    public static void tick(EntityPlayerMP p) {
        ClimbState s = ClimbState.server(p);
        if (s == null || !s.attached) return;
        if (!p.isEntityAlive() || p.isSpectator() || p.isRiding()) {
            detach(p, DETACH_SILENT);
            return;
        }
        if (s.mainHand && !p.getHeldItemMainhand().isEmpty()) s.mainHand = false;
        if (s.offHand && !p.getHeldItemOffhand().isEmpty()) s.offHand = false;
        if (!s.mainHand && !s.offHand) {
            detach(p, DETACH_INHERIT);
            return;
        }
        Entity e = p.world.getEntityByID(s.stockId);
        StockAccess.Geom g = e == null || e.isDead ? null : StockAccess.geom(e);
        if (g == null) {
            detach(p, DETACH_SILENT);
            return;
        }

        boolean dirty = false;
        if (s.flipping) {
            s.flipTicks++;
            dirty = true;
            if (s.flipTicks >= ClimbPlacement.FLIP_TICKS) {
                s.pose = 1 - s.pose;
                s.flipping = false;
                s.flipTicks = 0;
            }
        } else if (s.bothHands() && (s.inForward != 0.0F || s.inStrafe != 0.0F)) {
            double f = s.inForward, st = s.inStrafe;
            double len = Math.sqrt(f * f + st * st);
            if (len > 1.0) {
                f /= len;
                st /= len;
            }
            double yaw = Math.toRadians(p.rotationYaw);
            double sin = Math.sin(yaw), cos = Math.cos(yaw);
            double wx = st * cos - f * sin, wz = f * cos + st * sin;
            double sp = ClimbConfig.moveSpeed;
            s.u = ClimbPlacement.clampU(s.u + (wx * g.fx + wz * g.fz) * sp, g);
            if (s.pose == 0) {
                s.v = ClimbPlacement.clampV(s.v + (wx * g.rx + wz * g.rz) * sp, g);
            }
            dirty = true;
        }

        ClimbPlacement.Result r = new ClimbPlacement.Result();
        ClimbPlacement.compute(s, g, 0.0F, r);
        ClimbPlacement.apply(p, r);
        Util.capturePosition(p);
        Util.resetFloating(p);
        if (dirty) sync(p, s);
    }
}
