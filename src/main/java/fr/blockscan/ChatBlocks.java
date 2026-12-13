package fr.blockscan;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Annonces de blocs dans le chat (Godly et autres raretés de chatRarities).
 *
 * Un message n'est envoyé sur Discord que si : l'option chatBlocks est ON, le message contient une rareté de la liste,
 * et une entrée ACTIVÉE de la whitelist le reconnaît (voir Filters.decideChat). Par défaut seuls les messages du serveur
 * sont lus (un joueur ne peut pas fabriquer une annonce en tapant dans le chat).
 */
final class ChatBlocks {
    private ChatBlocks() {}

    /** Ce qui a été lu dans le message. nameKnown = le nom du bloc a pu être extrait (sinon on ne connaît que la rareté / variante). */
    record Read(Scanner.Parsed parsed, boolean nameKnown) {}

    private static final Map<String, Long> RECENT = new LinkedHashMap<>();
    private static final long DEDUP_MS = 5_000L;

    /** Appelé pour chaque message du chat (hors barre d'action). */
    static void onChat(String raw, boolean system) {
        if (raw == null || raw.isBlank()) return;
        if (!Config.CHAT_BLOCKS.getAsBoolean()) return;
        if (!system && !Config.CHAT_PLAYER_MESSAGES.getAsBoolean()) return;
        try {
            String text = Texts.clean(raw).replaceAll("\\s+", " ").trim();
            Read r = read(text);
            if (r == null) return;
            if (duplicate(text)) return;
            Filters.Decision d = Filters.decideChat(r.parsed(), text);
            if (Config.DEBUG_DUMP.getAsBoolean()) {
                BlockScan.LOGGER.info("[BlockScan] chat announcement [{}] -> {} ({})", text, d.blocked() ? "ignored" : "sent", d.reason());
            }
            if (d.blocked()) return;
            Discord.enqueueChat(r.parsed(), text, d.reason(), r.nameKnown());
        } catch (RuntimeException e) {
            BlockScan.LOGGER.warn("[BlockScan] chat announcement could not be read: {}", e.toString());
        }
    }

    /** Lit un message : null si ce n'est pas une annonce d'une des raretés de chatRarities. */
    static Read read(String text) {
        String rarity = null, variant = null, name = null, income = "?", price = "?";

        String pattern = Config.CHAT_PATTERN.get();
        if (pattern != null && !pattern.isBlank()) {
            Matcher m;
            try {
                m = Pattern.compile(pattern).matcher(text);
            } catch (RuntimeException e) {
                return null;
            }
            if (!m.find()) return null; // motif défini mais le message n'y correspond pas : on ignore
            name = group(m, "name");
            String v = group(m, "variant");
            if (v != null) variant = knownVariant(v) != null ? knownVariant(v) : v;
            String rr = group(m, "rarity");
            if (rr != null) {
                rarity = listed(rr);
                if (rarity == null) return null; // rareté lue mais pas dans chatRarities
            }
            String inc = group(m, "income");
            if (inc != null) income = inc;
            String pr = group(m, "price");
            if (pr != null) price = pr;
        }
        if (rarity == null) rarity = findListed(text);
        if (rarity == null) return null;

        if (variant == null) variant = findVariant(text);
        if (variant == null) variant = "Base";

        name = tidyName(name, variant);
        boolean nameKnown = name != null;
        String base = nameKnown ? name : rarity + " block";
        Scanner.Parsed p = new Scanner.Parsed(0, variant, base, rarity, income, price, 0, 0, 0, null, null);
        return new Read(p, nameKnown);
    }

    // ------------------------------------------------------------------ outils

    private static String group(Matcher m, String g) {
        try {
            String v = m.group(g);
            return v == null || v.isBlank() ? null : v.trim();
        } catch (IllegalArgumentException e) {
            return null; // le motif n'a pas ce groupe
        }
    }

    /** La rareté de chatRarities qui correspond (casse de la config), ou null. */
    private static String listed(String word) {
        for (String r : Config.CHAT_RARITIES.get()) {
            if (!r.isBlank() && r.trim().equalsIgnoreCase(word.trim())) return r.trim();
        }
        return null;
    }

    /** La première rareté de chatRarities trouvée comme mot entier dans le texte, ou null. */
    private static String findListed(String text) {
        for (String r : Config.CHAT_RARITIES.get()) {
            if (r.isBlank()) continue;
            if (hasWord(text, r.trim())) return r.trim();
        }
        return null;
    }

    private static String findVariant(String text) {
        for (String v : Config.VARIANTS.get()) {
            if (!v.isBlank() && hasWord(text, v.trim())) return v.trim();
        }
        return null;
    }

    private static String knownVariant(String word) {
        for (String v : Config.VARIANTS.get()) if (!v.isBlank() && v.trim().equalsIgnoreCase(word.trim())) return v.trim();
        return null;
    }

    private static boolean hasWord(String text, String word) {
        return Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(word) + "(?![\\p{L}\\p{N}])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(text).find();
    }

    /** Nettoie le nom extrait : enlève les symboles décoratifs et la variante en tête ("Golden Obsidian" -> "Obsidian"). */
    private static String tidyName(String name, String variant) {
        if (name == null) return null;
        String t = name.replaceAll("[^\\p{L}\\p{N} '.\\-]", " ").replaceAll("\\s+", " ").trim();
        if (t.toLowerCase(Locale.ROOT).startsWith(variant.toLowerCase(Locale.ROOT) + " ") && !variant.equals("Base")) {
            t = t.substring(variant.length()).trim();
        }
        return t.isEmpty() ? null : t;
    }

    /** Un même message reçu deux fois en quelques secondes n'est envoyé qu'une fois. */
    private static boolean duplicate(String text) {
        long now = System.currentTimeMillis();
        RECENT.values().removeIf(t -> now - t > DEDUP_MS);
        if (RECENT.containsKey(text)) return true;
        RECENT.put(text, now);
        return false;
    }
}
