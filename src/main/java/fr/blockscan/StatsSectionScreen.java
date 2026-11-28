package fr.blockscan;

import java.util.Collection;
import java.util.List;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.ListValueSpec;

/**
 * Page de réglages de BlockScan : les options habituelles, un bouton pour remettre les stats à zéro,
 * et des listes (whitelist, supports, blacklist) dont chaque ligne a un bouton ON / OFF.
 */
final class StatsSectionScreen extends ConfigurationScreen.ConfigurationSectionScreen {

    StatsSectionScreen(Screen parent, ModConfig.Type type, ModConfig modConfig, Component title) {
        super(parent, type, modConfig, title);
    }

    @Override
    protected Collection<? extends Element> createSyntheticValues() {
        Button reset = Button.builder(Component.translatable("blockscan.configuration.resetStats.button"), b -> askReset())
                .width(Button.DEFAULT_WIDTH).build();
        return List.of(new Element(Component.translatable("blockscan.configuration.resetStats"),
                Component.translatable("blockscan.configuration.resetStats.tooltip"), reset, false));
    }

    /** Pour nos trois listes, le bouton ouvre notre éditeur (avec ON / OFF par ligne) au lieu de l'éditeur standard. */
    @Override
    protected <T> Element createList(final String key, final ListValueSpec spec, final ModConfigSpec.ConfigValue<List<T>> list) {
        Element base = super.createList(key, spec, list);
        String toggleList = switch (key) {
            case "whitelist" -> "whitelist";
            case "supportWhitelist" -> "support";
            case "blacklist" -> "blacklist";
            default -> null;
        };
        if (toggleList == null || base == null || !(base.widget() instanceof Button baseButton)) return base;

        @SuppressWarnings("unchecked")
        ModConfigSpec.ConfigValue<List<String>> strings = (ModConfigSpec.ConfigValue<List<String>>) (ModConfigSpec.ConfigValue<?>) list;
        Button open = Button.builder(baseButton.getMessage(), b ->
                minecraft.gui.setScreen(ToggleListScreen.open(Context.list(context, this), key,
                        Component.translatable("blockscan.configuration." + key), spec, strings, toggleList))).build();
        if (base.tooltip() != null) open.setTooltip(Tooltip.create(base.tooltip()));
        return new Element(base.name(), base.tooltip(), open, false);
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
