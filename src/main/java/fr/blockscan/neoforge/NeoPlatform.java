package fr.blockscan.neoforge;

import java.nio.file.Path;

import fr.blockscan.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;

/** Ce que le cœur du mod demande à NeoForge. */
final class NeoPlatform implements Platform.Hooks {
    @Override
    public Path configDir() { return FMLPaths.CONFIGDIR.get(); }

    @Override
    public String loaderName() { return "NeoForge"; }

    @Override
    public Screen mainMenu(Screen parent) { return NeoMenu.main(parent); }

    @Override
    public Screen blocksMenu(Screen parent) { return NeoMenu.blocks(parent); }

    @Override
    public void chat(Minecraft mc, Component message) { mc.gui.hud.getChat().addClientSystemMessage(message); }
}
