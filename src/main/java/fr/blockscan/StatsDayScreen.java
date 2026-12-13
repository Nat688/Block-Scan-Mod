package fr.blockscan;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;

/**
 * Les nombres d'un jour, un champ par ligne : blocs par rareté, par variante, et pour les probabilités.
 * Le nombre saisi est appliqué tout de suite (0 ou champ vide = on retire l'entrée) ; la sauvegarde dans
 * blockscan-stats.json se fait toute seule dans les 10 secondes.
 */
final class StatsDayScreen extends ConfigurationScreen.ConfigurationSectionScreen {
    /**
     * Le parent peut construire la liste avant que le champ "date" soit rempli : on passe donc aussi la date par ce champ
     * statique, posé juste avant "new". (Lu seulement si "date" est encore null.)
     */
    private static String pendingDate = "";
    private final String date;

    static StatsDayScreen open(Screen parent, ModConfig.Type type, ModConfig modConfig, String date) {
        pendingDate = date;
        return new StatsDayScreen(parent, type, modConfig, date);
    }

    private StatsDayScreen(Screen parent, ModConfig.Type type, ModConfig modConfig, String date) {
        super(parent, type, modConfig, Component.translatable("blockscan.menu.stats.day.title", date),
                (context, key, original) -> null); // aucune option de config ici
        this.date = date;
    }

    @Override
    protected Collection<? extends Element> createSyntheticValues() {
        String d = date != null ? date : pendingDate;
        List<Element> out = new ArrayList<>();
        addRows(out, d, Recap.StatKind.RARITY, "blockscan.menu.stats.kind.rarity");
        addRows(out, d, Recap.StatKind.VARIANT, "blockscan.menu.stats.kind.variant");
        addRows(out, d, Recap.StatKind.PROBS, "blockscan.menu.stats.kind.probs");
        return out;
    }

    private void addRows(List<Element> out, String d, Recap.StatKind kind, String labelKey) {
        for (String key : Recap.statKeys(kind)) out.add(row(d, kind, labelKey, key));
    }

    private Element row(String d, Recap.StatKind kind, String labelKey, String key) {
        // Minecraft.getInstance().font : le champ "font" de l'écran n'existe pas encore pendant la construction
        EditBox box = new EditBox(Minecraft.getInstance().font, 0, 0, Button.DEFAULT_WIDTH - 1, Button.DEFAULT_HEIGHT - 1,
                Component.literal(key));
        box.setMaxLength(9);
        box.setValue(String.valueOf(Recap.getCount(kind, d, key)));
        box.setResponder(s -> {
            // pas de filtre de saisie dans cette version : on n'applique que les chiffres (vide = 0), le reste est ignoré
            if (s.isEmpty()) {
                Recap.setCount(kind, d, key, 0);
            } else if (s.matches("\\d{1,9}")) {
                Recap.setCount(kind, d, key, Integer.parseInt(s));
            }
        });
        return new Element(Component.translatable(labelKey).append(Component.literal(" · " + key)),
                Component.translatable("blockscan.menu.stats.value.tooltip"), box, false);
    }
}
