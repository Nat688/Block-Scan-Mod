package fr.blockscan;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

/** Écoute le chat pour repérer le début et la fin de la tempête arc-en-ciel. */
@EventBusSubscriber(modid = BlockScan.MODID, value = Dist.CLIENT)
final class StormChatEvents {
    private StormChatEvents() {}

    @SubscribeEvent
    static void onChat(ClientChatReceivedEvent event) {
        if (event instanceof ClientChatReceivedEvent.System sys && sys.isOverlay()) return; // pas la barre d'action
        Storm.onChat(event.getMessage().getString());
    }
}
