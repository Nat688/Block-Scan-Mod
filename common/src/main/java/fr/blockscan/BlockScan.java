package fr.blockscan;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.client.Minecraft;

/** Point d'entrée du cœur du mod, appelé par l'adaptateur de chaque loader. */
public final class BlockScan {
    public static final String MODID = "blockscan";
    public static final Logger LOGGER = LogUtils.getLogger();

    private BlockScan() {}

    /** À appeler une fois au démarrage, après Platform.set(...) et le branchement des réglages. */
    public static void init() {
        Toggles.init();
        Discord.start();
        Recap.init();
        LOGGER.info("[BlockScan] démarré sur {}", Platform.loaderName());
    }

    /** À appeler à chaque tick client. */
    public static void tick(Minecraft mc) {
        Keys.poll(mc);
        Scanner.scan(mc);
    }
}
