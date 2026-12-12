package fr.blockscan;

/** Réglage à choix fixes (un bouton qui change de valeur à chaque clic). */
public final class EnumOpt<E extends Enum<E>> extends Opt<E> {
    public final Class<E> type;

    EnumOpt(String key, E defaultValue, Class<E> type) {
        super(key, defaultValue);
        this.type = type;
    }
}
