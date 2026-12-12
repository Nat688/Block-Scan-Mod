package fr.blockscan;

/** Réglage entier, borné entre min et max. */
public final class IntOpt extends Opt<Integer> {
    public final int min;
    public final int max;

    IntOpt(String key, int defaultValue, int min, int max) {
        super(key, defaultValue);
        this.min = min;
        this.max = max;
    }

    public int getAsInt() { return get(); }
}
