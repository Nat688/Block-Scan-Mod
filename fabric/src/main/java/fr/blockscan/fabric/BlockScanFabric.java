package fr.blockscan.fabric;

import fr.blockscan.BlockScan;
import fr.blockscan.JsonBackend;
import fr.blockscan.Keys;
import fr.blockscan.Platform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;

/** Point d'entrée Fabric : mod 100 % client. */
public final class BlockScanFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Platform.set(new FabricPlatform());
        JsonBackend.bind(FabricLoader.getInstance().getConfigDir().resolve("blockscan.json")); // réglages
        for (KeyMapping key : Keys.all()) KeyMappingHelper.registerKeyMapping(key);            // touches
        ClientTickEvents.END_CLIENT_TICK.register(BlockScan::tick);                            // un appel par tick
        BlockScan.init();
    }
}
