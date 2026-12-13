package fr.blockscan;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

/**
 * Objectif de joueurs : alerte Discord quand le nombre de joueurs (liste du tab) atteint l'objectif.
 * L'objectif se règle à la main, avec F9 (lecture ponctuelle), ou automatiquement (playerThresholdAuto) d'après
 * l'hologramme "Playercount Goal" (Goal: 11 Players / Time Remaining: ...) situé derrière toi.
 */
final class Players {
    private Players() {}

    private static final Pattern MARKER = Pattern.compile("(?i)goal|player\\s*count");
    private static final Pattern TIME_REMAINING = Pattern.compile("(?i)time\\s*remaining:?\\s*([^/]*)");
    private static final Pattern DEFAULT_GOAL = Pattern.compile("(?i)goal:?\\s*(\\d+)");
    private static final Pattern DEFAULT_REACHED = Pattern.compile("(?i)\\b(?:reached|completed?|achieved|done|atteint)\\b");

    private static Boolean wasAbove = null;
    private static int lastThreshold = -1;
    private static boolean enabled = true;
    private static volatile List<String> zoneTexts = List.of();

    static void reset() { wasAbove = null; }

    private static void chat(Minecraft mc, String msg) {
        chat(mc, Component.literal(msg));
    }

    /** Message affiché seulement dans ton chat (jamais envoyé au serveur). */
    static void chat(Minecraft mc, Component msg) {
        mc.gui.hud.getChat().addClientSystemMessage(msg);
    }

    // ------------------------------------------------------------------ touches

    /** F6 : active / désactive l'alerte joueurs. */
    static void toggle(Minecraft mc) {
        enabled = !enabled;
        wasAbove = null;
        mc.gui.hud.getChat().addClientSystemMessage(Component.translatable(enabled ? "blockscan.players.on" : "blockscan.players.off"));
    }

    /** F7 : active / désactive la mise à jour automatique de l'objectif depuis l'hologramme (réglage playerThresholdAuto). */
    static void toggleAuto(Minecraft mc) {
        boolean now = !Config.PLAYER_AUTO.getAsBoolean();
        try {
            Config.PLAYER_AUTO.set(now);
            Config.PLAYER_AUTO.save();
        } catch (Throwable t) {
            BlockScan.LOGGER.warn("[BlockScan] cannot change playerThresholdAuto: {}", t.toString());
        }
        chat(mc, "[BlockScan] Automatic player goal: " + (now ? "ON" : "OFF"));
    }

    /** F9 : lit l'objectif sur l'hologramme derrière toi et met l'objectif de joueurs à jour tout de suite. */
    static void syncGoalNow(Minecraft mc) {
        String result = applyGoal(zoneTexts);
        chat(mc, result != null ? "[BlockScan] " + result : "[BlockScan] No goal hologram found behind you.");
    }

    // ------------------------------------------------------------------ hologramme d'objectif

    /** Seuls les textes de l'hologramme d'objectif sont pris en compte derrière toi : tout le reste est ignoré. */
    static boolean looksLikeGoal(String text) {
        return MARKER.matcher(text).find();
    }

    /** Textes de l'hologramme d'objectif lus derrière toi à chaque scan. */
    static void setZoneTexts(List<String> texts) { zoneTexts = texts; }

    /** Appelé à chaque scan : si l'objectif automatique est activé, on suit l'hologramme. */
    static void autoGoal() {
        if (Config.PLAYER_AUTO.getAsBoolean()) applyGoal(zoneTexts);
    }

    /**
     * -2 = pas un hologramme d'objectif ; 0 = objectif atteint (REACHED / plus de timer) ;
     * -1 = hologramme d'objectif mais pas de nombre lisible ; sinon le nombre de joueurs demandé.
     */
    static int classify(String text, Pattern goal, Pattern reached) {
        if (!MARKER.matcher(text).find()) return -2;
        Matcher tr = TIME_REMAINING.matcher(text);
        boolean timerGone = false;
        if (tr.find()) {
            String rest = tr.group(1);
            boolean hasDigit = false;
            for (char c : rest.toCharArray()) if (Character.isDigit(c)) { hasDigit = true; break; }
            timerGone = !hasDigit; // "Time Remaining:" sans chiffre = plus de timer
        }
        if (timerGone || reached.matcher(text).find()) return 0;
        Matcher g = goal.matcher(text);
        if (g.find()) {
            try { return Integer.parseInt(g.group(1)); } catch (Exception ignored) { return -1; }
        }
        return -1;
    }

    private static Pattern compile(String src, Pattern fallback) {
        try { return Pattern.compile(src); } catch (Exception e) { return fallback; }
    }

    /** Met l'objectif à jour d'après l'hologramme. Renvoie une description, ou null si aucun hologramme d'objectif. */
    static String applyGoal(List<String> texts) {
        Pattern goal = compile(Config.PLAYER_GOAL_PATTERN.get(), DEFAULT_GOAL);
        Pattern reached = compile(Config.PLAYER_REACHED_PATTERN.get(), DEFAULT_REACHED);
        for (String t : texts) {
            int c = classify(t, goal, reached);
            if (c == -2) continue;
            if (c == 0) return setThreshold(0, "goal reached");
            if (c > 0) return setThreshold(Math.min(c, 1000), "Goal: " + c + " Players");
        }
        return null;
    }

    private static String setThreshold(int n, String why) {
        int current = Config.PLAYER_THRESHOLD.getAsInt();
        if (current == n) return "Player goal already at " + n + " (" + why + ")";
        try {
            Config.PLAYER_THRESHOLD.set(n);
            Config.PLAYER_THRESHOLD.save();
            wasAbove = null; // nouvel objectif : on repart de la situation actuelle, sans fausse alerte
            Recap.setAutoNote("goal " + n + " (" + why + ")");
            BlockScan.LOGGER.info("[BlockScan] player goal: {} -> {} ({})", current, n, why);
            return "Player goal set to " + n + " (" + why + ")";
        } catch (Throwable t) {
            BlockScan.LOGGER.warn("[BlockScan] cannot change the player goal: {}", t.toString());
            return "Cannot change the goal: " + t.getMessage();
        }
    }

    // ------------------------------------------------------------------ nombre de joueurs actuel

    /** Une fois par seconde : nombre de joueurs de la liste du tab (toi compris). */
    static void check(Minecraft mc) {
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) { wasAbove = null; return; }
        update(conn.getOnlinePlayers().size());
    }

    private static void update(int n) {
        Recap.setPlayers(n);
        int threshold = Config.PLAYER_THRESHOLD.getAsInt();
        if (threshold != lastThreshold) { lastThreshold = threshold; wasAbove = null; }
        if (!enabled) { wasAbove = null; return; }
        if (threshold <= 0) { wasAbove = null; return; } // alerte désactivée

        boolean above = n >= threshold;
        if (wasAbove != null && above != wasAbove) {
            String mode = Config.PLAYER_MODE.get();
            boolean up = mode.equals("up") || mode.equals("both");
            boolean down = mode.equals("down") || mode.equals("both");
            if (above && up) {
                Discord.sendAsync(Discord.ping("Playercount GOAL has been reached!", Config.PING_PLAYERS.getAsBoolean()));
            } else if (!above && down) {
                Discord.sendAsync(Discord.ping("Playercount GOAL lost (" + n + " players, goal " + threshold + ").", Config.PING_PLAYERS.getAsBoolean()));
            }
        }
        wasAbove = above;
    }
}
