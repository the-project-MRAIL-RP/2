package ru.mrail.railclimbing;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;

/** Climb state of one player. Server keeps the truth, the client keeps a synced copy. */
public final class ClimbState {
    public static final Map<UUID, ClimbState> SERVER = new HashMap<UUID, ClimbState>();
    public static final Map<Integer, ClimbState> CLIENT = new HashMap<Integer, ClimbState>();

    public boolean attached;
    /** Right mouse button / main hand. */
    public boolean mainHand;
    /** Left mouse button / off hand. */
    public boolean offHand;
    public boolean flipping;
    /** 0 = on the roof (prone), 1 = hanging on the side. */
    public int pose;
    /** Which side (+1 / -1 along the car's lateral axis). */
    public int side = 1;
    public int stockId;
    public int flipTicks;
    /** Position in the car's frame: u along the car, v across it. */
    public double u, v;
    /** Server only: last movement input from the client. */
    public float inForward, inStrafe;

    public boolean bothHands() {
        return mainHand && offHand;
    }

    public static ClimbState client(EntityPlayer p) {
        return CLIENT.get(p.getEntityId());
    }

    public static ClimbState server(EntityPlayer p) {
        return SERVER.get(p.getUniqueID());
    }
}
