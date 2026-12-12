package fr.blockscan;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Message local dans le chat du joueur (jamais envoyé au serveur). */
final class Chat {
    private Chat() {}

    static void send(Minecraft mc, Component message) {
        Platform.chat(mc, message);
    }
}
