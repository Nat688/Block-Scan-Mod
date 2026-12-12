package fr.blockscan;

/** Réglage ON / OFF. */
public final class BoolOpt extends Opt<Boolean> {
    BoolOpt(String key, boolean defaultValue) { super(key, defaultValue); }

    public boolean getAsBoolean() { return get(); }
}
