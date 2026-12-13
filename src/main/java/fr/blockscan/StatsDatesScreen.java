package fr.blockscan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/**
 * Menu Stats > Edit : la liste des jours qui ont des stats (le plus récent d'abord).
 * Un clic ouvre le jour (StatsDayScreen) où chaque nombre se corrige à la main, sans tout remettre à zéro.
 */
final class StatsDatesScreen extends ConfigurationScreen.ConfigurationSectionScreen {
    private final ModConfig.Type type;
    private final ModConfig modConfig;

    StatsDatesScreen(Screen parent, ModConfig.Type type, ModConfig modConfig, Component title) {
        super(parent, type, modConfig, title, (context, key, original) -> null); // aucune option de config ici
        this.type = type;
        this.modConfig = modConfig;
    }

    @Override
    protected Collection<? extends Element> createSyntheticValues() {
        List<Element> out = new ArrayList<>();
        for (String date : Recap.statDates()) out.add(dateRow(date));
        return out;
    }

    private Element dateRow(String date) {
        // type et modConfig sont lus au clic (après la construction de l'écran)
        Button open = Button.builder(Component.translatable("blockscan.menu.stats.edit.open"), b ->
                minecraft.gui.setScreen(StatsDayScreen.open(this, type, modConfig, date)))
                .width(Button.DEFAULT_WIDTH).build();
        return new Element(Component.literal(date + "  (" + Recap.dayTotal(date) + ")"),
                Component.translatable("blockscan.menu.stats.date.tooltip"), open, false);
    }
}
