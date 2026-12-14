package fr.blockscan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/**
 * Menu Stats > Edit : les TOTAUX de toutes les stats, un champ par nombre (blocs par rareté, par variante, probabilités).
 * Le nombre saisi est appliqué tout de suite (0 ou champ vide = on le retire) ; la sauvegarde dans
 * blockscan-stats.json se fait toute seule dans les 10 secondes.
 */
final class StatsEditScreen extends ConfigurationScreen.ConfigurationSectionScreen {

    StatsEditScreen(Screen parent, ModConfig.Type type, ModConfig modConfig, Component title) {
        super(parent, type, modConfig, title, (context, key, original) -> null); // aucune option de config ici
    }

    @Override
    protected Collection<? extends Element> createSyntheticValues() {
        List<Element> out = new ArrayList<>();
        addRows(out, Recap.StatKind.RARITY, "blockscan.menu.stats.kind.rarity");
        addRows(out, Recap.StatKind.VARIANT, "blockscan.menu.stats.kind.variant");
        addRows(out, Recap.StatKind.PROBS, "blockscan.menu.stats.kind.probs");
        return out;
    }

    private void addRows(List<Element> out, Recap.StatKind kind, String labelKey) {
        for (String key : Recap.statKeys(kind)) out.add(row(kind, labelKey, key));
    }

    private Element row(Recap.StatKind kind, String labelKey, String key) {
        Map<String, Integer> base = Recap.snapshot(kind, key); // historique de ce nom à l'ouverture
        // Minecraft.getInstance().font : le champ "font" de l'écran n'existe pas encore pendant la construction
        EditBox box = new EditBox(Minecraft.getInstance().font, 0, 0, Button.DEFAULT_WIDTH - 1, Button.DEFAULT_HEIGHT - 1,
                Component.literal(key));
        box.setMaxLength(9);
        box.setValue(String.valueOf(Recap.getTotal(kind, key)));
        box.setResponder(s -> {
            // pas de filtre de saisie dans cette version : on n'applique que les chiffres (vide = 0), le reste est ignoré
            if (s.isEmpty()) {
                Recap.setTotal(kind, key, base, 0);
            } else if (s.matches("\\d{1,9}")) {
                Recap.setTotal(kind, key, base, Integer.parseInt(s));
            }
        });
        return new Element(Component.translatable(labelKey).append(Component.literal(" · " + key)),
                Component.translatable("blockscan.menu.stats.value.tooltip"), box, false);
    }
}
