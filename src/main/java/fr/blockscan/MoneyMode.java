package fr.blockscan;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Que faire d'un bloc selon la règle d'argent : message normal, message sans ping (jaune) ou aucun message. */
public enum MoneyMode implements TranslatableEnum {
    BASIC("blockscan.mode.basic", ChatFormatting.GREEN),
    NO_PING("blockscan.mode.no_ping", ChatFormatting.YELLOW),
    NO_MESSAGE("blockscan.mode.no_message", ChatFormatting.RED);

    private final String key;
    private final ChatFormatting color;

    MoneyMode(String key, ChatFormatting color) {
        this.key = key;
        this.color = color;
    }

    /** Nom affiché sur le bouton du menu, dans sa couleur. */
    @Override
    public Component getTranslatedName() {
        return Component.translatable(key).withStyle(color);
    }
}
