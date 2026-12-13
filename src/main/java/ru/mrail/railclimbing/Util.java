package ru.mrail.railclimbing;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;

/** Small reflection helpers for protected / obfuscated members. */
public final class Util {
    private static Method setSize;
    private static boolean setSizeFailed;
    private static Method capture;
    private static boolean captureFailed;
    private static Field floating;
    private static boolean floatingFailed;

    private Util() {}

    private static Method findMethod(Class<?> c, Class<?>[] args, String... names) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            for (String n : names) {
                try {
                    Method m = k.getDeclaredMethod(n, args);
                    m.setAccessible(true);
                    return m;
                } catch (NoSuchMethodException ignored) {
                }
            }
        }
        return null;
    }

    /** Entity#setSize is protected (srg func_70105_a). */
    public static void setSize(Entity e, float w, float h) {
        if (setSizeFailed) return;
        try {
            if (setSize == null) {
                setSize = findMethod(Entity.class, new Class<?>[] {float.class, float.class},
                        "setSize", "func_70105_a");
                if (setSize == null) {
                    setSizeFailed = true;
                    return;
                }
            }
            if (e.width != w || e.height != h) setSize.invoke(e, w, h);
        } catch (Throwable t) {
            setSizeFailed = true;
        }
    }

    /**
     * The server replays client movement from the last accepted position; after we teleport the player
     * with the train we must move that baseline too, otherwise vanilla reports "moved wrongly".
     */
    public static void capturePosition(EntityPlayerMP p) {
        if (captureFailed || p.connection == null) return;
        try {
            if (capture == null) {
                capture = findMethod(NetHandlerPlayServer.class, new Class<?>[0],
                        "captureCurrentPosition", "func_184342_d");
                if (capture == null) {
                    captureFailed = true;
                    return;
                }
            }
            capture.invoke(p.connection);
        } catch (Throwable t) {
            captureFailed = true;
        }
    }

    /** Vanilla kicks players "floating" for 80 ticks without a block below; riding a train roof triggers it. */
    public static void resetFloating(EntityPlayerMP p) {
        if (floatingFailed || p.connection == null) return;
        try {
            if (floating == null) {
                for (String n : new String[] {"floatingTickCount", "field_147365_f"}) {
                    try {
                        floating = NetHandlerPlayServer.class.getDeclaredField(n);
                        floating.setAccessible(true);
                        break;
                    } catch (NoSuchFieldException ignored) {
                    }
                }
                if (floating == null) {
                    floatingFailed = true;
                    RailClimbing.LOG.warn("floatingTickCount not found: set allow-flight=true on the server");
                    return;
                }
            }
            floating.setInt(p.connection, 0);
        } catch (Throwable t) {
            floatingFailed = true;
        }
    }
}
