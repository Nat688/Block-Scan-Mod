package fr.blockscan.neoforge;

import fr.blockscan.BlockScan;
import fr.blockscan.Groups;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/** Menus de réglages de la version NeoForge (basés sur l'écran de config de NeoForge). */
final class NeoMenu {
    private NeoMenu() {}

    /** Menu principal : sous-menus Blocs / Discord / Notifs, remise à zéro des stats, debug. */
    static ConfigurationScreen main(Screen parent) {
        return new ConfigurationScreen(BlockScanNeoForge.container(), parent, MainMenuScreen::new);
    }

    /** Raccourci (touche F8) : ouvre directement le sous-menu Blocs. */
    static Screen blocks(Screen parent) {
        for (ModConfig cfg : ModConfigs.getModConfigs(BlockScan.MODID)) {
            if (cfg.getType() == ModConfig.Type.CLIENT) {
                return new GroupScreen(parent, ModConfig.Type.CLIENT, cfg,
                        Component.translatable("blockscan.menu.blocks.title"), Groups.BLOCKS);
            }
        }
        return main(parent);
    }
}
