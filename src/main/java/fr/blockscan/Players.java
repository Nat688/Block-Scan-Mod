package fr.blockscan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

/**
 * Surveille le nombre de joueurs et prévient Discord quand le seuil est franchi.
 * Source "hologram" : nombre lu sur un hologramme derrière toi. Source "tab" : liste du tab.
 */
final class Players {
    private Players() {}

    private static Boolean wasAbove = null;
    private static boolean enabled = true;

    static void reset() { wasAbove = null; }

    /** Touche F9 : active / désactive l'alerte joueurs (message local dans ton chat). */
    static void toggle(Minecraft mc) {
        enabled = !enabled;
        wasAbove = null;
        Component msg = Component.translatable(enabled ? "blockscan.players.on" : "blockscan.players.off");
        mc.gui.hud.getChat().addClientSystemMessage(msg);
    }

    /** Source "tab" : appelé une fois par seconde. */
    static void check(Minecraft mc) {
        if (!"tab".equals(Config.PLAYER_SOURCE.get())) return;
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) { wasAbove = null; return; }
        update(conn.getOnlinePlayers().size());
    }

    /** Source "hologram" : appelé à chaque scan avec le nombre lu sur l'hologramme (rien si non trouvé). */
    static void fromHologram(int n) {
        if (!"hologram".equals(Config.PLAYER_SOURCE.get())) return;
        update(n);
    }

    private static void update(int n) {
        Recap.setPlayers(n);
        if (!enabled) { wasAbove = null; return; }

        int threshold = Config.PLAYER_THRESHOLD.getAsInt();
        if (threshold <= 0) { wasAbove = null; return; } // alerte désactivée

        boolean above = n >= threshold;
        if (wasAbove != null && above != wasAbove) {
            String mode = Config.PLAYER_MODE.get();
            boolean up = mode.equals("up") || mode.equals("both");
            boolean down = mode.equals("down") || mode.equals("both");
            if (above && up) {
                Discord.sendAsync(Discord.ping("Steal A Block : **" + n + "** joueurs en ligne (seuil " + threshold + " atteint).",
                        Config.PING_PLAYERS.getAsBoolean()));
            } else if (!above && down) {
                Discord.sendAsync(Discord.ping("Steal A Block : **" + n + "** joueurs en ligne (repassé sous le seuil de " + threshold + ").",
                        Config.PING_PLAYERS.getAsBoolean()));
            }
        }
        wasAbove = above;
    }
}
