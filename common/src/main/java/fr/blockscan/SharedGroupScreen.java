package fr.blockscan;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Un sous-menu (Blocs, Discord ou Notifs) : une ligne par réglage, sur plusieurs pages si besoin. */
final class SharedGroupScreen extends SharedScreen {
    private static final int ROW = 24;

    private final List<Opt<?>> options = new ArrayList<>();
    private int page = 0;

    SharedGroupScreen(Screen parent, Component title, Set<String> keys) {
        super(title, parent);
        for (Opt<?> o : Config.all()) if (keys.contains(o.key)) options.add(o);
    }

    @Override
    protected void init() {
        addCentered(title, 12);
        int perPage = Math.max(3, (height - 36 - 58) / ROW);
        int pages = Math.max(1, (options.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        int x0 = width / 2 - 165;
        int y = 32;
        for (int i = page * perPage; i < Math.min(options.size(), (page + 1) * perPage); i++) {
            addRow(options.get(i), x0, y);
            y += ROW;
        }
        int by = height - 28;
        addCentered(Component.translatable("blockscan.menu.page", page + 1, pages), by - 14);
        Button prev = addButton(Component.literal("<"), width / 2 - 110, by, 30, b -> { page--; rebuildWidgets(); });
        prev.active = page > 0;
        addButton(CommonComponents.GUI_DONE, width / 2 - 75, by, 150, b -> onClose());
        Button next = addButton(Component.literal(">"), width / 2 + 80, by, 30, b -> { page++; rebuildWidgets(); });
        next.active = page < pages - 1;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void addRow(Opt<?> o, int x0, int y) {
        addLabel(SharedMenu.label(o), x0, y + 6, 165);
        int cx = x0 + 170, cw = 160;
        AbstractWidget control;
        if (o instanceof BoolOpt b) {
            control = addButton(SharedMenu.onOff(b.getAsBoolean()), cx, y, cw, btn -> {
                boolean now = !b.getAsBoolean();
                b.set(now);
                btn.setMessage(SharedMenu.onOff(now));
            });
        } else if (o instanceof EnumOpt eo) {
            Enum[] values = (Enum[]) eo.type.getEnumConstants();
            control = addButton(SharedMenu.enumLabel((Enum) eo.get()), cx, y, cw, btn -> {
                Enum next = values[(((Enum) eo.get()).ordinal() + 1) % values.length];
                eo.set(next);
                btn.setMessage(SharedMenu.enumLabel(next));
            });
        } else if (o instanceof StrOpt s && !s.choices.isEmpty()) {
            control = addButton(Component.literal(s.get()), cx, y, cw, btn -> {
                int next = (s.choices.indexOf(s.get()) + 1) % s.choices.size();
                s.set(s.choices.get(next));
                btn.setMessage(Component.literal(s.get()));
            });
        } else if (o instanceof StrOpt s) {
            EditBox box = new EditBox(font, cw, 20, SharedMenu.label(o));
            box.setMaxLength(2000);
            box.setValue(s.get());
            box.setResponder(text -> { if (s.isValid(text)) s.set(text); });
            box.setX(cx);
            box.setY(y);
            control = addRenderableWidget(box);
        } else if (o instanceof IntOpt i) {
            EditBox box = new EditBox(font, cw, 20, SharedMenu.label(o));
            box.setFilter(t -> t.isEmpty() || t.matches("\\d{1,6}"));
            box.setValue(String.valueOf(i.getAsInt()));
            box.setResponder(t -> { if (!t.isEmpty()) i.set(Math.max(i.min, Math.min(i.max, Integer.parseInt(t)))); });
            box.setX(cx);
            box.setY(y);
            control = addRenderableWidget(box);
        } else if (o instanceof ListOpt l) {
            control = addButton(Component.translatable("blockscan.menu.edit", l.get().size()), cx, y, cw, btn ->
                    minecraft.gui.setScreen(new SharedListScreen(this, l, toggleName(l.key), SharedMenu.label(l))));
        } else {
            return;
        }
        control.setTooltip(Tooltip.create(SharedMenu.tooltip(o)));
    }

    /** Nom de liste pour les boutons ON/OFF par ligne (null = pas de boutons). */
    private static String toggleName(String key) {
        return switch (key) {
            case "blacklist" -> "blacklist";
            case "whitelist" -> "whitelist";
            case "supportBlocks" -> "support";
            case "supportBlacklist" -> "supportBlacklist";
            default -> null;
        };
    }

    @Override
    protected void save() {
        if (!options.isEmpty()) options.get(0).save();
    }
}
