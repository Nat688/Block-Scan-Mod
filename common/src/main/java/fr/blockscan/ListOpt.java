package fr.blockscan;

import java.util.List;

/** Réglage liste de textes (blacklist, whitelist...). */
public final class ListOpt extends Opt<List<? extends String>> {
    ListOpt(String key, List<String> defaultValue) { super(key, defaultValue); }
}
