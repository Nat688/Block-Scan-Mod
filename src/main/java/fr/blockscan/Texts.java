package fr.blockscan;

import java.lang.reflect.Method;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;

/** Récupère le texte affiché par une entité : nom personnalisé (armor stand) ou TextDisplay. */
final class Texts {
    private Texts() {}

    static String of(Entity e) {
        try {
            if (e instanceof Display.TextDisplay td) {
                String t = fromTextDisplay(td);
                if (t != null && !t.isBlank()) return t;
            }
            Component name = e.getCustomName();
            return name == null ? null : name.getString();
        } catch (Throwable t) {
            return null;
        }
    }

    // L'accès au texte d'un TextDisplay a changé selon les versions : on essaie sans planter.
    private static String fromTextDisplay(Display.TextDisplay td) {
        for (Method m : td.getClass().getDeclaredMethods()) {
            if (m.getParameterCount() == 0 && Component.class.isAssignableFrom(m.getReturnType())
                    && m.getName().toLowerCase().contains("text")) {
                try {
                    m.setAccessible(true);
                    Object c = m.invoke(td);
                    if (c instanceof Component comp) return comp.getString().replace('\n', ' ');
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }
}
