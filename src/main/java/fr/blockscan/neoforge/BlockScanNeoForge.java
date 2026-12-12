package fr.blockscan.neoforge;

import fr.blockscan.BlockScan;
import fr.blockscan.Platform;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Point d'entrée NeoForge : mod 100 % client (ne se charge pas sur un serveur dédié). */
@Mod(value = BlockScan.MODID, dist = Dist.CLIENT)
public final class BlockScanNeoForge {
    private static ModContainer container;

    public BlockScanNeoForge(ModContainer container) {
        BlockScanNeoForge.container = container;
        Platform.set(new NeoPlatform());
        container.registerConfig(ModConfig.Type.CLIENT, NeoConfig.SPEC);
        NeoBackend.bind(); // les réglages communs lisent / écrivent la config NeoForge (même fichier qu'avant)
        // Menu de réglages : accessible aussi via Mods > BlockScan > Config
        container.registerExtensionPoint(IConfigScreenFactory.class, (c, parent) -> NeoMenu.main(parent));
        BlockScan.init();
    }

    static ModContainer container() { return container; }
}
