package fr.blockscan.neoforge;

import fr.blockscan.Toggles;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.ListValueSpec;

/**
 * Éditeur de liste (blacklist, whitelist, blocs support, blacklist support) avec, sur chaque ligne, un petit bouton ON / OFF
 * qui désactive l'entrée sans la supprimer.
 */
final class ToggleListScreen extends ConfigurationScreen.ConfigurationListScreen<String> {
    private final String toggleList;

    private ToggleListScreen(Context context, String key, Component title, ListValueSpec spec,
                             ModConfigSpec.ConfigValue<List<String>> valueList, String toggleList) {
        super(context, key, title, spec, valueList);
        this.toggleList = toggleList;
    }

    static ToggleListScreen open(Context context, String key, Component title, ListValueSpec spec,
                                 ModConfigSpec.ConfigValue<List<String>> valueList, String toggleList) {
        ToggleListScreen screen = new ToggleListScreen(context, key, title, spec, valueList, toggleList);
        screen.rebuild();
        return screen;
    }

    @Override
    protected AbstractWidget createListLabel(int idx) {
        return new ToggleLabelWidget(0, 0, Button.DEFAULT_WIDTH, Button.DEFAULT_HEIGHT, Component.literal("#" + (idx + 1)), idx);
    }

    private String entryAt(int i) {
        return i >= 0 && i < cfgList.size() ? String.valueOf(cfgList.get(i)).trim() : "";
    }

    private Component stateLabel(int i) {
        boolean off = Toggles.isDisabled(toggleList, entryAt(i));
        return Component.translatable(off ? "blockscan.toggle.off" : "blockscan.toggle.on")
                .withStyle(off ? ChatFormatting.RED : ChatFormatting.GREEN);
    }

    /** L'étiquette habituelle de la ligne (monter, descendre, supprimer) avec un bouton ON / OFF en plus. */
    private final class ToggleLabelWidget extends ListLabelWidget {
        private final Button toggle;

        ToggleLabelWidget(int x, int y, int width, int height, Component labelText, int index) {
            super(x, y, width, height, labelText, index);
            this.toggle = Button.builder(stateLabel(index), b -> {
                Toggles.toggle(toggleList, entryAt(index));
                b.setMessage(stateLabel(index));
            }).build();
            updateLayout();
        }

        @Override
        protected void updateLayout() {
            super.updateLayout();
            if (toggle == null) return; // appelé par le constructeur parent, avant la création du bouton
            int w = 26;
            toggle.setWidth(w);
            toggle.setHeight(getHeight());
            toggle.setX(delButton.getX() - w - 2);
            toggle.setY(getY());
            label.setWidth(Math.max(10, label.getWidth() - w - 2));
        }

        @Override
        public List<? extends GuiEventListener> children() {
            List<GuiEventListener> all = new ArrayList<>(super.children());
            if (toggle != null) all.add(toggle);
            return all;
        }

        @Override
        protected void extractWidgetRenderState(final GuiGraphicsExtractor g, final int mouseX, final int mouseY, final float partial) {
            super.extractWidgetRenderState(g, mouseX, mouseY, partial);
            if (toggle != null) {
                toggle.setMessage(stateLabel(idx));
                toggle.extractRenderState(g, mouseX, mouseY, partial);
            }
        }
    }
}
