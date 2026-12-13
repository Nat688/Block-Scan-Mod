package fr.blockscan;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Règles d'envoi d'un bloc : blacklist / whitelist, blocs support, règle d'argent.
 * Aucune dépendance à Minecraft : tout part de Config, de Toggles et du bloc lu (Scanner.Parsed).
 */
final class Filters {
    private Filters() {}

    /** Ce qu'on fait d'un bloc. */
    enum Outcome {
        BLOCKED_BLACKLIST, // bloqué par la blacklist
        BLOCKED_SUPPORT,   // bloqué à cause du bloc sur lequel il est posé
        BLOCKED_NOT_WHITELISTED, // annonce du chat qui ne correspond à aucune entrée activée de la whitelist
        SILENT,            // compté dans les stats mais aucun message Discord (règle d'argent)
        SEND               // message Discord
    }

    /**
     * @param ping     le bloc est whitelisté : il peut pinguer même si le ping sur les blocs est coupé
     * @param quiet    message sans ping (embed jaune), à cause de la règle d'argent
     * @param rescued  blacklisté mais la whitelist l'a sauvé
     */
    record Decision(Outcome outcome, boolean ping, boolean quiet, String reason, boolean rescued, String rescueBy) {
        boolean blocked() {
            return outcome == Outcome.BLOCKED_BLACKLIST || outcome == Outcome.BLOCKED_SUPPORT
                    || outcome == Outcome.BLOCKED_NOT_WHITELISTED;
        }
    }

    // ------------------------------------------------------------------ décision

    /**
     * 1) Blacklist / whitelist : un bloc blacklisté est bloqué, SAUF si la whitelist le contourne (nom, id, seuil d'argent).
     *    La priorité s'inverse avec blacklistOverridesWhitelist (ON = la blacklist l'emporte).
     * 2) Blocs support (en plus) : blacklist support, et liste des blocs support si elle n'est pas vide.
     * 3) Règle d'argent, seulement si la whitelist contient une entrée "$:XXX" activée :
     *    - bloc qui atteint un "$:XXX"        -> moneyWhitelistMode
     *    - bloc whitelisté autrement (nom...) -> message normal
     *    - tous les autres                    -> lowMoneyMode (sans ping par défaut)
     */
    static Decision decide(Scanner.Parsed p) {
        String wlEntry = matchingEntry("whitelist", Config.WHITELIST.get(), p);
        boolean blacklisted = matches("blacklist", Config.BLACKLIST.get(), p);
        if (blacklisted && (wlEntry == null || Config.BLACKLIST_WINS.getAsBoolean())) {
            return new Decision(Outcome.BLOCKED_BLACKLIST, false, false, "Blacklist", false, null);
        }
        String refused = supportBlockedBy(p);
        if (refused != null) return new Decision(Outcome.BLOCKED_SUPPORT, false, false, refused, false, null);

        boolean rescued = blacklisted; // ici : blacklisté, mais la whitelist l'emporte
        String rescueBy = rescued ? "whitelist:" + wlEntry : null;
        String reason = rescued ? "Blacklist bypassed by the whitelist (" + wlEntry + ")"
                : wlEntry != null ? "Whitelist (" + wlEntry + ")"
                : "New block";
        String on = immediateSupport(p);
        if (on != null && !enabledEntries("support", Config.SUPPORT_BLOCKS.get()).isEmpty()) reason += " — stands on " + on;

        MoneyMode mode = MoneyMode.BASIC;
        if (!moneyEntries().isEmpty()) {
            String richBy = moneyMatch(p);
            if (richBy != null) {
                mode = Config.MONEY_WHITELIST_MODE.get();
                reason += " — income " + p.income();
            } else if (wlEntry == null) {
                mode = Config.LOW_MONEY_MODE.get();
                reason += " — not enough money (income " + p.income() + ")";
            }
        }
        if (Storm.active()) { // tempête arc-en-ciel : on garde le mode le plus strict (règle d'argent / tempête)
            MoneyMode storm = Config.STORM_MODE.get();
            if (storm.ordinal() > mode.ordinal()) mode = storm;
            reason += " — ⚡ storm";
        }
        return switch (mode) {
            case NO_MESSAGE -> new Decision(Outcome.SILENT, false, false, reason, rescued, rescueBy);
            case NO_PING -> new Decision(Outcome.SEND, false, true, reason, rescued, rescueBy);
            case BASIC -> new Decision(Outcome.SEND, wlEntry != null, false, reason, rescued, rescueBy);
        };
    }

    /**
     * Annonce du chat (Godly...) : envoyée seulement si une entrée ACTIVÉE de la whitelist la reconnaît
     * (rareté, variante, nom ou id du bloc, y compris retrouvé dans le texte du message).
     * Pas de bloc support ni de règle d'argent : le chat ne donne ni position ni (toujours) de revenu.
     * Si blacklistOverridesWhitelist est ON, la blacklist peut quand même bloquer l'annonce.
     */
    static Decision decideChat(Scanner.Parsed p, String text) {
        String wlEntry = matchingEntry("whitelist", Config.WHITELIST.get(), p);
        if (wlEntry == null) wlEntry = textEntry(text, p);
        if (wlEntry == null) {
            return new Decision(Outcome.BLOCKED_NOT_WHITELISTED, false, false, "Not in the whitelist", false, null);
        }
        if (Config.BLACKLIST_WINS.getAsBoolean() && matches("blacklist", Config.BLACKLIST.get(), p)) {
            return new Decision(Outcome.BLOCKED_BLACKLIST, false, false, "Blacklist", false, null);
        }
        return new Decision(Outcome.SEND, true, false, "Chat announcement — whitelist (" + wlEntry + ")", false, null);
    }

    /**
     * Entrées de nom (\"Obsidian\", \"Golden:Obsidian\", \"block:black_wool\") de la whitelist retrouvées dans le texte brut
     * du message : sert quand le nom du bloc n'a pas pu être extrait du chat.
     */
    private static String textEntry(String text, Scanner.Parsed p) {
        if (text == null) return null;
        String hay = norm(text);
        for (String e : enabledEntries("whitelist", Config.WHITELIST.get())) {
            int i = e.indexOf(':');
            boolean plainId = e.regionMatches(true, 0, "minecraft:", 0, 10);
            String name;
            if (i > 0 && !plainId) {
                String key = e.substring(0, i).trim();
                String val = e.substring(i + 1).trim();
                if (key.equals("$") || key.equalsIgnoreCase("price") || key.equalsIgnoreCase("rarity")) continue;
                if (key.equalsIgnoreCase("block") || key.equalsIgnoreCase("id")) name = val;
                else if (key.equalsIgnoreCase(p.variant()) && !val.equals("*")) name = val;
                else continue;
            } else {
                name = e;
            }
            String n = norm(name);
            if (!n.isEmpty() && hay.contains(n)) return e;
        }
        return null;
    }

    static boolean ignored(Scanner.Parsed p) {
        return decide(p).blocked();
    }

    // ------------------------------------------------------------------ règle d'argent

    /** Entrées "$:XXX" activées de la whitelist (revenu minimum par seconde). */
    private static List<String> moneyEntries() {
        List<String> out = new ArrayList<>();
        for (String e : enabledEntries("whitelist", Config.WHITELIST.get())) {
            int i = e.indexOf(':');
            if (i > 0 && e.substring(0, i).trim().equals("$") && parseMoney(e.substring(i + 1).trim()) >= 0) out.add(e);
        }
        return out;
    }

    /** La première entrée "$:XXX" que le revenu du bloc atteint, ou null. */
    private static String moneyMatch(Scanner.Parsed p) {
        double income = parseMoney(p.income());
        for (String e : moneyEntries()) {
            double min = parseMoney(e.substring(e.indexOf(':') + 1).trim());
            if (income >= min) return e;
        }
        return null;
    }

    private static final Pattern MONEY_VALUE = Pattern.compile("^(\\d+(?:\\.\\d+)?)([KMBTQ]?)$");

    /** Transforme "$2.4K/s", "500K", "1.3T"... en nombre. Renvoie -1 si illisible. */
    static double parseMoney(String s) {
        if (s == null) return -1;
        String t = s.trim().toUpperCase(Locale.ROOT).replace("$", "").replace(",", "").replace(" ", "");
        if (t.endsWith("/S")) t = t.substring(0, t.length() - 2);
        Matcher m = MONEY_VALUE.matcher(t);
        if (!m.matches()) return -1;
        double v = Double.parseDouble(m.group(1));
        switch (m.group(2)) {
            case "K" -> v *= 1e3;
            case "M" -> v *= 1e6;
            case "B" -> v *= 1e9;
            case "T" -> v *= 1e12;
            case "Q" -> v *= 1e15;
            default -> { }
        }
        return v;
    }

    // ------------------------------------------------------------------ blocs support

    /** Entrées activées d'une liste (celles mises sur OFF avec le bouton du menu sont ignorées). */
    private static List<String> enabledEntries(String listName, List<? extends String> entries) {
        List<String> out = new ArrayList<>();
        for (String raw : entries) {
            String e = raw.trim();
            if (!e.isEmpty() && !Toggles.isDisabled(listName, e)) out.add(e);
        }
        return out;
    }

    /** Le bloc sur lequel il est posé (le premier bloc non vide sous lui), ou null si on n'en a pas trouvé. */
    private static String immediateSupport(Scanner.Parsed p) {
        return p.support() == null || p.support().isEmpty() ? null : p.support().get(0);
    }

    /**
     * Filtres sur le bloc support. null = le bloc passe, sinon la raison du refus :
     * - blacklist support : posé sur l'un de ces blocs -> aucune notification ;
     * - blocs support (si la liste n'est pas vide) : il faut être posé sur l'un d'eux, sinon rien.
     */
    private static String supportBlockedBy(Scanner.Parsed p) {
        String on = immediateSupport(p);
        if (on != null) {
            for (String d : enabledEntries("supportBlacklist", Config.SUPPORT_BLACKLIST.get())) {
                if (sameName(on, d)) return "Stands on a support-blacklist block (" + d + ")";
            }
        }
        List<String> allow = enabledEntries("support", Config.SUPPORT_BLOCKS.get());
        if (allow.isEmpty()) return null;
        if (on == null) return "No support block found (the support block list is not empty)";
        for (String a : allow) if (sameName(on, a)) return null;
        return "Not standing on a listed support block (standing on " + on + ")";
    }

    // ------------------------------------------------------------------ correspondance d'une entrée de liste

    private static boolean matches(String listName, List<? extends String> entries, Scanner.Parsed p) {
        return matchingEntry(listName, entries, p) != null;
    }

    /**
     * Renvoie l'entrée de la liste qui correspond au bloc, ou null. Formats d'entrée :
     * "Obsidian" (nom ou id, toutes variantes) · "Golden:Obsidian" · "Golden:*" · "rarity:Common" · "block:black_wool"
     * · "$:500K" (revenu min /s) · "price:1M" (prix min).
     */
    private static String matchingEntry(String listName, List<? extends String> entries, Scanner.Parsed p) {
        for (String raw : entries) {
            String e = raw.trim();
            if (e.isEmpty() || Toggles.isDisabled(listName, e)) continue; // désactivée dans le menu
            int i = e.indexOf(':');
            boolean plainId = e.regionMatches(true, 0, "minecraft:", 0, 10); // "minecraft:black_wool" = entrée simple
            if (i > 0 && !plainId) {
                String key = e.substring(0, i).trim();
                String val = e.substring(i + 1).trim();
                if (key.equals("$") || key.equalsIgnoreCase("price")) {
                    double min = parseMoney(val);
                    double have = parseMoney(key.equals("$") ? p.income() : p.price());
                    if (min >= 0 && have >= min) return e;
                    continue;
                }
                if (key.equalsIgnoreCase("block") || key.equalsIgnoreCase("id")) {
                    if (sameName(p.blockId(), val)) return e;
                    continue;
                }
                if (key.equalsIgnoreCase("rarity")) {
                    if (p.rarity().equalsIgnoreCase(val)) return e;
                } else if (key.equalsIgnoreCase(p.variant())
                        && (val.equals("*") || sameName(p.base(), val) || sameName(p.blockId(), val))) {
                    return e;
                }
            } else if (sameName(p.base(), e) || sameName(p.blockId(), e)) {
                return e; // nom affiché ("Black Wool") ou id du bloc ("black_wool")
            }
        }
        return null;
    }

    /** Compare deux noms sans tenir compte de la casse, de "minecraft:", des espaces, "_" et "-". */
    private static boolean sameName(String a, String b) {
        return a != null && b != null && norm(a).equals(norm(b));
    }

    private static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replace("minecraft:", "").replaceAll("[_\\s-]+", "");
    }
}
