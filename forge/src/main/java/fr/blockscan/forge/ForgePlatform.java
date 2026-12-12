package fr.blockscan.forge;

import java.nio.file.Path;

import fr.blockscan.Platform;
import fr.blockscan.SharedMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;

/** Ce que le cœur du mod demande à Forge. */
final class ForgePlatform implements Platform.Hooks {
    @Override
    public Path configDir() { return FMLPaths.CONFIGDIR.get(); }

    @Override
    public String loaderName() { return "Forge"; }

    @Override
    public Screen mainMenu(Screen parent) { return SharedMenu.main(parent); }

    @Override
    public Screen blocksMenu(Screen parent) { return SharedMenu.blocks(parent); }

    @Override
    public void chat(Minecraft mc, Component message) {
        if (mc.player != null) mc.player.displayClientMessage(message, false);
    }
}
