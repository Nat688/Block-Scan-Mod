package fr.blockscan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tempête arc-en-ciel ("Lightning Storm") : annoncée dans le chat, tous les blocs sont Rainbow pendant ~5 minutes.
 * Le début et la fin sont repérés dans les messages du chat (motifs réglables) ; par sécurité, la tempête expire toute seule.
 */
final class Storm {
    private Storm() {}

    private static final Pattern MINUTES = Pattern.compile("(?i)next\\s+(\\d+)\\s+minute");
    private static volatile long activeUntil = 0L;

    /** Appelé pour chaque message du chat reçu. */
    static void onChat(String text, boolean fromServer) {
        if (text == null || text.isEmpty()) return;
        try {
            if (find(Config.STORM_END_PATTERN.get(), text)) {
                activeUntil = 0L;
                BlockScan.LOGGER.info("[BlockScan] rainbow storm ended");
            } else if (find(Config.STORM_START_PATTERN.get(), text)) {
                int minutes = 5;
                Matcher m = MINUTES.matcher(text);
                if (m.find()) minutes = Math.max(1, Math.min(60, Integer.parseInt(m.group(1))));
                boolean alreadyActive = active();
                activeUntil = System.currentTimeMillis() + (minutes + 1) * 60_000L; // +1 min de marge si le message de fin est manqué
                BlockScan.LOGGER.info("[BlockScan] rainbow storm: {} minutes", minutes);
                if (fromServer && !alreadyActive) { // une seule notification par tempête, jamais depuis un message de joueur
                    ChatBlocks.announce("\u26A1 Rainbow Storm started! All blocks are Rainbow for ~" + minutes + " minutes.",
                            Config.STORM_NOTIF.get());
                }
            }
        } catch (RuntimeException e) {
            BlockScan.LOGGER.warn("[BlockScan] cannot read the storm message: {}", e.getMessage());
        }
    }

    static boolean active() { return System.currentTimeMillis() < activeUntil; }

    /** Le motif est dans le texte et ne vient pas d'un message de joueur ("NOM | texte"), voir ChatBlocks.isAnnouncement. */
    private static boolean find(String regex, String text) {
        return ChatBlocks.isAnnouncement(regex, text);
    }
}
