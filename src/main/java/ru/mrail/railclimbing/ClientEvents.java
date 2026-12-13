package ru.mrail.railclimbing;

import java.util.Iterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

/** Client: mouse grips, movement input, flip key, and position mirroring. */
@SideOnly(Side.CLIENT)
public class ClientEvents {
    public static final KeyBinding FLIP =
            new KeyBinding("key.railclimbing.flip", Keyboard.KEY_F, "key.categories.railclimbing");

    /** Hold to grip with the main hand (was: right mouse button). */
    public static final KeyBinding GRIP_MAIN =
            new KeyBinding("key.railclimbing.gripMain", Keyboard.KEY_A, "key.categories.railclimbing");
    /** Hold to grip with the off hand (was: left mouse button). */
    public static final KeyBinding GRIP_OFF =
            new KeyBinding("key.railclimbing.gripOff", Keyboard.KEY_D, "key.categories.railclimbing");

    /** [0] = off hand (D), [1] = main hand (A): a DOWN was sent and not yet matched by UP. */
    private final boolean[] gripSent = new boolean[2];
    private final boolean[] wasDown = new boolean[2];
    private boolean flipWas, jumpWas;
    private float lastF, lastS;
    private int ticks;

    public static void apply(StateMessage m) {
        if (!m.attached) {
            ClimbState.CLIENT.remove(m.playerId);
            return;
        }
        ClimbState s = ClimbState.CLIENT.get(m.playerId);
        if (s == null) {
            s = new ClimbState();
            ClimbState.CLIENT.put(m.playerId, s);
        }
        s.attached = true;
        s.mainHand = m.main;
        s.offHand = m.off;
        s.flipping = m.flipping;
        s.pose = m.pose;
        s.side = m.side;
        s.stockId = m.stockId;
        s.flipTicks = m.flipTicks;
        s.u = m.u;
        s.v = m.v;
    }

    private static void send(int action, int target, float f, float st) {
        RailClimbing.NET.sendToServer(new ClimbMessage(action, target, f, st));
    }

    private static void debug(EntityPlayerSP p, String msg) {
        if (!ClimbConfig.debug) return;
        RailClimbing.LOG.info("[client] {}", msg);
        p.sendStatusMessage(new TextComponentString("[RailClimbing] " + msg), false);
    }

    private static boolean keyDown(int code) {
        return code > 0 && Keyboard.isKeyDown(code);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.player;
        if (p == null || mc.world == null) {
            ClimbState.CLIENT.clear();
            gripSent[0] = false;
            gripSent[1] = false;
            return;
        }

        ClimbState s = ClimbState.client(p);
        boolean attached = s != null && s.attached;
        for (int i = 0; i < 2; i++) {
            boolean main = i == 1;
            boolean down = mc.currentScreen == null && keyDown((main ? GRIP_MAIN : GRIP_OFF).getKeyCode());
            boolean edge = down && !wasDown[i];
            wasDown[i] = down;
            if (down && !gripSent[i]) {
                ItemStack held = main ? p.getHeldItemMainhand() : p.getHeldItemOffhand();
                if (!held.isEmpty()) {
                    if (edge) debug(p, "the " + (main ? "main" : "off") + " hand must be empty");
                    continue;
                }
                int target = -1;
                if (!attached) {
                    if (ClimbConfig.requireSneakToGrab && !p.isSneaking()) {
                        if (edge) debug(p, "requireSneakToGrab is on: hold Shift");
                        continue;
                    }
                    Entity stock = null;
                    RayTraceResult r = mc.objectMouseOver;
                    if (r != null && r.typeOfHit == RayTraceResult.Type.ENTITY && r.entityHit != null
                            && StockAccess.isStock(r.entityHit)) {
                        stock = r.entityHit;
                    }
                    if (stock == null) stock = StockAccess.findNearest(mc.world, p, ClimbConfig.reach);
                    if (stock == null) {
                        if (edge) {
                            debug(p, "no train within " + ClimbConfig.reach + " blocks. "
                                    + StockAccess.diagnose(mc.world, p));
                        }
                        continue;
                    }
                    target = stock.getEntityId();
                    if (edge) debug(p, "grip request sent, car entity id " + target);
                }
                send(main ? ClimbMessage.RIGHT_DOWN : ClimbMessage.LEFT_DOWN, target, 0.0F, 0.0F);
                gripSent[i] = true;
            } else if (!down && gripSent[i]) {
                send(main ? ClimbMessage.RIGHT_UP : ClimbMessage.LEFT_UP, -1, 0.0F, 0.0F);
                gripSent[i] = false;
            }
        }

        boolean flipNow = mc.currentScreen == null && keyDown(FLIP.getKeyCode());
        boolean jumpNow = mc.currentScreen == null && mc.gameSettings.keyBindJump.isKeyDown();
        if (attached) {
            float f = p.movementInput.moveForward, st = p.movementInput.moveStrafe;
            if (f != lastF || st != lastS) {
                send(ClimbMessage.INPUT, -1, f, st);
                lastF = f;
                lastS = st;
            }
            if (flipNow && !flipWas) send(ClimbMessage.FLIP, -1, 0.0F, 0.0F);
            if (jumpNow && !jumpWas) send(ClimbMessage.RELEASE, -1, 0.0F, 0.0F);
        } else {
            lastF = 0.0F;
            lastS = 0.0F;
        }
        flipWas = flipNow;
        jumpWas = jumpNow;

        if (++ticks % 40 == 0) {
            Iterator<Integer> it = ClimbState.CLIENT.keySet().iterator();
            while (it.hasNext()) {
                if (mc.world.getEntityByID(it.next()) == null) it.remove();
            }
        }
    }

    /**
     * Put every climbing player where the car says, at the end of their tick. For the local player this
     * runs before the position packet is sent, so the server sees the same position.
     */
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.side != Side.CLIENT || e.phase != TickEvent.Phase.END) return;
        EntityPlayer p = e.player;
        ClimbState s = ClimbState.client(p);
        if (s == null || !s.attached) return;
        Entity stock = p.world.getEntityByID(s.stockId);
        StockAccess.Geom g = stock == null ? null : StockAccess.geom(stock);
        if (g == null) return;
        ClimbPlacement.Result r = new ClimbPlacement.Result();
        ClimbPlacement.compute(s, g, 0.0F, r);
        ClimbPlacement.apply(p, r);
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        ClimbState.CLIENT.clear();
    }
}
