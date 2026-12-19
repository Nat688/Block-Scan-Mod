package fr.blockscan;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Annonces du serveur : "Godly Block Spawned!", "Secret Block Spawned!", "Your gate has opened" et le début d'une
 * tempête arc-en-ciel. Chacune a son réglage ON / No Ping / OFF. Rien à voir avec la whitelist.
 *
 * Le chat des joueurs arrive lui aussi comme un message du serveur ("VIP PULSE DEATH | Secret Block Spawned!") : une
 * annonce n'est donc acceptée que si RIEN ne la précède (ni nom, ni rang, ni séparateur). Un joueur qui tape le texte
 * ne déclenche rien.
 */
final class ChatBlocks {
    private ChatBlocks() {}

    private static final Pattern GODLY = Pattern.compile("(?i)(?<![\\p{L}\\p{N}])godly\\s+block\\s+spawned");
    private static final Pattern SECRET = Pattern.compile("(?i)(?<![\\p{L}\\p{N}])secret\\s+block\\s+spawned");
    private static final Pattern GATE = Pattern.compile("(?i)(?<![\\p{L}\\p{N}])your\\s+gate\\s+has\\s+opened");

    private static final Pattern LETTER_OR_DIGIT = Pattern.compile("[\\p{L}\\p{N}]");
    private static final Pattern CHAT_SEPARATOR = Pattern.compile("[|:\u00BB>]");

    private static final Map<String, Long> RECENT = new LinkedHashMap<>();
    private static final long DEDUP_MS = 3_000L;

    /** Appelé pour chaque message du SERVEUR (hors barre d'action). */
    static void onServerMessage(String raw) {
        if (raw == null || raw.isBlank()) return;
        try {
            String text = Texts.clean(raw).replaceAll("\\s+", " ").trim();
            if (isAnnouncement(GODLY, text, true)) announce("\u2B50 Godly Block Spawned!", Config.GODLY_NOTIF.get());
            else if (isAnnouncement(SECRET, text, true)) announce("\u2B50 Secret Block Spawned!", Config.SECRET_NOTIF.get());
            else if (isAnnouncement(GATE, text, true)) announce("\uD83D\uDEAA Your gate has opened!", Config.GATE_NOTIF.get());
        } catch (RuntimeException e) {
            BlockScan.LOGGER.warn("[BlockScan] cannot read the announcement: {}", e.toString());
        }
    }

    /**
     * Le motif est dans le texte ET rien qui ressemble à un message de joueur ne le précède.
     * strict : avant le motif il n'y a ni lettre ni chiffre (seulement des symboles). Sinon : il n'y a juste pas de
     * séparateur de chat ("|", ":", ">", "»") avant le motif (annonces dont on ne connaît pas le format exact).
     */
    static boolean isAnnouncement(Pattern pattern, String text, boolean strict) {
        Matcher m = pattern.matcher(text);
        if (!m.find()) return false;
        String before = text.substring(0, m.start());
        return !(strict ? LETTER_OR_DIGIT : CHAT_SEPARATOR).matcher(before).find();
    }

    /** Pareil avec un motif donné en texte (tempête arc-en-ciel). */
    static boolean isAnnouncement(String regex, String text) {
        try {
            return isAnnouncement(Pattern.compile(regex), text, false);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Envoie un message Discord selon le réglage : ON = avec ping, NO_PING = sans ping, OFF = rien. */
    static void announce(String message, NotifMode mode) {
        if (mode == null || mode == NotifMode.OFF) return;
        long now = System.currentTimeMillis();
        RECENT.values().removeIf(t -> now - t > DEDUP_MS);
        if (RECENT.containsKey(message)) return; // le même message reçu deux fois de suite n'est envoyé qu'une fois
        RECENT.put(message, now);
        BlockScan.LOGGER.info("[BlockScan] announcement: {} ({})", message, mode);
        Discord.sendAsync(Discord.ping(message, mode == NotifMode.ON));
    }
}
