package fr.blockscan;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.util.Lazy;

/** Touches du mod. Toutes modifiables dans Options > Contrôles > BlockScan. */
@EventBusSubscriber(modid = BlockScan.MODID, value = Dist.CLIENT)
public final class Keys {
    private Keys() {}

    private static final int KEY_B = 66;     // code de la touche B (GLFW_KEY_B)
    private static final int KEY_F8 = 297;   // code de la touche F8 (GLFW_KEY_F8)
    private static final int KEY_F9 = 298;   // code de la touche F9 (GLFW_KEY_F9)
    private static final int KEY_F6 = 295;   // code de la touche F6 (GLFW_KEY_F6)
    private static final int KEY_F7 = 296;   // code de la touche F7 (GLFW_KEY_F7)

    static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(BlockScan.MODID, "main"));

    // Créées au moment de l'enregistrement, comme le recommande la doc NeoForge
    static final Lazy<KeyMapping> OPEN_MENU =
            Lazy.of(() -> new KeyMapping("key.blockscan.open_menu", KEY_B, CATEGORY));

    /** F8 : accès rapide au sous-menu Blocs (B ouvre le menu principal). */
    static final Lazy<KeyMapping> OPEN_BLOCKS =
            Lazy.of(() -> new KeyMapping("key.blockscan.open_blocks", KEY_F8, CATEGORY));

    /** F9 : lit l'objectif sur l'hologramme derrière toi et met le seuil joueurs à jour tout de suite. */
    static final Lazy<KeyMapping> SYNC_GOAL =
            Lazy.of(() -> new KeyMapping("key.blockscan.sync_goal", KEY_F9, CATEGORY));

    /** F7 : active / désactive l'objectif joueurs automatique. */
    static final Lazy<KeyMapping> TOGGLE_AUTO =
            Lazy.of(() -> new KeyMapping("key.blockscan.toggle_auto", KEY_F7, CATEGORY));

    /** F6 : active / désactive l'alerte joueurs. */
    static final Lazy<KeyMapping> TOGGLE_PLAYERS =
            Lazy.of(() -> new KeyMapping("key.blockscan.toggle_players", KEY_F6, CATEGORY));

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(OPEN_MENU.get());
        event.register(OPEN_BLOCKS.get());
        event.register(SYNC_GOAL.get());
        event.register(TOGGLE_AUTO.get());
        event.register(TOGGLE_PLAYERS.get());
    }
}
