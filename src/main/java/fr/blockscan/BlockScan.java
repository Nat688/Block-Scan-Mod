package fr.blockscan;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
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
        container.registerExtensionPoint(IConfigScreenFactory.class, (c, parent) -> menu(parent));
        Toggles.init();
        Discord.start();
        Recap.init();
    }

    static ModContainer container() { return container; }

    /** Menu principal BlockScan : sous-menus Blocs / Discord / Notifs, remise à zéro des stats, debug. */
    static ConfigurationScreen menu(Screen parent) {
        return new ConfigurationScreen(container, parent, MainMenuScreen::new);
    }

    /** Raccourci (touche F8) : ouvre directement le sous-menu Blocs. */
    static Screen blocksMenu(Screen parent) {
        for (ModConfig cfg : ModConfigs.getModConfigs(MODID)) {
            if (cfg.getType() == ModConfig.Type.CLIENT) {
                return new GroupScreen(parent, ModConfig.Type.CLIENT, cfg,
                        Component.translatable("blockscan.menu.blocks.title"), Groups.BLOCKS);
            }
        }
        return menu(parent);
    }
}
