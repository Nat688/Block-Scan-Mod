package fr.blockscan;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

// Mod 100 % client : ne se charge pas sur un serveur dédié.
@Mod(value = BlockScan.MODID, dist = Dist.CLIENT)
public class BlockScan {
    public static final String MODID = "blockscan";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BlockScan(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
        Discord.start();
        Recap.init();
    }
}
