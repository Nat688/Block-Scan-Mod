package fr.blockscan;

import java.util.List;
import java.util.function.Predicate;

/** Réglage texte. {@code choices} non vide = liste de valeurs permises ; {@code valid} (optionnel) = règle de validation. */
public final class StrOpt extends Opt<String> {
    public final List<String> choices;
    private final Predicate<String> valid;

    StrOpt(String key, String defaultValue, List<String> choices, Predicate<String> valid) {
        super(key, defaultValue);
        this.choices = choices;
        this.valid = valid;
    }

    public boolean isValid(String value) {
        if (value == null) return false;
        if (!choices.isEmpty()) return choices.contains(value);
        return valid == null || valid.test(value);
    }
}
