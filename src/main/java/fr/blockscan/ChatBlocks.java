package fr.blockscan;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Annonces du serveur : "Godly Block Spawned!", "Secret Block Spawned!" et le début d'une tempête arc-en-ciel.
 * Chacune a son réglage ON / No Ping / OFF. Rien à voir avec la whitelist, et seuls les messages du serveur comptent
 * (jamais les messages des joueurs).
 */
final class ChatBlocks {
    private ChatBlocks() {}

    private static final Pattern GODLY = Pattern.compile("(?i)(?<![\\p{L}\\p{N}])godly\\s+block\\s+spawned");
    private static final Pattern SECRET = Pattern.compile("(?i)(?<![\\p{L}\\p{N}])secret\\s+block\\s+spawned");

    private static final Map<String, Long> RECENT = new LinkedHashMap<>();
    private static final long DEDUP_MS = 3_000L;

    /** Appelé pour chaque message du SERVEUR (hors barre d'action). */
    static void onServerMessage(String raw) {
        if (raw == null || raw.isBlank()) return;
        try {
            String text = Texts.clean(raw).replaceAll("\\s+", " ").trim();
            if (GODLY.matcher(text).find()) announce("\u2B50 Godly Block Spawned!", Config.GODLY_NOTIF.get());
            else if (SECRET.matcher(text).find()) announce("\u2B50 Secret Block Spawned!", Config.SECRET_NOTIF.get());
        } catch (RuntimeException e) {
            BlockScan.LOGGER.warn("[BlockScan] cannot read the announcement: {}", e.toString());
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
