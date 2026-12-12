package fr.blockscan;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Menu de réglages commun à tous les loaders qui n'ont pas d'écran de config intégré (Fabric, Forge) :
 * un menu principal, trois sous-menus (Blocs, Discord, Notifs) et un éditeur de liste, avec de simples écrans Minecraft.
 */
public final class SharedMenu {
    private SharedMenu() {}

    /** Menu principal ; parent = écran où revenir (null = retour au jeu). */
    public static Screen main(Screen parent) { return new SharedMainScreen(parent); }

    /** Sous-menu Blocs (accès rapide). */
    public static Screen blocks(Screen parent) {
        return new SharedGroupScreen(parent, Component.translatable("blockscan.menu.blocks.title"), Groups.BLOCKS);
    }

    static Component onOff(boolean on) {
        return Component.translatable(on ? "blockscan.toggle.on" : "blockscan.toggle.off")
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    /** Libellé d'un choix : les modes d'argent sont colorés (vert / jaune / rouge). */
    static Component enumLabel(Enum<?> value) {
        if (value instanceof MoneyMode m) {
            ChatFormatting color = switch (m) {
                case BASIC -> ChatFormatting.GREEN;
                case NO_PING -> ChatFormatting.YELLOW;
                case NO_MESSAGE -> ChatFormatting.RED;
            };
            return Component.translatable(m.translationKey).withStyle(color);
        }
        return Component.literal(value.name());
    }

    static Component label(Opt<?> o) { return Component.translatable("blockscan.configuration." + o.key); }

    static Component tooltip(Opt<?> o) { return Component.translatable("blockscan.configuration." + o.key + ".tooltip"); }
}
