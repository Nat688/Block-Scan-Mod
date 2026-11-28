package fr.blockscan;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.util.Lazy;

/** Touche pour ouvrir le menu BlockScan. Modifiable dans Options > Contrôles > BlockScan. */
@EventBusSubscriber(modid = BlockScan.MODID, value = Dist.CLIENT)
public final class Keys {
    private Keys() {}

    private static final int KEY_B = 66; // code de la touche B (GLFW_KEY_B)
    private static final int KEY_F9 = 298; // code de la touche F9 (GLFW_KEY_F9)

    static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(BlockScan.MODID, "main"));

    // Créée au moment de l'enregistrement, comme le recommande la doc NeoForge
    static final Lazy<KeyMapping> OPEN_MENU =
            Lazy.of(() -> new KeyMapping("key.blockscan.open_menu", KEY_B, CATEGORY));

    /** Active / désactive l'alerte sur le nombre de joueurs. Modifiable dans Options > Contrôles > BlockScan. */
    static final Lazy<KeyMapping> TOGGLE_PLAYERS =
            Lazy.of(() -> new KeyMapping("key.blockscan.toggle_players", KEY_F9, CATEGORY));

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(OPEN_MENU.get());
        event.register(TOGGLE_PLAYERS.get());
    }
}
