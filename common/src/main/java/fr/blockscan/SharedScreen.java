package fr.blockscan;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Base des écrans du menu partagé : titre, libellés, boutons, retour à l'écran précédent (sauvegarde à la fermeture). */
abstract class SharedScreen extends Screen {
    protected final Screen parent;

    protected SharedScreen(Component title, Screen parent) {
        super(title);
        this.parent = parent;
    }

    /** Texte centré. */
    protected void addCentered(Component text, int y) {
        StringWidget w = new StringWidget(font.width(text), 12, text, font);
        w.setX((width - w.getWidth()) / 2);
        w.setY(y);
        addRenderableWidget(w);
    }

    /** Texte aligné à gauche. */
    protected void addLabel(Component text, int x, int y, int w) {
        StringWidget label = new StringWidget(w, 12, text, font);
        label.setX(x);
        label.setY(y);
        addRenderableWidget(label);
    }

    protected Button addButton(Component text, int x, int y, int w, Button.OnPress onPress) {
        Button b = Button.builder(text, onPress).width(w).build();
        b.setX(x);
        b.setY(y);
        return addRenderableWidget(b);
    }

    /** Appelé à la fermeture de l'écran. */
    protected void save() {}

    @Override
    public void onClose() {
        save();
        minecraft.gui.setScreen(parent);
    }
}
