package fr.blockscan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/**
 * Menu principal de BlockScan : trois sous-menus (Blocs, Discord, Notifs), l'édition des nombres des stats,
 * le bouton de remise à zéro des stats et le bouton Debug. Aucune option n'est affichée ici : elles sont toutes dans les sous-menus.
 */
final class MainMenuScreen extends ConfigurationScreen.ConfigurationSectionScreen {
    private final ModConfig.Type type;
    private final ModConfig modConfig;

    MainMenuScreen(Screen parent, ModConfig.Type type, ModConfig modConfig, Component title) {
        super(parent, type, modConfig, title, (context, key, original) -> null); // on masque toutes les options ici
        this.type = type;
        this.modConfig = modConfig;
    }

    @Override
    protected Collection<? extends Element> createSyntheticValues() {
        List<Element> out = new ArrayList<>();
        out.add(submenu("blocks", Groups.BLOCKS));
        out.add(submenu("discord", Groups.DISCORD));
        out.add(submenu("notifs", Groups.NOTIFS));
        out.add(statsEdit());
        out.add(statsReset());
        out.add(debugToggle());
        return out;
    }

    private Element submenu(String id, Set<String> keys) {
        Button open = Button.builder(Component.translatable("blockscan.menu.open"), b ->
                minecraft.gui.setScreen(new GroupScreen(this, type, modConfig,
                        Component.translatable("blockscan.menu." + id + ".title"), keys)))
                .width(Button.DEFAULT_WIDTH).build();
        return new Element(Component.translatable("blockscan.menu." + id),
                Component.translatable("blockscan.menu." + id + ".tooltip"), open, false);
    }

    private Element statsEdit() {
        Button edit = Button.builder(Component.translatable("blockscan.menu.stats.edit.button"), b ->
                minecraft.gui.setScreen(new StatsDatesScreen(this, type, modConfig, Component.translatable("blockscan.menu.stats.title"))))
                .width(Button.DEFAULT_WIDTH).build();
        return new Element(Component.translatable("blockscan.menu.stats.edit"),
                Component.translatable("blockscan.menu.stats.edit.tooltip"), edit, false);
    }

    private Element statsReset() {
        Button reset = Button.builder(Component.translatable("blockscan.configuration.resetStats.button"), b -> askReset())
                .width(Button.DEFAULT_WIDTH).build();
        return new Element(Component.translatable("blockscan.configuration.resetStats"),
                Component.translatable("blockscan.configuration.resetStats.tooltip"), reset, false);
    }

    private Element debugToggle() {
        Button debug = Button.builder(onOff(Config.DEBUG_DUMP.getAsBoolean()), btn -> {
            boolean now = !Config.DEBUG_DUMP.getAsBoolean();
            Config.DEBUG_DUMP.set(now);
            Config.DEBUG_DUMP.save();
            btn.setMessage(onOff(now));
        }).width(Button.DEFAULT_WIDTH).build();
        return new Element(Component.translatable("blockscan.menu.debug"),
                Component.translatable("blockscan.menu.debug.tooltip"), debug, false);
    }

    private static Component onOff(boolean on) {
        return Component.translatable(on ? "blockscan.toggle.on" : "blockscan.toggle.off")
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    /** Demande confirmation avant d'effacer : l'action est définitive. */
    private void askReset() {
        minecraft.gui.setScreen(new ConfirmScreen(yes -> {
            if (yes) Recap.resetStats();
            minecraft.gui.setScreen(this);
        }, Component.translatable("blockscan.configuration.resetStats.confirm.title"),
                Component.translatable("blockscan.configuration.resetStats.confirm.message"),
                CommonComponents.GUI_YES, CommonComponents.GUI_NO));
    }
}
