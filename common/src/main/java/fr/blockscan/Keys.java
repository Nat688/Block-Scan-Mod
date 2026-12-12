package fr.blockscan;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Touches du mod (Options > Contrôles > BlockScan, toutes modifiables). Les codes viennent des constantes du jeu
 * (InputConstants.KEY_*) : Minecraft 26.3 n'utilise plus GLFW. Chaque loader enregistre la liste {@link #all()}
 * avec sa propre méthode, puis le cœur lit les appuis dans {@link #poll}.
 */
public final class Keys {
    private Keys() {}

    public static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(BlockScan.MODID, "main"));

    private static KeyMapping openMenu, openBlocks, syncGoal, toggleAuto, togglePlayers;
    private static List<KeyMapping> all;

    /** Les touches, créées au premier appel (au moment de l'enregistrement par le loader). */
    public static synchronized List<KeyMapping> all() {
        if (all == null) {
            openMenu = new KeyMapping("key.blockscan.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, CATEGORY);          // menu principal
            openBlocks = new KeyMapping("key.blockscan.blocks", InputConstants.Type.KEYBOARD, InputConstants.KEY_F8, CATEGORY);     // menu Blocs
            syncGoal = new KeyMapping("key.blockscan.goal", InputConstants.Type.KEYBOARD, InputConstants.KEY_F9, CATEGORY);         // lire l'objectif joueurs
            toggleAuto = new KeyMapping("key.blockscan.auto", InputConstants.Type.KEYBOARD, InputConstants.KEY_F7, CATEGORY);       // objectif auto ON/OFF
            togglePlayers = new KeyMapping("key.blockscan.alert", InputConstants.Type.KEYBOARD, InputConstants.KEY_F6, CATEGORY);   // alerte joueurs ON/OFF
            all = List.of(openMenu, openBlocks, syncGoal, toggleAuto, togglePlayers);
        }
        return all;
    }

    /** Lit les appuis (à chaque tick). Les touches ne sont pas transmises au jeu quand un écran est ouvert. */
    public static void poll(Minecraft mc) {
        if (all == null) return; // pas encore enregistrées
        while (openBlocks.consumeClick()) mc.gui.setScreen(Platform.blocksMenu(null));
        while (openMenu.consumeClick()) mc.gui.setScreen(Platform.mainMenu(null));
        while (togglePlayers.consumeClick()) Players.toggle(mc);
        while (syncGoal.consumeClick()) Players.syncGoalNow(mc);
        while (toggleAuto.consumeClick()) Players.toggleAuto(mc);
    }
}
