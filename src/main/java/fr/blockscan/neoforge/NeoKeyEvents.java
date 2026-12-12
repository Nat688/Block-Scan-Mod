package fr.blockscan.neoforge;

import fr.blockscan.BlockScan;
import fr.blockscan.Keys;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/** Enregistre les touches du mod auprès de NeoForge. */
@EventBusSubscriber(modid = BlockScan.MODID, value = Dist.CLIENT)
final class NeoKeyEvents {
    private NeoKeyEvents() {}

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(Keys.CATEGORY);
        for (KeyMapping key : Keys.all()) event.register(key);
    }
}
