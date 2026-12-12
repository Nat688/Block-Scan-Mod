package fr.blockscan.fabric;

import java.nio.file.Path;

import fr.blockscan.Platform;
import fr.blockscan.SharedMenu;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Ce que le cœur du mod demande à Fabric. */
final class FabricPlatform implements Platform.Hooks {
    @Override
    public Path configDir() { return FabricLoader.getInstance().getConfigDir(); }

    @Override
    public String loaderName() { return "Fabric"; }

    @Override
    public Screen mainMenu(Screen parent) { return SharedMenu.main(parent); }

    @Override
    public Screen blocksMenu(Screen parent) { return SharedMenu.blocks(parent); }

    @Override
    public void chat(Minecraft mc, Component message) {
        if (mc.player != null) mc.player.displayClientMessage(message, false);
    }
}
