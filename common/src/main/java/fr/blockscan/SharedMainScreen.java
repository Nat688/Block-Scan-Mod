package fr.blockscan;

import java.util.Set;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Menu principal : sous-menus Blocs / Discord / Notifs, remise à zéro des stats, debug. */
final class SharedMainScreen extends SharedScreen {
    SharedMainScreen(Screen parent) {
        super(Component.translatable("blockscan.configuration.title"), parent);
    }

    @Override
    protected void init() {
        addCentered(title, 14);
        int w = 220, x = (width - w) / 2, y = 40;
        submenu("blocks", Groups.BLOCKS, x, y, w);
        submenu("discord", Groups.DISCORD, x, y + 26, w);
        submenu("notifs", Groups.NOTIFS, x, y + 52, w);

        Button reset = addButton(Component.translatable("blockscan.configuration.resetStats")
                .append(": ").append(Component.translatable("blockscan.configuration.resetStats.button")), x, y + 84, w, b ->
                minecraft.gui.setScreen(new ConfirmScreen(yes -> {
                    if (yes) Recap.resetStats();
                    minecraft.gui.setScreen(this);
                }, Component.translatable("blockscan.configuration.resetStats.confirm.title"),
                        Component.translatable("blockscan.configuration.resetStats.confirm.message"),
                        CommonComponents.GUI_YES, CommonComponents.GUI_NO)));
        reset.setTooltip(Tooltip.create(Component.translatable("blockscan.configuration.resetStats.tooltip")));

        Button debug = addButton(debugText(), x, y + 110, w, b -> {
            boolean now = !Config.DEBUG_DUMP.getAsBoolean();
            Config.DEBUG_DUMP.set(now);
            Config.DEBUG_DUMP.save();
            b.setMessage(debugText());
        });
        debug.setTooltip(Tooltip.create(Component.translatable("blockscan.menu.debug.tooltip")));

        addButton(CommonComponents.GUI_DONE, x, y + 146, w, b -> onClose());
    }

    private static Component debugText() {
        return Component.translatable("blockscan.menu.debug").append(": ").append(SharedMenu.onOff(Config.DEBUG_DUMP.getAsBoolean()));
    }

    private void submenu(String id, Set<String> keys, int x, int y, int w) {
        Button b = addButton(Component.translatable("blockscan.menu." + id), x, y, w, btn ->
                minecraft.gui.setScreen(new SharedGroupScreen(this, Component.translatable("blockscan.menu." + id + ".title"), keys)));
        b.setTooltip(Tooltip.create(Component.translatable("blockscan.menu." + id + ".tooltip")));
    }
}
