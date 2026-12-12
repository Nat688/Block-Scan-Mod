package fr.blockscan.neoforge;

import fr.blockscan.BlockScan;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Transmet chaque tick client au cœur du mod. */
@EventBusSubscriber(modid = BlockScan.MODID, value = Dist.CLIENT)
final class NeoTickEvents {
    private NeoTickEvents() {}

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        BlockScan.tick(Minecraft.getInstance());
    }
}
