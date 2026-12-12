package fr.blockscan;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Éditeur d'une liste (blacklist, whitelist...) : une ligne par entrée, bouton ON/OFF (sans supprimer) et suppression. */
final class SharedListScreen extends SharedScreen {
    private static final int ROW = 24;

    private final ListOpt opt;
    private final String toggleList;
    private final List<String> entries = new ArrayList<>();
    private int page = 0;

    SharedListScreen(Screen parent, ListOpt opt, String toggleList, Component title) {
        super(title, parent);
        this.opt = opt;
        this.toggleList = toggleList;
        entries.addAll(opt.get());
    }

    private int perPage() { return Math.max(3, (height - 36 - 62) / ROW); }

    @Override
    protected void init() {
        addCentered(title, 12);
        int perPage = perPage();
        int pages = Math.max(1, (entries.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        int x0 = width / 2 - 160;
        int toggleW = toggleList == null ? 0 : 38;
        int boxW = 320 - 24 - (toggleW > 0 ? toggleW + 4 : 0);
        int y = 32;
        for (int i = page * perPage; i < Math.min(entries.size(), (page + 1) * perPage); i++) {
            final int idx = i;
            EditBox box = new EditBox(font, boxW, 20, Component.literal(entries.get(i)));
            box.setMaxLength(500);
            box.setValue(entries.get(i));
            box.setResponder(t -> entries.set(idx, t));
            box.setX(x0);
            box.setY(y);
            addRenderableWidget(box);
            int cx = x0 + boxW + 4;
            if (toggleList != null) {
                addButton(stateLabel(idx), cx, y, toggleW, btn -> {
                    Toggles.toggle(toggleList, entries.get(idx).trim());
                    btn.setMessage(stateLabel(idx));
                });
                cx += toggleW + 4;
            }
            addButton(Component.literal("X"), cx, y, 20, btn -> {
                entries.remove(idx);
                rebuildWidgets();
            });
            y += ROW;
        }
        int by = height - 28;
        addCentered(Component.translatable("blockscan.menu.page", page + 1, pages), by - 14);
        int bx = (width - 272) / 2;
        Button prev = addButton(Component.literal("<"), bx, by, 30, b -> { page--; rebuildWidgets(); });
        prev.active = page > 0;
        addButton(Component.translatable("blockscan.menu.add"), bx + 34, by, 100, b -> {
            entries.add("");
            page = (entries.size() - 1) / perPage();
            rebuildWidgets();
        });
        addButton(CommonComponents.GUI_DONE, bx + 138, by, 100, b -> onClose());
        Button next = addButton(Component.literal(">"), bx + 242, by, 30, b -> { page++; rebuildWidgets(); });
        next.active = page < pages - 1;
    }

    private Component stateLabel(int idx) {
        boolean off = Toggles.isDisabled(toggleList, entries.get(idx).trim());
        return Component.translatable(off ? "blockscan.toggle.off" : "blockscan.toggle.on")
                .withStyle(off ? ChatFormatting.RED : ChatFormatting.GREEN);
    }

    @Override
    protected void save() {
        List<String> cleaned = new ArrayList<>();
        for (String e : entries) if (!e.isBlank()) cleaned.add(e.trim());
        opt.set(cleaned);
        opt.save();
    }
}
