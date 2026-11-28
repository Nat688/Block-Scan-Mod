package fr.blockscan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/**
 * Page de réglages de BlockScan : les options habituelles, plus en bas
 * un bouton ON / OFF par entrée des whitelists et un bouton pour remettre les stats à zéro.
 */
final class StatsSectionScreen extends ConfigurationScreen.ConfigurationSectionScreen {

    StatsSectionScreen(Screen parent, ModConfig.Type type, ModConfig modConfig, Component title) {
        super(parent, type, modConfig, title);
    }

    @Override
    protected Collection<? extends Element> createSyntheticValues() {
        List<Element> out = new ArrayList<>();
        addToggles(out, "whitelist", Config.WHITELIST.get(), "blockscan.configuration.toggle.whitelist");
        addToggles(out, "support", Config.SUPPORT_WHITELIST.get(), "blockscan.configuration.toggle.support");

        Button reset = Button.builder(Component.translatable("blockscan.configuration.resetStats.button"), b -> askReset())
                .width(Button.DEFAULT_WIDTH).build();
        out.add(new Element(Component.translatable("blockscan.configuration.resetStats"),
                Component.translatable("blockscan.configuration.resetStats.tooltip"), reset, false));
        return out;
    }

    /** Une ligne par entrée : "Whitelist : black_wool   [ON]". Un clic active / désactive sans supprimer l'entrée. */
    private void addToggles(List<Element> out, String list, List<? extends String> entries, String labelKey) {
        for (String raw : entries) {
            String entry = raw.trim();
            if (entry.isEmpty()) continue;
            Button b = Button.builder(stateLabel(list, entry), btn -> {
                Toggles.toggle(list, entry);
                btn.setMessage(stateLabel(list, entry));
            }).width(Button.DEFAULT_WIDTH).build();
            out.add(new Element(Component.translatable(labelKey, entry),
                    Component.translatable("blockscan.configuration.toggle.tooltip"), b, false));
        }
    }

    private static Component stateLabel(String list, String entry) {
        boolean off = Toggles.isDisabled(list, entry);
        return Component.translatable(off ? "blockscan.toggle.off" : "blockscan.toggle.on")
                .withStyle(off ? ChatFormatting.RED : ChatFormatting.GREEN);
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
