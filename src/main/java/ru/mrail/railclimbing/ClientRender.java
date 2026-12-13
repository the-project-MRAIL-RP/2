package ru.mrail.railclimbing;

import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Client: body pose (lying on the roof / hanging on the side) and the model swap. */
@SideOnly(Side.CLIENT)
public class ClientRender {
    private boolean pushed;

    public static void installModels() {
        Map<String, RenderPlayer> skins = Minecraft.getMinecraft().getRenderManager().getSkinMap();
        for (Map.Entry<String, RenderPlayer> en : skins.entrySet()) {
            boolean slim = "slim".equals(en.getKey());
            swapModel(en.getValue(), new ClimbModelPlayer(0.0F, slim));
        }
    }

    private static void swapModel(RenderPlayer r, ModelBase model) {
        for (String n : new String[] {"mainModel", "field_77045_g"}) {
            try {
                Field f = RenderLivingBase.class.getDeclaredField(n);
                f.setAccessible(true);
                f.set(r, model);
                return;
            } catch (Throwable ignored) {
            }
        }
        RailClimbing.LOG.warn("Could not replace the player model: arms will not be raised while climbing");
    }

    private static float lerpAngle(float a, float b, float t) {
        return a + MathHelper.wrapDegrees(b - a) * t;
    }

    @SubscribeEvent
    public void onPre(RenderPlayerEvent.Pre e) {
        pushed = false;
        EntityPlayer p = e.getEntityPlayer();
        ClimbState s = ClimbState.client(p);
        if (s == null || !s.attached) return;
        Entity stock = p.world.getEntityByID(s.stockId);
        StockAccess.Geom g = stock == null ? null : StockAccess.geom(stock);
        if (g == null) return;

        float pt = e.getPartialRenderTick();
        ClimbPlacement.Result r = new ClimbPlacement.Result();
        ClimbPlacement.compute(s, g, pt, r);

        float look = p.prevRotationYaw + (p.rotationYaw - p.prevRotationYaw) * pt;
        float yaw = lerpAngle(look, (float) r.wallYaw, (float) r.smooth);
        p.renderYawOffset = yaw;
        p.prevRenderYawOffset = yaw;

        GlStateManager.pushMatrix();
        pushed = true;
        float tf = (float) r.prone;
        if (tf > 0.01F) {
            double rad = Math.toRadians(yaw);
            float ax = (float) Math.cos(rad), az = (float) Math.sin(rad);
            float fx = (float) -Math.sin(rad), fz = (float) Math.cos(rad);
            GlStateManager.translate(e.getX(), e.getY(), e.getZ());
            GlStateManager.translate(-fx * 0.9F * tf, 0.25F * tf, -fz * 0.9F * tf);
            GlStateManager.rotate(90.0F * tf, ax, 0.0F, az);
            GlStateManager.translate(-e.getX(), -e.getY(), -e.getZ());
        }
    }

    @SubscribeEvent
    public void onPost(RenderPlayerEvent.Post e) {
        if (pushed) {
            GlStateManager.popMatrix();
            pushed = false;
        }
    }

    /** A rotated name tag would float in the wrong place, hide it while someone lies on the roof. */
    @SubscribeEvent
    public void onSpecials(RenderLivingEvent.Specials.Pre e) {
        if (e.getEntity() instanceof EntityPlayer) {
            ClimbState s = ClimbState.client((EntityPlayer) e.getEntity());
            if (s != null && s.attached && ClimbPlacement.blend(s, 0.0F) < 0.5) e.setCanceled(true);
        }
    }
}
