package fr.blockscan.neoforge;

import fr.blockscan.MoneyMode;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Version NeoForge de MoneyMode : sert à afficher le bouton en couleur dans le menu NeoForge. */
public enum NeoMoneyMode implements TranslatableEnum {
    BASIC(MoneyMode.BASIC, ChatFormatting.GREEN),
    NO_PING(MoneyMode.NO_PING, ChatFormatting.YELLOW),
    NO_MESSAGE(MoneyMode.NO_MESSAGE, ChatFormatting.RED);

    private final MoneyMode mode;
    private final ChatFormatting color;

    NeoMoneyMode(MoneyMode mode, ChatFormatting color) {
        this.mode = mode;
        this.color = color;
    }

    @Override
    public Component getTranslatedName() {
        return Component.translatable(mode.translationKey).withStyle(color);
    }
}
