package ru.mrail.railclimbing;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = RailClimbing.MODID, name = "Rail Climbing", version = "1.3.0",
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:immersiverailroading")
public class RailClimbing {
    public static final String MODID = "railclimbing";
    public static final Logger LOG = LogManager.getLogger(MODID);
    public static SimpleNetworkWrapper NET;

    @SidedProxy(clientSide = "ru.mrail.railclimbing.ClientProxy",
            serverSide = "ru.mrail.railclimbing.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        NET = NetworkRegistry.INSTANCE.newSimpleChannel(MODID);
        NET.registerMessage(ClimbMessage.Handler.class, ClimbMessage.class, 0, Side.SERVER);
        NET.registerMessage(StateMessage.Handler.class, StateMessage.class, 1, Side.CLIENT);
        MinecraftForge.EVENT_BUS.register(new ServerEvents());
        proxy.preInit();
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent e) {
        proxy.postInit();
    }
}
