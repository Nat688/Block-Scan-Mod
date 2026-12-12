package fr.blockscan.forge;

import fr.blockscan.BlockScan;
import fr.blockscan.JsonBackend;
import fr.blockscan.Keys;
import fr.blockscan.Platform;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

/** Point d'entrée Forge : mod 100 % client. */
@Mod(BlockScan.MODID)
public final class BlockScanForge {
    public BlockScanForge() {
        Platform.set(new ForgePlatform());
        JsonBackend.bind(FMLPaths.CONFIGDIR.get().resolve("blockscan.json")); // réglages
        RegisterKeyMappingsEvent.BUS.addListener(event -> {                   // touches
            for (KeyMapping key : Keys.all()) event.register(key);
        });
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> BlockScan.tick(Minecraft.getInstance())); // un appel par tick
        BlockScan.init();
    }
}
