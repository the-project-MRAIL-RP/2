package ru.mrail.railclimbing;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.ClientRegistry;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class ClientProxy extends CommonProxy {
    @Override
    public void preInit() {
        ClientRegistry.registerKeyBinding(ClientEvents.FLIP);
        ClientRegistry.registerKeyBinding(ClientEvents.GRIP_MAIN);
        ClientRegistry.registerKeyBinding(ClientEvents.GRIP_OFF);
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
        MinecraftForge.EVENT_BUS.register(new ClientRender());
    }

    @Override
    public void postInit() {
        ClientRender.installModels();
    }

    @Override
    public void onState(final StateMessage m) {
        Minecraft.getMinecraft().addScheduledTask(new Runnable() {
            @Override
            public void run() {
                ClientEvents.apply(m);
            }
        });
    }
}
