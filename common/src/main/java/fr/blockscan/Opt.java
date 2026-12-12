package fr.blockscan;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Un réglage du mod. Sa valeur est stockée par le "backend" du loader (branché au démarrage avec {@link #bind}) :
 * NeoForge utilise sa propre config, Fabric et Forge un fichier du mod. Tant qu'aucun backend n'est branché,
 * c'est la valeur par défaut qui est lue.
 */
public abstract class Opt<T> {
    public final String key;
    private final T defaultValue;
    private Supplier<? extends T> getter;
    private Consumer<? super T> setter;
    private Runnable saver;

    protected Opt(String key, T defaultValue) {
        this.key = key;
        this.defaultValue = defaultValue;
    }

    public final T defaultValue() { return defaultValue; }

    public final T get() { return getter != null ? getter.get() : defaultValue; }

    public final void set(T value) { if (setter != null) setter.accept(value); }

    /** Écrit la config sur disque. */
    public final void save() { if (saver != null) saver.run(); }

    public final boolean isBound() { return getter != null; }

    public final void bind(Supplier<? extends T> getter, Consumer<? super T> setter, Runnable saver) {
        this.getter = getter;
        this.setter = setter;
        this.saver = saver;
    }
}
