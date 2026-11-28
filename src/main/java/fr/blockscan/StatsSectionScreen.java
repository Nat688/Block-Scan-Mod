package fr.blockscan;

import java.util.Collection;
import java.util.List;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/** Page de réglages de BlockScan : les options habituelles, plus un bouton pour remettre les stats de blocs à zéro. */
final class StatsSectionScreen extends ConfigurationScreen.ConfigurationSectionScreen {

    StatsSectionScreen(Screen parent, ModConfig.Type type, ModConfig modConfig, Component title) {
        super(parent, type, modConfig, title);
    }

    /** Ajoute une ligne à la fin de la liste : "Statistiques des blocs  [Réinitialiser]". */
    @Override
    protected Collection<? extends Element> createSyntheticValues() {
        Button reset = Button.builder(Component.translatable("blockscan.configuration.resetStats.button"), b -> askReset())
                .width(Button.DEFAULT_WIDTH).build();
        return List.of(new Element(Component.translatable("blockscan.configuration.resetStats"),
                Component.translatable("blockscan.configuration.resetStats.tooltip"), reset, false));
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
