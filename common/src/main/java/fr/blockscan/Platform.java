package fr.blockscan;

import java.nio.file.Path;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Ce que le cœur du mod demande au loader (NeoForge, Fabric, Forge). Chaque adaptateur appelle {@link #set}
 * une fois au démarrage, avant {@link BlockScan#init()}.
 */
public final class Platform {
    private Platform() {}

    /** À implémenter dans chaque adaptateur. */
    public interface Hooks {
        /** Dossier des fichiers de config du jeu. */
        Path configDir();

        /** "NeoForge", "Fabric" ou "Forge" (pour les logs). */
        String loaderName();

        /** Menu principal ; {@code parent} = écran où revenir (null = retour au jeu). */
        Screen mainMenu(Screen parent);

        /** Menu Blocs (accès rapide). */
        Screen blocksMenu(Screen parent);

        /** Message local dans le chat du joueur (jamais envoyé au serveur). */
        void chat(Minecraft mc, Component message);
    }

    private static Hooks hooks;

    public static void set(Hooks h) { hooks = h; }

    public static Path configDir() { return hooks.configDir(); }

    public static String loaderName() { return hooks == null ? "?" : hooks.loaderName(); }

    public static Screen mainMenu(Screen parent) { return hooks.mainMenu(parent); }

    public static Screen blocksMenu(Screen parent) { return hooks.blocksMenu(parent); }

    public static void chat(Minecraft mc, Component message) { hooks.chat(mc, message); }
}
