package com.codex.gtmadvancedterminal;

import com.codex.gtmadvancedterminal.data.TerminalMetaItem;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

@Mod(modid = GTMAdvancedTerminalMod.MODID, name = "GTM Advanced Terminal: GTQT", version = "1.1.0-gtqt-test2",
     acceptedMinecraftVersions = "[1.12.2]", dependencies = "required-after:gregtech;required-after:gtqtcore;required-after:appliedenergistics2")
public class GTMAdvancedTerminalMod {
    public static final String MODID = "gtmadvancedterminal";
    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(MODID);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        TerminalMetaItem.init();
        CHANNEL.registerMessage(new Settings.Handler(), Settings.class, 0, Side.SERVER);
        if (event.getSide().isClient()) Projection.register();
    }
}
