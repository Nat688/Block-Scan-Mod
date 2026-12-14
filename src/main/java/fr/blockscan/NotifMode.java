package fr.blockscan;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Notification Discord d'un événement (Rainbow Storm, Godly, Secret) : avec ping, sans ping, ou rien. */
public enum NotifMode implements TranslatableEnum {
    ON("blockscan.mode.on", ChatFormatting.GREEN),
    NO_PING("blockscan.mode.no_ping", ChatFormatting.YELLOW),
    OFF("blockscan.mode.off", ChatFormatting.RED);

    private final String key;
    private final ChatFormatting color;

    NotifMode(String key, ChatFormatting color) {
        this.key = key;
        this.color = color;
    }

    /** Nom affiché sur le bouton du menu, dans sa couleur. */
    @Override
    public Component getTranslatedName() {
        return Component.translatable(key).withStyle(color);
    }
}
