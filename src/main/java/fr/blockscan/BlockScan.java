package fr.blockscan;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

// Mod 100 % client : ne se charge pas sur un serveur dédié.
@Mod(value = BlockScan.MODID, dist = Dist.CLIENT)
public class BlockScan {
    public static final String MODID = "blockscan";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static ModContainer container;

    public BlockScan(ModContainer container) {
        BlockScan.container = container;
        container.registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
        // Menu de réglages : accessible aussi via Mods > BlockScan > Config
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        Discord.start();
        Recap.init();
    }

    static ModContainer container() { return container; }
}
