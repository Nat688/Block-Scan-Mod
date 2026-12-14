package fr.blockscan;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

/** Écoute le chat : début / fin de la tempête arc-en-ciel, et annonces de blocs (Godly...). */
@EventBusSubscriber(modid = BlockScan.MODID, value = Dist.CLIENT)
final class ChatEvents {
    private ChatEvents() {}

    @SubscribeEvent
    static void onChat(ClientChatReceivedEvent event) {
        if (event instanceof ClientChatReceivedEvent.System sys && sys.isOverlay()) return; // pas la barre d'action
        boolean system = event instanceof ClientChatReceivedEvent.System; // message du serveur, pas d'un joueur
        String text = event.getMessage().getString();
        Storm.onChat(text, system);
        if (system) ChatBlocks.onServerMessage(text);
    }
}
