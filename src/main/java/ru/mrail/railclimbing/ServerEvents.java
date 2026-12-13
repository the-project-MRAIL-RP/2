package ru.mrail.railclimbing;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

public class ServerEvents {
    @SubscribeEvent
    public void onTick(TickEvent.PlayerTickEvent e) {
        if (e.side == Side.SERVER && e.phase == TickEvent.Phase.END && e.player instanceof EntityPlayerMP) {
            ClimbService.tick((EntityPlayerMP) e.player);
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.player instanceof EntityPlayerMP) {
            EntityPlayerMP p = (EntityPlayerMP) e.player;
            ClimbState s = ClimbState.SERVER.remove(p.getUniqueID());
            if (s != null && s.attached) {
                s.attached = false;
                RailClimbing.NET.sendToAllTracking(StateMessage.of(p.getEntityId(), s), p);
            }
        }
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.player instanceof EntityPlayerMP) ClimbService.detach((EntityPlayerMP) e.player, ClimbService.DETACH_SILENT);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.player instanceof EntityPlayerMP) ClimbService.detach((EntityPlayerMP) e.player, ClimbService.DETACH_SILENT);
    }

    /** A player that starts tracking a climber must learn the climber's state. */
    @SubscribeEvent
    public void onTrack(net.minecraftforge.event.entity.player.PlayerEvent.StartTracking e) {
        if (e.getEntityPlayer() instanceof EntityPlayerMP && e.getTarget() instanceof EntityPlayer) {
            EntityPlayer target = (EntityPlayer) e.getTarget();
            ClimbState s = ClimbState.server(target);
            if (s != null && s.attached) {
                RailClimbing.NET.sendTo(StateMessage.of(target.getEntityId(), s), (EntityPlayerMP) e.getEntityPlayer());
            }
        }
    }
}
