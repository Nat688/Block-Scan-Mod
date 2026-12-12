package fr.blockscan.neoforge;


import java.util.List;
import java.util.Set;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.ListValueSpec;

/**
 * Un sous-menu (Blocs, Discord ou Notifs) : n'affiche que les options de son groupe.
 * Pour blacklist, whitelist et blocs support, l'éditeur de liste a un petit bouton ON / OFF par ligne.
 */
final class GroupScreen extends ConfigurationScreen.ConfigurationSectionScreen {

    GroupScreen(Screen parent, ModConfig.Type type, ModConfig modConfig, Component title, Set<String> keys) {
        super(parent, type, modConfig, title, (context, key, original) -> keys.contains(key) ? original : null);
    }

    /** Pour nos trois listes, le bouton ouvre notre éditeur (avec ON / OFF par ligne) au lieu de l'éditeur standard. */
    @Override
    protected <T> Element createList(final String key, final ListValueSpec spec, final ModConfigSpec.ConfigValue<List<T>> list) {
        Element base = super.createList(key, spec, list);
        String toggleList = switch (key) {
            case "whitelist" -> "whitelist";
            case "supportBlocks" -> "support";
            case "supportBlacklist" -> "supportBlacklist";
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
}
