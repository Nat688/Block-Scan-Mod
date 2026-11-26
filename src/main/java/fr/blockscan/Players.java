package fr.blockscan;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

/** Surveille le nombre de joueurs en ligne (la liste du tab) et prévient Discord quand le seuil est franchi. */
final class Players {
    private Players() {}

    private static Boolean wasAbove = null;

    static void reset() { wasAbove = null; }

    static void check(Minecraft mc) {
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) { wasAbove = null; return; }

        int n = conn.getOnlinePlayers().size();
        Recap.setPlayers(n);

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
