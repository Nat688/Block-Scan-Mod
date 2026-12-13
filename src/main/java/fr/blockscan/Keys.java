package fr.blockscan;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.util.Lazy;

/**
 * Touches du mod. Toutes modifiables dans Options > Contrôles > BlockScan.
 *
 * Les codes de touches viennent des constantes du jeu (InputConstants.KEY_*) : Minecraft 26.3 n'utilise plus GLFW,
 * et un numéro de touche "à la main" peut être invalide et faire planter le jeu (IndexOutOfBounds dans KeyMapping.setAll).
 * Les identifiants "key.blockscan.*" ont été renommés pour ne pas reprendre d'anciens réglages invalides de options.txt.
 */
@EventBusSubscriber(modid = BlockScan.MODID, value = Dist.CLIENT)
public final class Keys {
    private Keys() {}

    static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(BlockScan.MODID, "main"));

    // Créées au moment de l'enregistrement, comme le recommande la doc NeoForge
    /** B : menu principal. */
    static final Lazy<KeyMapping> OPEN_MENU =
            Lazy.of(() -> new KeyMapping("key.blockscan.menu", InputConstants.KEY_B, CATEGORY));

    /** F8 : accès rapide au sous-menu Blocs. */
    static final Lazy<KeyMapping> OPEN_BLOCKS =
            Lazy.of(() -> new KeyMapping("key.blockscan.blocks", InputConstants.KEY_F8, CATEGORY));

    /** F9 : lit l'objectif sur l'hologramme derrière toi et met l'objectif joueurs à jour tout de suite. */
    static final Lazy<KeyMapping> SYNC_GOAL =
            Lazy.of(() -> new KeyMapping("key.blockscan.goal", InputConstants.KEY_F9, CATEGORY));

    /** F7 : active / désactive l'objectif joueurs automatique. */
    static final Lazy<KeyMapping> TOGGLE_AUTO =
            Lazy.of(() -> new KeyMapping("key.blockscan.auto", InputConstants.KEY_F7, CATEGORY));

    /** F6 : active / désactive l'alerte joueurs. */
    static final Lazy<KeyMapping> TOGGLE_PLAYERS =
            Lazy.of(() -> new KeyMapping("key.blockscan.alert", InputConstants.KEY_F6, CATEGORY));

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
