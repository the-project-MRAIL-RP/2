package ru.mrail.railclimbing;

import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Config(modid = RailClimbing.MODID, name = "railclimbing")
public class ClimbConfig {
    @Config.Comment("Client: start a grip only while sneaking (the grip keys A / D otherwise grab "
            + "whenever you aim at a train and the hand is empty).")
    public static boolean requireSneakToGrab = false;

    @Config.Comment("Server: max horizontal distance (blocks) from the car to start a grip.")
    @Config.RangeDouble(min = 1.0, max = 8.0)
    public static double reach = 3.5;

    @Config.Comment("Server: crawl speed in blocks per tick.")
    @Config.RangeDouble(min = 0.01, max = 0.3)
    public static double moveSpeed = 0.06;

    @Config.Comment("Print why a grip was not made (chat + log). Turn off once everything works.")
    public static boolean debug = true;

    @Mod.EventBusSubscriber(modid = RailClimbing.MODID)
    public static class Sync {
        @SubscribeEvent
        public static void onChanged(ConfigChangedEvent.OnConfigChangedEvent e) {
            if (RailClimbing.MODID.equals(e.getModID())) {
                ConfigManager.sync(RailClimbing.MODID, Config.Type.INSTANCE);
            }
        }
    }
}
